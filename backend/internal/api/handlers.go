package api

import (
	"bufio"
	"bytes"
	"crypto/tls"
	"encoding/json"
	"fmt"
	"io"
	"net/http"
	"net/url"
	"regexp"
	"sort"
	"strconv"
	"strings"
	"sync"
	"time"

	"streamflow-backend/internal/addon"
	"streamflow-backend/internal/database"
	"streamflow-backend/internal/models"
	"streamflow-backend/internal/scraper"
	"streamflow-backend/internal/service"

	"github.com/go-chi/chi/v5"
)

const (
	defaultUserAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"
)

var (
	blockedHosts = []string{
		"localhost",
		"127.0.0.1",
		"0.0.0.0",
		"169.254.169.254",
		"[::1]",
	}
	privateIPRegex = regexp.MustCompile(`^(10\.|172\.(1[6-9]|2[0-9]|3[01])\.|192\.168\.|169\.254\.)`)
)

type Handler struct {
	Repo              *database.VideoRepository
	Providers         []scraper.MovieProvider
	AddonManager      *addon.Manager
	TMDB              *service.TMDBService
	Extractor         *service.VideoExtractor
	Image             *service.ImageService
	Actors            *scraper.ActorScraper
	ActorResolver     *service.ActorResolver
	JWTSecret         []byte
	StreamClient      *http.Client
	PublicURL         string
	validateURLFn     func(string) error
	cacheOnce         sync.Once
	catalogCache      *swrCache[[]models.RophimMovie]
	searchCache       *swrCache[[]models.RophimMovie]
	detailCache       *swrCache[*models.RophimMovie]
	categoryMetaCache *swrCache[[]models.Category]
	manifestCache     *swrCache[cachedManifest]
	detailWarmSem     chan struct{}
	manifestWarmSem   chan struct{}
}

type cachedManifest struct {
	body         []byte
	firstVariant string
}

func (h *Handler) ensureCaches() {
	if h == nil {
		return
	}
	h.cacheOnce.Do(func() {
		h.catalogCache = newSWRCache[[]models.RophimMovie](200, 5*time.Minute, 30*time.Minute)
		h.searchCache = newSWRCache[[]models.RophimMovie](200, 3*time.Minute, 15*time.Minute)
		h.detailCache = newSWRCache[*models.RophimMovie](500, 10*time.Minute, 60*time.Minute)
		h.categoryMetaCache = newSWRCache[[]models.Category](20, 30*time.Minute, 2*time.Hour)
		h.manifestCache = newSWRCache[cachedManifest](300, 30*time.Second, 30*time.Second)
		h.detailWarmSem = make(chan struct{}, 3)
		h.manifestWarmSem = make(chan struct{}, 3)
	})
}

// InvalidateCaches clears all API catalog, search, movie detail, category, and
// HLS manifest caches (used after addon configuration changes).
func (h *Handler) InvalidateCaches() {
	if h == nil {
		return
	}
	h.ensureCaches()
	h.catalogCache.Clear()
	h.searchCache.Clear()
	h.detailCache.Clear()
	h.categoryMetaCache.Clear()
	h.manifestCache.Clear()
}

func (h *Handler) checkURL(rawURL string) error {
	if h != nil && h.validateURLFn != nil {
		return h.validateURLFn(rawURL)
	}
	return validateURL(rawURL)
}

func NewHandler(
	repo *database.VideoRepository,
	providers []scraper.MovieProvider,
	tmdb *service.TMDBService,
	extractor *service.VideoExtractor,
	image *service.ImageService,
	actors *scraper.ActorScraper,
	jwtSecret string,
) *Handler {
	tr := &http.Transport{
		TLSClientConfig:       &tls.Config{InsecureSkipVerify: true},
		MaxIdleConns:          200,
		MaxIdleConnsPerHost:   64,
		IdleConnTimeout:       90 * time.Second,
		ForceAttemptHTTP2:     true,
		ResponseHeaderTimeout: 15 * time.Second,
	}
	streamClient := &http.Client{
		Transport: tr,
		Timeout:   45 * time.Second,
	}

	h := &Handler{
		Repo:          repo,
		Providers:     providers,
		TMDB:          tmdb,
		Extractor:     extractor,
		Image:         image,
		Actors:        actors,
		ActorResolver: service.NewActorResolver(tmdb),
		JWTSecret:     []byte(jwtSecret),
		StreamClient:  streamClient,
	}
	h.ensureCaches()
	return h
}

func (h *Handler) GetHomeVideos(w http.ResponseWriter, r *http.Request) {
	h.ensureCaches()
	page, _ := strconv.Atoi(r.URL.Query().Get("page"))
	if page < 1 {
		page = 1
	}

	category := r.URL.Query().Get("category")
	cacheKey := fmt.Sprintf("home|%s|%d", category, page)
	cacheHit := false
	if _, ok := h.catalogCache.Peek(cacheKey); ok {
		cacheHit = true
	}

	movies, err := h.catalogCache.GetOrFetch(cacheKey, func() ([]models.RophimMovie, error) {
		list := h.fetchAndMergeMovies(func(p scraper.MovieProvider) ([]models.RophimMovie, error) {
			return p.GetMoviesByCategory(category, page)
		})
		if len(list) == 0 && len(h.activeProviders()) > 0 {
			return nil, fmt.Errorf("empty catalog response")
		}
		return list, nil
	})
	if err != nil && movies == nil {
		movies = []models.RophimMovie{}
	}

	if h.Image != nil && len(movies) > 0 {
		var thumbURLs []string
		var heroURLs []string
		for i, m := range movies {
			if i >= 18 {
				break
			}
			if u := normalizeWarmURL(m.Thumbnail); u != "" {
				thumbURLs = append(thumbURLs, u)
			}
			if i < 3 {
				if u := normalizeWarmURL(m.Backdrop); u != "" {
					heroURLs = append(heroURLs, u)
				} else if u := normalizeWarmURL(m.Thumbnail); u != "" {
					heroURLs = append(heroURLs, u)
				}
			}
		}
		h.Image.WarmURLs(thumbURLs, 360)
		if category == "" || category == "home" {
			h.Image.WarmURLs(heroURLs, 1280)
		}
	}

	if page == 1 && len(movies) > 0 && (category == "" || category == "home" || category == "phim-le" || category == "phim-bo") {
		h.warmMovieDetails(movies, 6)
	}

	if cacheHit {
		w.Header().Set("X-KV-Cache", "HIT")
	} else {
		w.Header().Set("X-KV-Cache", "MISS")
	}
	w.Header().Set("Cache-Control", "public, max-age=60, stale-while-revalidate=300")
	w.Header().Set("Content-Type", "application/json")
	_ = json.NewEncoder(w).Encode(movies)
}

func normalizeWarmURL(raw string) string {
	u := strings.TrimSpace(raw)
	if u == "" {
		return ""
	}
	if strings.HasPrefix(u, "//") {
		return "https:" + u
	}
	if strings.HasPrefix(u, "http://") || strings.HasPrefix(u, "https://") {
		return u
	}
	return ""
}

func extractYear(query string) (string, int) {
	re := regexp.MustCompile(`\b(19\d{2}|20\d{2})\b`)
	match := re.FindString(query)
	if match == "" {
		return query, 0
	}
	year, _ := strconv.Atoi(match)
	clean := re.ReplaceAllString(query, "")
	clean = strings.TrimSpace(clean)
	clean = regexp.MustCompile(`\s+`).ReplaceAllString(clean, " ")
	if clean == "" {
		return query, year
	}
	return clean, year
}

func (h *Handler) SearchVideos(w http.ResponseWriter, r *http.Request) {
	h.ensureCaches()
	query := r.URL.Query().Get("q")
	if query == "" {
		http.Error(w, "query parameter required", http.StatusBadRequest)
		return
	}

	page, _ := strconv.Atoi(r.URL.Query().Get("page"))
	if page < 1 {
		page = 1
	}

	cacheKey := fmt.Sprintf("search|%s|%d", strings.ToLower(strings.TrimSpace(query)), page)
	cacheHit := false
	if _, ok := h.searchCache.Peek(cacheKey); ok {
		cacheHit = true
	}

	movies, err := h.searchCache.GetOrFetch(cacheKey, func() ([]models.RophimMovie, error) {
		cleanQuery, extractedYear := extractYear(query)

		res := h.fetchAndMergeMovies(func(p scraper.MovieProvider) ([]models.RophimMovie, error) {
			return p.Search(cleanQuery, page)
		})

		if extractedYear > 0 {
			filtered := make([]models.RophimMovie, 0, len(res))
			for _, m := range res {
				if m.Year == extractedYear || m.Year == 0 {
					filtered = append(filtered, m)
				}
			}
			if len(filtered) > 0 {
				res = filtered
			}
		}

		if len(res) == 0 && cleanQuery != query {
			res = h.fetchAndMergeMovies(func(p scraper.MovieProvider) ([]models.RophimMovie, error) {
				return p.Search(query, page)
			})
		}

		sort.SliceStable(res, func(i, j int) bool {
			return res[i].Year > res[j].Year
		})
		return res, nil
	})
	if err != nil && movies == nil {
		movies = []models.RophimMovie{}
	}

	if cacheHit {
		w.Header().Set("X-KV-Cache", "HIT")
	} else {
		w.Header().Set("X-KV-Cache", "MISS")
	}
	w.Header().Set("Cache-Control", "public, max-age=60, stale-while-revalidate=180")
	w.Header().Set("Content-Type", "application/json")
	_ = json.NewEncoder(w).Encode(movies)
}

type movieFetcher func(p scraper.MovieProvider) ([]models.RophimMovie, error)

func (h *Handler) activeProviders() []scraper.MovieProvider {
	var list []scraper.MovieProvider
	if h.AddonManager != nil {
		list = append(list, h.AddonManager.ActiveProviders()...)
	}
	if len(h.Providers) > 0 {
		list = append(list, h.Providers...)
	}
	return list
}

func (h *Handler) fetchAndMergeMovies(fetch movieFetcher) []models.RophimMovie {
	providers := h.activeProviders()
	if len(providers) == 0 {
		return []models.RophimMovie{}
	}

	var providerResults [][]models.RophimMovie
	maxLen := 0
	var mu sync.Mutex
	var wg sync.WaitGroup

	for _, provider := range providers {
		wg.Add(1)
		go func(p scraper.MovieProvider) {
			defer wg.Done()
			movies, err := fetch(p)
			if err == nil {
				mu.Lock()
				providerResults = append(providerResults, movies)
				if len(movies) > maxLen {
					maxLen = len(movies)
				}
				mu.Unlock()
			}
		}(provider)
	}
	wg.Wait()

	if len(providerResults) == 0 {
		return []models.RophimMovie{}
	}

	merged := h.mergeMovies(providerResults, maxLen)

	// Filter out movies with empty thumbnails to avoid blank cover cards
	filtered := make([]models.RophimMovie, 0, len(merged))
	for _, m := range merged {
		if m.Thumbnail != "" {
			filtered = append(filtered, m)
		}
	}

	// Always sort latest movies first (by Year descending)
	sort.SliceStable(filtered, func(i, j int) bool {
		return filtered[i].Year > filtered[j].Year
	})

	return filtered
}

func (h *Handler) ExtractVideo(w http.ResponseWriter, r *http.Request) {
	var req struct {
		URL string `json:"url"`
	}
	if err := json.NewDecoder(r.Body).Decode(&req); err != nil {
		http.Error(w, err.Error(), http.StatusBadRequest)
		return
	}

	if err := h.checkURL(req.URL); err != nil {
		http.Error(w, "invalid URL: "+err.Error(), http.StatusBadRequest)
		return
	}

	info, err := h.Extractor.Extract(req.URL, "")
	if err != nil {
		fmt.Printf("Extraction error: %v\n", err)
		http.Error(w, err.Error(), http.StatusInternalServerError)
		return
	}

	w.Header().Set("Content-Type", "application/json")
	_ = json.NewEncoder(w).Encode(info)
}

func (h *Handler) ProxyImage(w http.ResponseWriter, r *http.Request) {
	imgURL := r.URL.Query().Get("url")
	width, _ := strconv.Atoi(r.URL.Query().Get("width"))

	if imgURL == "" {
		http.Error(w, "url parameter required", http.StatusBadRequest)
		return
	}

	if err := h.checkURL(imgURL); err != nil {
		http.Error(w, "invalid URL: "+err.Error(), http.StatusBadRequest)
		return
	}

	data, contentType, err := h.Image.GetProxiedImage(imgURL, width)
	if err != nil {
		http.Error(w, err.Error(), http.StatusBadGateway)
		return
	}

	etag := fmt.Sprintf(`W/"%s-%d"`, service.ImageCacheKey(imgURL, width), len(data))
	w.Header().Set("ETag", etag)
	w.Header().Set("Cache-Control", "public, max-age=604800, immutable")
	if r.Header.Get("If-None-Match") == etag {
		w.WriteHeader(http.StatusNotModified)
		return
	}

	w.Header().Set("Content-Type", contentType)
	w.Header().Set("Content-Length", strconv.Itoa(len(data)))
	_, _ = w.Write(data)
}

func (h *Handler) warmMovieDetails(movies []models.RophimMovie, limit int) {
	if len(movies) == 0 || limit <= 0 {
		return
	}
	h.ensureCaches()
	count := 0
	for _, m := range movies {
		if count >= limit {
			break
		}
		slug := strings.TrimSpace(m.Slug)
		if slug == "" {
			continue
		}
		if _, ok := h.detailCache.Peek(slug); ok {
			continue
		}
		count++
		go func(s string) {
			select {
			case h.detailWarmSem <- struct{}{}:
			default:
				return
			}
			defer func() { <-h.detailWarmSem }()

			detail, err := h.detailCache.GetOrFetch(s, func() (*models.RophimMovie, error) {
				return h.fetchMovieDetail(s)
			})
			if err != nil || detail == nil {
				return
			}
			if h.Image != nil {
				if u := normalizeWarmURL(detail.Backdrop); u != "" {
					h.Image.WarmURLs([]string{u}, 1280)
				}
			}
			h.warmFirstEpisodeManifest(detail)
		}(slug)
	}
}

func (h *Handler) warmFirstEpisodeManifest(movie *models.RophimMovie) {
	if movie == nil || len(movie.Episodes) == 0 {
		return
	}
	h.ensureCaches()
	var targetURL string
	for _, ep := range movie.Episodes {
		u := strings.TrimSpace(ep.URL)
		lower := strings.ToLower(u)
		if (strings.HasPrefix(lower, "http://") || strings.HasPrefix(lower, "https://")) && strings.Contains(lower, ".m3u8") {
			targetURL = u
			break
		}
	}
	if targetURL == "" {
		return
	}
	if _, ok := h.manifestCache.Peek(targetURL); ok {
		return
	}
	go h.warmManifestURL(targetURL)
}

func (h *Handler) warmManifestURL(rawURL string) {
	if h == nil || rawURL == "" {
		return
	}
	h.ensureCaches()
	if _, ok := h.manifestCache.Peek(rawURL); ok {
		return
	}
	if err := h.checkURL(rawURL); err != nil {
		return
	}
	select {
	case h.manifestWarmSem <- struct{}{}:
	default:
		return
	}
	defer func() { <-h.manifestWarmSem }()

	if _, ok := h.manifestCache.Peek(rawURL); ok {
		return
	}
	if h.StreamClient == nil {
		return
	}
	resp, err := h.doStreamRequest(rawURL, "", true, 1)
	if err == nil && resp != nil && (resp.StatusCode == http.StatusForbidden || resp.StatusCode == http.StatusUnauthorized) {
		resp.Body.Close()
		resp, err = h.doStreamRequest(rawURL, "", false, 1)
	}
	if err != nil || resp == nil {
		return
	}
	defer resp.Body.Close()
	if resp.StatusCode != http.StatusOK {
		return
	}
	bodyBytes, err := io.ReadAll(io.LimitReader(resp.Body, 4<<20))
	if err != nil || len(bodyBytes) == 0 {
		return
	}
	trimmed := bytes.TrimSpace(bytes.TrimPrefix(bodyBytes, []byte("\xef\xbb\xbf")))
	if !bytes.HasPrefix(bytes.ToUpper(trimmed), []byte("#EXTM3U")) || service.IsEncryptedManifest(bodyBytes) {
		return
	}
	finalBaseURL := rawURL
	if resp.Request != nil && resp.Request.URL != nil {
		finalBaseURL = resp.Request.URL.String()
	}
	rewritten, firstVariant, err := rewriteHLSManifest(bodyBytes, finalBaseURL)
	if err != nil {
		return
	}
	h.manifestCache.Set(rawURL, cachedManifest{
		body:         []byte(rewritten),
		firstVariant: firstVariant,
	})
	if firstVariant != "" && firstVariant != rawURL {
		go h.warmManifestURL(firstVariant)
	}
}

func (h *Handler) GetMovieDetail(w http.ResponseWriter, r *http.Request) {
	h.ensureCaches()
	slug := chi.URLParam(r, "slug")
	if slug == "" {
		http.Error(w, "slug required", http.StatusBadRequest)
		return
	}

	cacheHit := false
	if _, ok := h.detailCache.Peek(slug); ok {
		cacheHit = true
	}

	movie, err := h.detailCache.GetOrFetch(slug, func() (*models.RophimMovie, error) {
		return h.fetchMovieDetail(slug)
	})
	if err != nil || movie == nil {
		http.Error(w, "movie not found", http.StatusNotFound)
		return
	}

	// Copy before rewriting request-specific subtitle URLs so cached pointer stays immutable.
	out := *movie
	if len(movie.Episodes) > 0 {
		origin := h.baseURL(r)
		eps := make([]models.Episode, len(movie.Episodes))
		copy(eps, movie.Episodes)
		for i := range eps {
			if len(eps[i].Subtitles) > 0 {
				eps[i].Subtitles = rewriteSubtitleTracks(origin, eps[i].Subtitles)
			}
		}
		out.Episodes = eps
	}

	if h.Image != nil {
		if u := normalizeWarmURL(out.Backdrop); u != "" {
			h.Image.WarmURLs([]string{u}, 1280)
		}
		if u := normalizeWarmURL(out.Thumbnail); u != "" {
			h.Image.WarmURLs([]string{u}, 360)
		}
	}
	h.warmFirstEpisodeManifest(&out)

	if cacheHit {
		w.Header().Set("X-KV-Cache", "HIT")
	} else {
		w.Header().Set("X-KV-Cache", "MISS")
	}
	w.Header().Set("Cache-Control", "public, max-age=120, stale-while-revalidate=600")
	w.Header().Set("Content-Type", "application/json")
	_ = json.NewEncoder(w).Encode(&out)
}

// fetchMovieDetail resolves a slug against all active providers (expanding multi-source
// addons) and returns the deduplicated movie with all servers merged cleanly.
func (h *Handler) fetchMovieDetail(slug string) (*models.RophimMovie, error) {
	if slug == "" {
		return nil, fmt.Errorf("slug required")
	}

	providers := h.activeProviders()
	if len(providers) == 0 {
		return nil, fmt.Errorf("no media providers configured")
	}

	// Fetch detail from all providers in parallel for exact slug.
	detailResults := make([][]models.RophimMovie, len(providers))
	var detailWg sync.WaitGroup
	for i, provider := range providers {
		detailWg.Add(1)
		go func(idx int, p scraper.MovieProvider) {
			defer detailWg.Done()
			var list []models.RophimMovie
			if mp, ok := p.(addon.MultiDetailProvider); ok {
				details, err := mp.GetMovieDetails(slug)
				if err == nil && len(details) > 0 {
					list = details
				}
			} else if movie, err := p.GetMovieDetail(slug); err == nil && movie != nil {
				list = []models.RophimMovie{*movie}
			}
			for k := range list {
				prefixEpisodeServers(&list[k])
			}
			if len(list) > 0 {
				detailResults[idx] = list
			}
		}(i, provider)
	}
	detailWg.Wait()

	var primaryMovie *models.RophimMovie
	matchedProviders := make([]bool, len(providers))
	for idx, list := range detailResults {
		if len(list) == 0 {
			continue
		}
		matchedProviders[idx] = true
		for k := range list {
			item := list[k]
			if primaryMovie == nil {
				primaryMovie = &item
			} else {
				h.mergeMovieMetadata(primaryMovie, &item)
			}
		}
	}

	if primaryMovie == nil {
		// Fallback: search active providers by slug keywords when exact slug fails.
		searchQuery := strings.ReplaceAll(slug, "-", " ")
		targetSlugKey := normalizeKey(slug)
		for idx, provider := range providers {
			results, err := provider.Search(searchQuery, 1)
			if err != nil || len(results) == 0 {
				continue
			}
			chosenSlug := results[0].Slug
			for _, res := range results {
				if normalizeKey(res.Slug) == targetSlugKey && targetSlugKey != "" {
					chosenSlug = res.Slug
					break
				}
			}
			var list []models.RophimMovie
			if mp, ok := provider.(addon.MultiDetailProvider); ok {
				if details, err := mp.GetMovieDetails(chosenSlug); err == nil && len(details) > 0 {
					list = details
				}
			} else if movie, err := provider.GetMovieDetail(chosenSlug); err == nil && movie != nil {
				list = []models.RophimMovie{*movie}
			}
			if len(list) > 0 {
				matchedProviders[idx] = true
				for k := range list {
					prefixEpisodeServers(&list[k])
					item := list[k]
					if primaryMovie == nil {
						primaryMovie = &item
					} else {
						h.mergeMovieMetadata(primaryMovie, &item)
					}
				}
				break
			}
		}
	}

	if primaryMovie == nil {
		return nil, fmt.Errorf("movie not found")
	}

	// Query remaining providers that did not match the exact slug using OriginalTitle/Title.
	mergeSearchQuery := primaryMovie.OriginalTitle
	if mergeSearchQuery == "" {
		mergeSearchQuery = primaryMovie.Title
	}
	snapshot := *primaryMovie

	var mergeWg sync.WaitGroup
	var mergeMu sync.Mutex
	for i, provider := range providers {
		if matchedProviders[i] {
			continue
		}
		mergeWg.Add(1)
		go func(p scraper.MovieProvider) {
			defer mergeWg.Done()
			results, err := p.Search(mergeSearchQuery, 1)
			if err != nil {
				return
			}
			for _, res := range results {
				cand := res
				if moviesMatch(&snapshot, &cand) {
					var list []models.RophimMovie
					if mp, ok := p.(addon.MultiDetailProvider); ok {
						if details, err := mp.GetMovieDetails(cand.Slug); err == nil {
							list = details
						}
					} else if details, err := p.GetMovieDetail(cand.Slug); err == nil && details != nil {
						list = []models.RophimMovie{*details}
					}
					for k := range list {
						prefixEpisodeServers(&list[k])
						mergeMu.Lock()
						h.mergeMovieMetadata(primaryMovie, &list[k])
						mergeMu.Unlock()
					}
					break
				}
			}
		}(provider)
	}
	mergeWg.Wait()

	// Normalize episode URLs and keep all valid HTTP(S) episodes (direct streams as well as
	// embed/extractable player pages) so /api/extract and embed fallback continue to work.
	if len(primaryMovie.Episodes) > 0 {
		validEps := make([]models.Episode, 0, len(primaryMovie.Episodes))
		for _, ep := range primaryMovie.Episodes {
			ep.URL = strings.TrimSpace(ep.URL)
			ep.EmbedURL = strings.TrimSpace(ep.EmbedURL)
			if ep.URL == "" && ep.EmbedURL != "" {
				ep.URL = ep.EmbedURL
			}
			lowerURL := strings.ToLower(ep.URL)
			if !strings.HasPrefix(lowerURL, "http://") && !strings.HasPrefix(lowerURL, "https://") {
				continue
			}
			validEps = append(validEps, ep)
		}

		sort.SliceStable(validEps, func(i, j int) bool {
			epI, epJ := validEps[i], validEps[j]
			if epI.Number != epJ.Number {
				return epI.Number < epJ.Number
			}
			prioI := streamURLPriority(epI.URL)
			prioJ := streamURLPriority(epJ.URL)
			if prioI != prioJ {
				return prioI > prioJ
			}
			return epI.ServerName < epJ.ServerName
		})

		dedupedEps := make([]models.Episode, 0, len(validEps))
		seenIdx := make(map[string]int, len(validEps))
		for _, ep := range validEps {
			key := fmt.Sprintf("%d-%s", ep.Number, ep.ServerName)
			if existingIdx, exists := seenIdx[key]; exists {
				if dedupedEps[existingIdx].EmbedURL == "" {
					if ep.EmbedURL != "" {
						dedupedEps[existingIdx].EmbedURL = ep.EmbedURL
					} else if !isDirectStreamURL(ep.URL) {
						dedupedEps[existingIdx].EmbedURL = ep.URL
					}
				}
				if len(dedupedEps[existingIdx].Subtitles) == 0 && len(ep.Subtitles) > 0 {
					dedupedEps[existingIdx].Subtitles = ep.Subtitles
				}
				continue
			}
			seenIdx[key] = len(dedupedEps)
			dedupedEps = append(dedupedEps, ep)
		}
		primaryMovie.Episodes = dedupedEps
	}

	if h.ActorResolver != nil {
		h.ActorResolver.EnrichMovieCast(primaryMovie)
	}

	return primaryMovie, nil
}

func prefixEpisodeServers(m *models.RophimMovie) {
	if m == nil {
		return
	}
	providerName := m.Provider
	if providerName == "" {
		providerName = "Server"
	}
	for j := range m.Episodes {
		if m.Episodes[j].ServerName == "" {
			m.Episodes[j].ServerName = providerName
		} else if !strings.HasPrefix(m.Episodes[j].ServerName, providerName) {
			m.Episodes[j].ServerName = fmt.Sprintf("%s - %s", providerName, m.Episodes[j].ServerName)
		}
	}
}

func (h *Handler) GetGenres(w http.ResponseWriter, r *http.Request) {
	h.ensureCaches()
	genres, _ := h.categoryMetaCache.GetOrFetch("genres", func() ([]models.Category, error) {
		seen := make(map[string]bool)
		out := make([]models.Category, 0)
		for _, p := range h.activeProviders() {
			if gp, ok := p.(interface {
				GetGenres() ([]models.Category, error)
			}); ok {
				list, err := gp.GetGenres()
				if err == nil {
					for _, g := range list {
						if g.Slug != "" && !seen[g.Slug] {
							seen[g.Slug] = true
							out = append(out, g)
						}
					}
				}
			}
		}
		if len(out) == 0 && len(h.activeProviders()) > 0 {
			return nil, fmt.Errorf("empty genres")
		}
		return out, nil
	})
	if genres == nil {
		genres = make([]models.Category, 0)
	}
	w.Header().Set("Cache-Control", "public, max-age=600, stale-while-revalidate=1800")
	w.Header().Set("Content-Type", "application/json")
	_ = json.NewEncoder(w).Encode(genres)
}

func (h *Handler) GetCountries(w http.ResponseWriter, r *http.Request) {
	h.ensureCaches()
	countries, _ := h.categoryMetaCache.GetOrFetch("countries", func() ([]models.Category, error) {
		seen := make(map[string]bool)
		out := make([]models.Category, 0)
		for _, p := range h.activeProviders() {
			if cp, ok := p.(interface {
				GetCountries() ([]models.Category, error)
			}); ok {
				list, err := cp.GetCountries()
				if err == nil {
					for _, c := range list {
						if c.Slug != "" && !seen[c.Slug] {
							seen[c.Slug] = true
							out = append(out, c)
						}
					}
				}
			}
		}
		if len(out) == 0 && len(h.activeProviders()) > 0 {
			return nil, fmt.Errorf("empty countries")
		}
		return out, nil
	})
	if countries == nil {
		countries = make([]models.Category, 0)
	}
	w.Header().Set("Cache-Control", "public, max-age=600, stale-while-revalidate=1800")
	w.Header().Set("Content-Type", "application/json")
	_ = json.NewEncoder(w).Encode(countries)
}

func (h *Handler) doStreamRequest(rawURL, rangeHeader string, includeOriginReferer bool, maxAttempts int) (*http.Response, error) {
	parsedURL, err := url.Parse(rawURL)
	if err != nil {
		return nil, err
	}

	var resp *http.Response
	for attempt := 0; attempt < maxAttempts; attempt++ {
		req, reqErr := http.NewRequest(http.MethodGet, rawURL, nil)
		if reqErr != nil {
			return nil, reqErr
		}

		req.Header.Set("User-Agent", defaultUserAgent)
		req.Header.Set("Accept", "*/*")
		if includeOriginReferer {
			req.Header.Set("Origin", fmt.Sprintf("%s://%s", parsedURL.Scheme, parsedURL.Host))
			req.Header.Set("Referer", fmt.Sprintf("%s://%s/", parsedURL.Scheme, parsedURL.Host))
		}
		if cookie := service.StreamCookies(parsedURL.Host); cookie != "" {
			req.Header.Set("Cookie", cookie)
		}
		if rangeHeader != "" {
			req.Header.Set("Range", rangeHeader)
		}

		resp, err = h.StreamClient.Do(req)
		if err == nil && resp.StatusCode < 500 {
			return resp, nil
		}
		if resp != nil {
			resp.Body.Close()
		}
		if attempt < maxAttempts-1 {
			time.Sleep(time.Duration(100*(attempt+1)) * time.Millisecond)
		}
	}
	return resp, err
}

func (h *Handler) StreamVideo(w http.ResponseWriter, r *http.Request) {
	h.ensureCaches()
	videoURL := r.URL.Query().Get("url")
	if videoURL == "" {
		http.Error(w, "url required", http.StatusBadRequest)
		return
	}

	if err := h.checkURL(videoURL); err != nil {
		http.Error(w, "invalid URL: "+err.Error(), http.StatusBadRequest)
		return
	}

	parsedURL, err := url.Parse(videoURL)
	if err != nil {
		http.Error(w, "invalid url", http.StatusBadRequest)
		return
	}

	if cached, ok := h.manifestCache.Peek(videoURL); ok {
		w.Header().Set("Content-Type", "application/vnd.apple.mpegurl")
		w.Header().Set("Access-Control-Allow-Origin", "*")
		w.Header().Set("Cache-Control", "public, max-age=15")
		w.Header().Set("X-KV-Cache", "HIT")
		w.WriteHeader(http.StatusOK)
		_, _ = w.Write(cached.body)
		return
	}

	// Manifests are always fetched complete: a ranged 206 on an HLS playlist
	// (without proper Content-Range semantics) can be mis-cached by browsers
	// and then served truncated to hls.js, breaking playback.
	lowerPath := strings.ToLower(parsedURL.Path)
	isManifestTarget := strings.HasSuffix(lowerPath, ".m3u8")
	rangeHeader := ""
	if !isManifestTarget {
		rangeHeader = r.Header.Get("Range")
	}

	maxAttempts := 3
	if isManifestTarget {
		maxAttempts = 2
	}

	resp, err := h.doStreamRequest(videoURL, rangeHeader, true, maxAttempts)
	if err == nil && resp != nil && (resp.StatusCode == http.StatusForbidden || resp.StatusCode == http.StatusUnauthorized) {
		resp.Body.Close()
		resp, err = h.doStreamRequest(videoURL, rangeHeader, false, 1)
	}

	if err != nil || resp == nil {
		if err != nil {
			http.Error(w, "upstream error: "+err.Error(), http.StatusBadGateway)
		} else {
			http.Error(w, "upstream error", http.StatusBadGateway)
		}
		return
	}
	defer resp.Body.Close()

	contentType := resp.Header.Get("Content-Type")
	lowerCT := strings.ToLower(contentType)
	br := bufio.NewReaderSize(resp.Body, 4096)

	pathIsManifest := isManifestTarget
	declaredManifest := strings.Contains(lowerCT, "mpegurl") || strings.Contains(lowerCT, "m3u8")

	peek, _ := br.Peek(64)
	trimmedPeek := bytes.TrimSpace(bytes.TrimPrefix(peek, []byte("\xef\xbb\xbf")))
	sniffedHLS := bytes.HasPrefix(bytes.ToUpper(trimmedPeek), []byte("#EXTM3U"))

	// Only rewrite genuine playlists served with a success status. A dead CDN
	// answering an .m3u8 request with a 404 HTML page must be passed through
	// untouched so players fail fast instead of choking on mangled markup.
	isHLS := resp.StatusCode == http.StatusOK &&
		(sniffedHLS || declaredManifest || (pathIsManifest && len(trimmedPeek) > 0 && trimmedPeek[0] == '#'))

	if isHLS {
		bodyBytes, readErr := io.ReadAll(io.LimitReader(br, 10<<20))
		if readErr != nil {
			http.Error(w, "upstream read error: "+readErr.Error(), http.StatusBadGateway)
			return
		}
		// Whole-playlist AES-GCM encrypted manifests (#ENC-AESGCM) cannot be
		// decoded by any standard HLS client — reject rather than serve garbage.
		if service.IsEncryptedManifest(bodyBytes) {
			http.Error(w, "stream is encrypted and cannot be proxied", http.StatusUnprocessableEntity)
			return
		}
		finalBaseURL := videoURL
		if resp.Request != nil && resp.Request.URL != nil {
			finalBaseURL = resp.Request.URL.String()
		}
		rewritten, firstVariant, rewriteErr := rewriteHLSManifest(bodyBytes, finalBaseURL)
		if rewriteErr != nil {
			http.Error(w, "invalid base URL", http.StatusInternalServerError)
			return
		}
		rewrittenBytes := []byte(rewritten)
		h.manifestCache.Set(videoURL, cachedManifest{
			body:         rewrittenBytes,
			firstVariant: firstVariant,
		})
		if firstVariant != "" && firstVariant != videoURL {
			go h.warmManifestURL(firstVariant)
		}

		w.Header().Set("Content-Type", "application/vnd.apple.mpegurl")
		w.Header().Set("Access-Control-Allow-Origin", "*")
		w.Header().Set("Cache-Control", "public, max-age=15")
		w.Header().Set("X-KV-Cache", "MISS")
		w.WriteHeader(http.StatusOK)
		_, _ = w.Write(rewrittenBytes)
		return
	}

	for k, v := range resp.Header {
		w.Header()[k] = v
	}

	// Immutable media segments (.ts, .m4s, .png, .mp4) can be safely cached
	// by browser cache to avoid repeated roundtrips during playback/seeking.
	isSegment := strings.HasSuffix(lowerPath, ".ts") ||
		strings.HasSuffix(lowerPath, ".m4s") ||
		strings.HasSuffix(lowerPath, ".png") ||
		strings.HasSuffix(lowerPath, ".mp4") ||
		strings.HasSuffix(lowerPath, ".webm") ||
		strings.Contains(lowerCT, "video/") ||
		strings.Contains(lowerCT, "octet-stream")

	if isSegment && resp.StatusCode == http.StatusOK {
		w.Header().Set("Cache-Control", "public, max-age=86400, stale-while-revalidate=3600")
	} else {
		w.Header().Set("Cache-Control", "no-store")
	}

	w.Header().Set("Access-Control-Allow-Origin", "*")
	w.WriteHeader(resp.StatusCode)
	_, _ = io.Copy(w, br)
}

var subtitleCache sync.Map // map[string][]models.SubtitleTrack

func (h *Handler) GetStreamSubtitles(w http.ResponseWriter, r *http.Request) {
	embedURL := r.URL.Query().Get("embedUrl")
	if embedURL == "" {
		embedURL = r.URL.Query().Get("url")
	}
	if embedURL == "" {
		http.Error(w, "embedUrl parameter required", http.StatusBadRequest)
		return
	}

	if err := h.checkURL(embedURL); err != nil {
		http.Error(w, "invalid URL: "+err.Error(), http.StatusBadRequest)
		return
	}

	origin := h.baseURL(r)

	if cached, ok := subtitleCache.Load(embedURL); ok {
		rawSubs, _ := cached.([]models.SubtitleTrack)
		rewritten := rewriteSubtitleTracks(origin, rawSubs)
		if rewritten == nil {
			rewritten = []models.SubtitleTrack{}
		}
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(rewritten)
		return
	}

	w.Header().Set("Content-Type", "application/json")
	_ = json.NewEncoder(w).Encode([]models.SubtitleTrack{})
}

func rewriteHLSManifest(body []byte, baseURL string) (string, string, error) {
	baseParsed, err := url.Parse(baseURL)
	if err != nil {
		return "", "", fmt.Errorf("invalid base URL")
	}

	proxyBase := "/api/stream?url="
	lines := strings.Split(string(body), "\n")
	reURI := regexp.MustCompile(`URI="([^"]+)"`)
	firstVariantURL := ""

	for i, line := range lines {
		trimmed := strings.TrimSpace(line)
		if trimmed == "" {
			continue
		}

		if strings.HasPrefix(trimmed, "#") {
			if strings.Contains(trimmed, `URI=`) {
				lines[i] = reURI.ReplaceAllStringFunc(line, func(match string) string {
					subMatch := reURI.FindStringSubmatch(match)
					if len(subMatch) > 1 {
						rawURI := subMatch[1]
						var resolved string
						if strings.HasPrefix(rawURI, "http://") || strings.HasPrefix(rawURI, "https://") {
							resolved = rawURI
						} else {
							rel, err := url.Parse(rawURI)
							if err != nil {
								return match
							}
							resolved = baseParsed.ResolveReference(rel).String()
						}
						return fmt.Sprintf(`URI="%s%s"`, proxyBase, url.QueryEscape(resolved))
					}
					return match
				})
			}
			continue
		}

		var resolved string
		if strings.HasPrefix(trimmed, "http://") || strings.HasPrefix(trimmed, "https://") {
			resolved = trimmed
		} else {
			rel, err := url.Parse(trimmed)
			if err != nil {
				continue
			}
			resolved = baseParsed.ResolveReference(rel).String()
		}
		if firstVariantURL == "" && strings.Contains(strings.ToLower(resolved), ".m3u8") {
			firstVariantURL = resolved
		}
		lines[i] = proxyBase + url.QueryEscape(resolved)
	}

	return strings.Join(lines, "\n"), firstVariantURL, nil
}

func validateURL(rawURL string) error {
	if rawURL == "" {
		return fmt.Errorf("URL is empty")
	}

	parsed, err := url.Parse(rawURL)
	if err != nil {
		return fmt.Errorf("invalid URL format")
	}

	if parsed.Scheme != "http" && parsed.Scheme != "https" {
		return fmt.Errorf("only http and https protocols are allowed")
	}

	host := strings.ToLower(parsed.Hostname())

	for _, blocked := range blockedHosts {
		if host == blocked || strings.HasPrefix(host, blocked+".") {
			return fmt.Errorf("access to this host is blocked")
		}
	}

	if privateIPRegex.MatchString(host) {
		return fmt.Errorf("access to private IP addresses is blocked")
	}

	return nil
}

func (h *Handler) GetActors(w http.ResponseWriter, r *http.Request) {
	page, _ := strconv.Atoi(r.URL.Query().Get("page"))
	limit, _ := strconv.Atoi(r.URL.Query().Get("limit"))
	region := r.URL.Query().Get("region")
	query := r.URL.Query().Get("q")
	if query == "" {
		query = r.URL.Query().Get("query")
	}

	if h.Actors == nil {
		h.Actors = scraper.NewActorScraper()
	}

	actors, total, err := h.Actors.GetActors(page, limit, region, query)
	if err != nil {
		http.Error(w, err.Error(), http.StatusInternalServerError)
		return
	}

	w.Header().Set("Content-Type", "application/json")
	_ = json.NewEncoder(w).Encode(map[string]interface{}{
		"items": actors,
		"total": total,
		"page":  page,
		"limit": limit,
	})
}

func (h *Handler) GetActorDetail(w http.ResponseWriter, r *http.Request) {
	slug := chi.URLParam(r, "slug")
	if slug == "" {
		http.Error(w, "slug required", http.StatusBadRequest)
		return
	}

	if h.Actors == nil {
		h.Actors = scraper.NewActorScraper()
	}

	detail, err := h.Actors.GetActorDetail(slug)
	if err != nil {
		http.Error(w, err.Error(), http.StatusNotFound)
		return
	}

	w.Header().Set("Content-Type", "application/json")
	_ = json.NewEncoder(w).Encode(detail)
}

