package service

import (
	"bytes"
	"context"
	"crypto/md5"
	"crypto/tls"
	"fmt"
	"image"
	"image/jpeg"
	"image/png"
	_ "golang.org/x/image/webp"
	"io"
	"net/http"
	"net/url"
	"os"
	"path/filepath"
	"sort"
	"strings"
	"sync"
	"time"

	"golang.org/x/image/draw"
)

const (
	CacheDir             = "cache/images"
	maxImageBytes        = 10 << 20
	passthroughMaxBytes  = 100 * 1024
	defaultMemCacheMax   = 2000
	defaultMemCacheTTL   = 30 * time.Minute
	diskCacheMaxAge      = 14 * 24 * time.Hour
	diskCacheMaxFiles    = 2500
	maxWarmBatch         = 18
)

type cacheEntry struct {
	data        []byte
	contentType string
	created     time.Time
}

type inflightCall struct {
	wg          sync.WaitGroup
	data        []byte
	contentType string
	err         error
}

type ImageService struct {
	cacheDir    string
	client      *http.Client
	memCache    map[string]*cacheEntry
	memCacheMu  sync.RWMutex
	memCacheMax int
	inFlightMu  sync.Mutex
	inFlight    map[string]*inflightCall
	warmSem     chan struct{}
}

func NewImageService() *ImageService {
	return NewImageServiceWithDir(CacheDir)
}

func NewImageServiceWithDir(cacheDir string) *ImageService {
	if strings.TrimSpace(cacheDir) == "" {
		cacheDir = CacheDir
	}
	_ = os.MkdirAll(cacheDir, 0755)

	tr := &http.Transport{
		TLSClientConfig:     &tls.Config{InsecureSkipVerify: true},
		ForceAttemptHTTP2:   true,
		MaxIdleConns:        150,
		MaxIdleConnsPerHost: 32,
		MaxConnsPerHost:     64,
		IdleConnTimeout:     90 * time.Second,
	}

	svc := &ImageService{
		cacheDir: cacheDir,
		client: &http.Client{
			Transport: tr,
			Timeout:   6 * time.Second,
		},
		memCache:    make(map[string]*cacheEntry),
		memCacheMax: defaultMemCacheMax,
		inFlight:    make(map[string]*inflightCall),
		warmSem:     make(chan struct{}, 6),
	}

	go func() {
		memTicker := time.NewTicker(5 * time.Minute)
		diskTicker := time.NewTicker(30 * time.Minute)
		defer memTicker.Stop()
		defer diskTicker.Stop()
		for {
			select {
			case <-memTicker.C:
				svc.evictMemCache()
			case <-diskTicker.C:
				svc.cleanupDiskCache()
			}
		}
	}()

	return svc
}

// normalizeWidth snaps requested image widths into canonical cache buckets.
func normalizeWidth(width int) int {
	switch {
	case width <= 0:
		return 0
	case width <= 180:
		return 160
	case width <= 420:
		return 360
	case width <= 760:
		return 640
	default:
		return 1280
	}
}

// ImageCacheKey returns the deterministic cache key for a URL and normalized width bucket.
func ImageCacheKey(urlStr string, width int) string {
	bucket := normalizeWidth(width)
	hash := md5.Sum([]byte(fmt.Sprintf("%s_%d", urlStr, bucket)))
	return fmt.Sprintf("%x", hash)
}

func isBrowserNativeImage(contentType string) bool {
	ct := strings.ToLower(strings.TrimSpace(strings.Split(contentType, ";")[0]))
	switch ct {
	case "image/webp", "image/jpeg", "image/jpg", "image/png", "image/avif":
		return true
	default:
		return false
	}
}

func normalizeContentType(rawCT string, data []byte) string {
	ct := strings.ToLower(strings.TrimSpace(strings.Split(rawCT, ";")[0]))
	if ct == "" || !strings.HasPrefix(ct, "image/") {
		ct = strings.ToLower(strings.TrimSpace(strings.Split(http.DetectContentType(data), ";")[0]))
	}
	if ct == "image/jpg" {
		ct = "image/jpeg"
	}
	return ct
}

func extForContentType(ct string) string {
	switch strings.ToLower(ct) {
	case "image/webp":
		return ".webp"
	case "image/png":
		return ".png"
	case "image/avif":
		return ".avif"
	default:
		return ".jpg"
	}
}

var diskCacheExtensions = []struct {
	ext string
	ct  string
}{
	{".webp", "image/webp"},
	{".jpg", "image/jpeg"},
	{".png", "image/png"},
	{".avif", "image/avif"},
}

func (s *ImageService) lookupCache(cacheKey string) ([]byte, string, bool) {
	s.memCacheMu.RLock()
	if entry, ok := s.memCache[cacheKey]; ok {
		s.memCacheMu.RUnlock()
		return entry.data, entry.contentType, true
	}
	s.memCacheMu.RUnlock()

	for _, cand := range diskCacheExtensions {
		p := filepath.Join(s.cacheDir, cacheKey+cand.ext)
		if data, err := os.ReadFile(p); err == nil && len(data) > 0 {
			s.setMemCache(cacheKey, data, cand.ct)
			return data, cand.ct, true
		}
	}
	return nil, "", false
}

func (s *ImageService) evictMemCache() {
	s.memCacheMu.Lock()
	defer s.memCacheMu.Unlock()
	cutoff := time.Now().Add(-defaultMemCacheTTL)
	for k, v := range s.memCache {
		if v.created.Before(cutoff) {
			delete(s.memCache, k)
		}
	}
}

func (s *ImageService) cleanupDiskCache() {
	entries, err := os.ReadDir(s.cacheDir)
	if err != nil {
		return
	}
	type diskItem struct {
		path    string
		modTime time.Time
	}
	var kept []diskItem
	cutoff := time.Now().Add(-diskCacheMaxAge)
	for _, ent := range entries {
		if ent.IsDir() {
			continue
		}
		info, err := ent.Info()
		if err != nil {
			continue
		}
		p := filepath.Join(s.cacheDir, ent.Name())
		if info.ModTime().Before(cutoff) {
			_ = os.Remove(p)
			continue
		}
		kept = append(kept, diskItem{path: p, modTime: info.ModTime()})
	}
	if len(kept) <= diskCacheMaxFiles {
		return
	}
	sort.Slice(kept, func(i, j int) bool {
		return kept[i].modTime.Before(kept[j].modTime)
	})
	excess := len(kept) - diskCacheMaxFiles
	for i := 0; i < excess; i++ {
		_ = os.Remove(kept[i].path)
	}
}

func (s *ImageService) GetProxiedImage(urlStr string, width int) ([]byte, string, error) {
	return s.getProxiedImageWithTimeout(context.Background(), urlStr, width)
}

func (s *ImageService) getProxiedImageWithTimeout(ctx context.Context, urlStr string, width int) ([]byte, string, error) {
	bucketWidth := normalizeWidth(width)
	cacheKey := ImageCacheKey(urlStr, bucketWidth)

	if data, ct, ok := s.lookupCache(cacheKey); ok {
		return data, ct, nil
	}

	// Coalesce concurrent upstream fetches for the same cache key.
	s.inFlightMu.Lock()
	if call, exists := s.inFlight[cacheKey]; exists {
		s.inFlightMu.Unlock()
		call.wg.Wait()
		return call.data, call.contentType, call.err
	}
	call := &inflightCall{}
	call.wg.Add(1)
	s.inFlight[cacheKey] = call
	s.inFlightMu.Unlock()

	defer func() {
		call.wg.Done()
		s.inFlightMu.Lock()
		delete(s.inFlight, cacheKey)
		s.inFlightMu.Unlock()
	}()

	// Re-check cache after acquiring single-flight slot.
	if data, ct, ok := s.lookupCache(cacheKey); ok {
		call.data, call.contentType = data, ct
		return data, ct, nil
	}

	req, err := http.NewRequestWithContext(ctx, http.MethodGet, urlStr, nil)
	if err != nil {
		call.err = err
		return nil, "", err
	}
	req.Header.Set("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36")
	req.Header.Set("Accept", "image/avif,image/webp,image/apng,image/svg+xml,image/*,*/*;q=0.8")
	if parsedU, err := url.Parse(urlStr); err == nil && parsedU.Host != "" {
		req.Header.Set("Referer", fmt.Sprintf("%s://%s/", parsedU.Scheme, parsedU.Host))
	}

	resp, err := s.client.Do(req)
	if err != nil {
		call.err = err
		return nil, "", err
	}
	defer resp.Body.Close()

	if resp.StatusCode != http.StatusOK {
		call.err = fmt.Errorf("image fetch failed: %d", resp.StatusCode)
		return nil, "", call.err
	}

	rawData, err := io.ReadAll(io.LimitReader(resp.Body, maxImageBytes))
	if err != nil || len(rawData) == 0 {
		call.err = fmt.Errorf("empty or error reading image: %v", err)
		return nil, "", call.err
	}

	contentType := normalizeContentType(resp.Header.Get("Content-Type"), rawData)
	if !strings.HasPrefix(contentType, "image/") {
		call.err = fmt.Errorf("invalid image content type: %s", contentType)
		return nil, "", call.err
	}

	// Fast zero-reencode passthrough when upstream format is browser-native and already sized cleanly.
	cfg, _, cfgErr := image.DecodeConfig(bytes.NewReader(rawData))
	if isBrowserNativeImage(contentType) &&
		(bucketWidth == 0 ||
			(cfgErr == nil && cfg.Width > 0 && cfg.Width <= bucketWidth) ||
			len(rawData) <= passthroughMaxBytes) {
		s.storeCache(cacheKey, rawData, contentType)
		call.data, call.contentType = rawData, contentType
		return rawData, contentType, nil
	}

	// Decode for downscaling oversized images.
	var img image.Image
	switch contentType {
	case "image/jpeg":
		img, err = jpeg.Decode(bytes.NewReader(rawData))
	case "image/png":
		img, err = png.Decode(bytes.NewReader(rawData))
	default:
		img, _, err = image.Decode(bytes.NewReader(rawData))
	}
	if err != nil {
		s.storeCache(cacheKey, rawData, contentType)
		call.data, call.contentType = rawData, contentType
		return rawData, contentType, nil
	}

	bounds := img.Bounds()
	if bucketWidth > 0 && bounds.Dx() > bucketWidth {
		ratio := float64(bucketWidth) / float64(bounds.Dx())
		height := int(float64(bounds.Dy()) * ratio)
		if height < 1 {
			height = 1
		}
		dst := image.NewRGBA(image.Rect(0, 0, bucketWidth, height))
		if bucketWidth <= 160 {
			draw.NearestNeighbor.Scale(dst, dst.Bounds(), img, bounds, draw.Over, nil)
		} else {
			draw.ApproxBiLinear.Scale(dst, dst.Bounds(), img, bounds, draw.Over, nil)
		}
		img = dst
	}

	quality := 82
	if bucketWidth > 0 && bucketWidth <= 420 {
		quality = 78
	}

	var buf bytes.Buffer
	if err := jpeg.Encode(&buf, img, &jpeg.Options{Quality: quality}); err != nil {
		s.storeCache(cacheKey, rawData, contentType)
		call.data, call.contentType = rawData, contentType
		return rawData, contentType, nil
	}

	outData := buf.Bytes()
	s.storeCache(cacheKey, outData, "image/jpeg")
	call.data, call.contentType = outData, "image/jpeg"
	return outData, "image/jpeg", nil
}

// WarmURLs asynchronously pre-fetches uncached image URLs with bounded concurrency.
func (s *ImageService) WarmURLs(urls []string, width int) {
	if len(urls) == 0 {
		return
	}
	bucketWidth := normalizeWidth(width)
	seen := make(map[string]bool, len(urls))
	var batch []string
	for _, raw := range urls {
		u := strings.TrimSpace(raw)
		if u == "" || seen[u] {
			continue
		}
		if !strings.HasPrefix(u, "http://") && !strings.HasPrefix(u, "https://") {
			continue
		}
		seen[u] = true
		key := ImageCacheKey(u, bucketWidth)
		if _, _, ok := s.lookupCache(key); ok {
			continue
		}
		batch = append(batch, u)
		if len(batch) >= maxWarmBatch {
			break
		}
	}
	if len(batch) == 0 {
		return
	}

	go func() {
		for _, target := range batch {
			targetURL := target
			s.warmSem <- struct{}{}
			go func() {
				defer func() { <-s.warmSem }()
				ctx, cancel := context.WithTimeout(context.Background(), 4*time.Second)
				defer cancel()
				_, _, _ = s.getProxiedImageWithTimeout(ctx, targetURL, bucketWidth)
			}()
		}
	}()
}

func (s *ImageService) storeCache(cacheKey string, data []byte, contentType string) {
	s.setMemCache(cacheKey, data, contentType)
	ext := extForContentType(contentType)
	cachePath := filepath.Join(s.cacheDir, cacheKey+ext)
	go func() { _ = os.WriteFile(cachePath, data, 0644) }()
}

func (s *ImageService) setMemCache(key string, data []byte, contentType string) {
	s.memCacheMu.Lock()
	defer s.memCacheMu.Unlock()

	if len(s.memCache) >= s.memCacheMax {
		var oldestKey string
		var oldestTime time.Time
		for k, v := range s.memCache {
			if oldestKey == "" || v.created.Before(oldestTime) {
				oldestKey = k
				oldestTime = v.created
			}
		}
		if oldestKey != "" {
			delete(s.memCache, oldestKey)
		}
	}

	s.memCache[key] = &cacheEntry{
		data:        data,
		contentType: contentType,
		created:     time.Now(),
	}
}
