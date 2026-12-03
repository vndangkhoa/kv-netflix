package api

import (
	"fmt"
	"net/url"
	"regexp"
	"strings"
	"unicode"

	"streamflow-backend/internal/models"

	"golang.org/x/text/runes"
	"golang.org/x/text/transform"
	"golang.org/x/text/unicode/norm"
)

var (
	tagCleanerRegex = regexp.MustCompile(`(?i)\b(thuyet\s*minh|vietsub|long\s*tieng|full|hd|cam|raw|20\d\d|19\d\d)\b|[\(\[\{].*?[\)\]\}]`)
	nonAlnumRegex   = regexp.MustCompile(`[^a-z0-9]+`)
)

func (h *Handler) mergeMovies(providerResults [][]models.RophimMovie, maxLen int) []models.RophimMovie {
	var allMovies []models.RophimMovie
	seenID := make(map[string]int)
	seenTMDB := make(map[string]int)
	seenIMDb := make(map[string]int)
	seenSlug := make(map[string]int)
	seenTitle := make(map[string][]int)

	for i := 0; i < maxLen; i++ {
		for _, movies := range providerResults {
			if i >= len(movies) {
				continue
			}
			movie := movies[i]
			matchedIdx := -1

			if movie.TMDBID != "" && movie.TMDBID != "0" {
				if idx, found := seenTMDB[movie.TMDBID]; found {
					matchedIdx = idx
				}
			}
			if matchedIdx == -1 && movie.IMDbID != "" {
				if idx, found := seenIMDb[movie.IMDbID]; found {
					matchedIdx = idx
				}
			}
			if matchedIdx == -1 && movie.ID != "" {
				if idx, found := seenID[movie.ID]; found {
					matchedIdx = idx
				}
			}

			slugKey := normalizeKey(movie.Slug)
			if matchedIdx == -1 && slugKey != "" {
				if idx, found := seenSlug[slugKey]; found && compatibleYear(allMovies[idx].Year, movie.Year) {
					matchedIdx = idx
				}
			}

			titleKey := normalizeKey(movie.Title)
			origTitleKey := normalizeKey(movie.OriginalTitle)
			if matchedIdx == -1 && titleKey != "" {
				for _, idx := range seenTitle[titleKey] {
					if compatibleYear(allMovies[idx].Year, movie.Year) {
						matchedIdx = idx
						break
					}
				}
			}
			if matchedIdx == -1 && origTitleKey != "" {
				for _, idx := range seenTitle[origTitleKey] {
					if compatibleYear(allMovies[idx].Year, movie.Year) {
						matchedIdx = idx
						break
					}
				}
			}

			if matchedIdx != -1 {
				h.mergeMovieMetadata(&allMovies[matchedIdx], &movie)
				continue
			}

			allMovies = append(allMovies, movie)
			currIdx := len(allMovies) - 1
			if movie.ID != "" {
				seenID[movie.ID] = currIdx
			}
			if movie.TMDBID != "" && movie.TMDBID != "0" {
				seenTMDB[movie.TMDBID] = currIdx
			}
			if movie.IMDbID != "" {
				seenIMDb[movie.IMDbID] = currIdx
			}
			if slugKey != "" {
				seenSlug[slugKey] = currIdx
			}
			if titleKey != "" {
				seenTitle[titleKey] = append(seenTitle[titleKey], currIdx)
			}
			if origTitleKey != "" && origTitleKey != titleKey {
				seenTitle[origTitleKey] = append(seenTitle[origTitleKey], currIdx)
			}
		}
	}

	return allMovies
}

func (h *Handler) mergeMovieMetadata(existing, incoming *models.RophimMovie) {
	if existing == nil || incoming == nil {
		return
	}

	if existing.Thumbnail == "" && incoming.Thumbnail != "" {
		existing.Thumbnail = incoming.Thumbnail
	}
	if existing.Backdrop == "" && incoming.Backdrop != "" {
		existing.Backdrop = incoming.Backdrop
	}
	if existing.OriginalTitle == "" && incoming.OriginalTitle != "" {
		existing.OriginalTitle = incoming.OriginalTitle
	}
	if existing.Description == "" && incoming.Description != "" {
		existing.Description = incoming.Description
	} else if len(incoming.Description) > len(existing.Description) {
		existing.Description = incoming.Description
	}
	if existing.Director == "" && incoming.Director != "" {
		existing.Director = incoming.Director
	}
	if existing.Genre == "" && incoming.Genre != "" {
		existing.Genre = incoming.Genre
	}
	if existing.Category == "" && incoming.Category != "" {
		existing.Category = incoming.Category
	}
	if existing.Country == "" && incoming.Country != "" {
		existing.Country = incoming.Country
	}
	if existing.TrailerURL == "" && incoming.TrailerURL != "" {
		existing.TrailerURL = incoming.TrailerURL
	}
	if existing.TMDBID == "" && incoming.TMDBID != "" && incoming.TMDBID != "0" {
		existing.TMDBID = incoming.TMDBID
	}
	if existing.IMDbID == "" && incoming.IMDbID != "" {
		existing.IMDbID = incoming.IMDbID
	}
	if existing.Year == 0 && incoming.Year > 0 {
		existing.Year = incoming.Year
	}

	if len(incoming.Cast) > 0 {
		seenCast := make(map[string]bool, len(existing.Cast))
		for _, c := range existing.Cast {
			seenCast[strings.ToLower(strings.TrimSpace(c))] = true
		}
		for _, c := range incoming.Cast {
			normCast := strings.ToLower(strings.TrimSpace(c))
			if normCast != "" && !seenCast[normCast] {
				seenCast[normCast] = true
				existing.Cast = append(existing.Cast, c)
			}
		}
	}

	isNewDetailed := strings.Contains(incoming.Quality, "Tập") || strings.Contains(incoming.Quality, "Hoàn tất") || strings.Contains(incoming.Quality, "1080")
	isExistingDetailed := strings.Contains(existing.Quality, "Tập") || strings.Contains(existing.Quality, "Hoàn tất")
	if isNewDetailed && !isExistingDetailed && incoming.Quality != "" {
		existing.Quality = incoming.Quality
	} else if existing.Quality == "" && incoming.Quality != "" {
		existing.Quality = incoming.Quality
	}

	epMap := make(map[string]int, len(existing.Episodes))
	for i, ep := range existing.Episodes {
		key := fmt.Sprintf("%d-%s", ep.Number, ep.ServerName)
		epMap[key] = i
	}

	for i := range incoming.Episodes {
		newEp := incoming.Episodes[i]
		key := fmt.Sprintf("%d-%s", newEp.Number, newEp.ServerName)
		if idx, exists := epMap[key]; exists {
			if existing.Episodes[idx].URL == "" && newEp.URL != "" {
				existing.Episodes[idx].URL = newEp.URL
				existing.Episodes[idx].Title = newEp.Title
			} else if !isDirectStreamURL(existing.Episodes[idx].URL) && isDirectStreamURL(newEp.URL) {
				if existing.Episodes[idx].EmbedURL == "" && strings.TrimSpace(existing.Episodes[idx].URL) != "" {
					existing.Episodes[idx].EmbedURL = existing.Episodes[idx].URL
				}
				existing.Episodes[idx].URL = newEp.URL
				if newEp.Title != "" {
					existing.Episodes[idx].Title = newEp.Title
				}
			}
			if len(existing.Episodes[idx].Subtitles) == 0 && len(newEp.Subtitles) > 0 {
				existing.Episodes[idx].Subtitles = newEp.Subtitles
			}
			if existing.Episodes[idx].EmbedURL == "" && newEp.EmbedURL != "" {
				existing.Episodes[idx].EmbedURL = newEp.EmbedURL
			}
		} else {
			epMap[key] = len(existing.Episodes)
			existing.Episodes = append(existing.Episodes, newEp)
		}
	}
}

// streamURLPriority ranks playback URLs for sorting and deduplication:
// 2 = direct HLS (.m3u8), 1 = direct video/DASH (.mp4/.mpd/.webm), 0 = embed or extractable HTTP(S) page.
func streamURLPriority(raw string) int {
	trimmed := strings.TrimSpace(raw)
	if trimmed == "" {
		return -1
	}
	lower := strings.ToLower(trimmed)
	if !strings.HasPrefix(lower, "http://") && !strings.HasPrefix(lower, "https://") {
		return -1
	}

	target := lower
	if parsed, err := url.Parse(lower); err == nil && parsed.Path != "" {
		target = parsed.Path
	}

	if strings.Contains(target, "embed.php") || strings.Contains(target, "/embed/") {
		return 0
	}
	if strings.Contains(target, ".m3u8") || strings.Contains(lower, ".m3u8") {
		return 2
	}
	if strings.Contains(target, ".mp4") || strings.Contains(target, ".mpd") || strings.Contains(target, ".webm") ||
		strings.Contains(lower, ".mp4") || strings.Contains(lower, ".mpd") || strings.Contains(lower, ".webm") {
		return 1
	}
	return 0
}

func isDirectStreamURL(raw string) bool {
	return streamURLPriority(raw) > 0
}

func moviesMatch(a, b *models.RophimMovie) bool {
	if a == nil || b == nil {
		return false
	}
	if a.TMDBID != "" && a.TMDBID != "0" && b.TMDBID == a.TMDBID {
		return true
	}
	if a.IMDbID != "" && b.IMDbID == a.IMDbID {
		return true
	}
	if sA, sB := normalizeKey(a.Slug), normalizeKey(b.Slug); sA != "" && sA == sB {
		return compatibleYear(a.Year, b.Year)
	}
	tA1, tA2 := normalizeKey(a.Title), normalizeKey(a.OriginalTitle)
	tB1, tB2 := normalizeKey(b.Title), normalizeKey(b.OriginalTitle)
	titleMatched := (tA1 != "" && (tA1 == tB1 || tA1 == tB2)) || (tA2 != "" && (tA2 == tB1 || tA2 == tB2))
	return titleMatched && compatibleYear(a.Year, b.Year)
}

func compatibleYear(y1, y2 int) bool {
	if y1 == 0 || y2 == 0 {
		return true
	}
	diff := y1 - y2
	if diff < 0 {
		diff = -diff
	}
	return diff <= 1
}

func normalizeKey(s string) string {
	if s == "" {
		return ""
	}
	s = strings.ToLower(s)
	t := transform.Chain(norm.NFD, runes.Remove(runes.In(unicode.Mn)), norm.NFC)
	if result, _, err := transform.String(t, s); err == nil {
		s = result
	}
	s = strings.ReplaceAll(s, "đ", "d")
	s = tagCleanerRegex.ReplaceAllString(s, "")
	return nonAlnumRegex.ReplaceAllString(s, "")
}
