package service

import (
	"bytes"
	"image"
	"image/color"
	"image/jpeg"
	"image/png"
	"net/http"
	"net/http/httptest"
	"os"
	"path/filepath"
	"sync"
	"sync/atomic"
	"testing"
	"time"
)

func TestNormalizeWidth(t *testing.T) {
	cases := []struct {
		in   int
		want int
	}{
		{0, 0},
		{-10, 0},
		{60, 160},
		{180, 160},
		{300, 360},
		{420, 360},
		{500, 640},
		{760, 640},
		{1280, 1280},
	}
	for _, tc := range cases {
		if got := normalizeWidth(tc.in); got != tc.want {
			t.Fatalf("normalizeWidth(%d) = %d, want %d", tc.in, got, tc.want)
		}
	}
}

func TestImageService_PassthroughAndDiskExtension(t *testing.T) {
	// Small PNG should pass through without JPEG re-encoding and persist on disk as .png.
	img := image.NewRGBA(image.Rect(0, 0, 200, 300))
	var rawBuf bytes.Buffer
	if err := png.Encode(&rawBuf, img); err != nil {
		t.Fatalf("png.Encode: %v", err)
	}
	rawBytes := rawBuf.Bytes()

	var hits atomic.Int32
	srv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		hits.Add(1)
		w.Header().Set("Content-Type", "image/png")
		_, _ = w.Write(rawBytes)
	}))
	defer srv.Close()

	dir := t.TempDir()
	svc := NewImageServiceWithDir(dir)
	targetURL := srv.URL + "/poster.png"

	got, ct, err := svc.GetProxiedImage(targetURL, 360)
	if err != nil {
		t.Fatalf("GetProxiedImage: %v", err)
	}
	if ct != "image/png" {
		t.Fatalf("expected image/png passthrough, got %q", ct)
	}
	if !bytes.Equal(got, rawBytes) {
		t.Fatal("expected exact passthrough bytes without re-encoding")
	}

	// Wait briefly for async disk write, clear RAM cache, then verify disk hit without upstream call.
	diskPath := filepath.Join(dir, ImageCacheKey(targetURL, 360)+".png")
	deadline := time.Now().Add(500 * time.Millisecond)
	for time.Now().Before(deadline) {
		if _, statErr := os.Stat(diskPath); statErr == nil {
			break
		}
		time.Sleep(10 * time.Millisecond)
	}
	if _, statErr := os.Stat(diskPath); statErr != nil {
		t.Fatalf("expected persisted disk cache file %s: %v", diskPath, statErr)
	}

	svc.memCacheMu.Lock()
	svc.memCache = make(map[string]*cacheEntry)
	svc.memCacheMu.Unlock()

	got2, ct2, err := svc.GetProxiedImage(targetURL, 300) // snaps to 360 bucket!
	if err != nil {
		t.Fatalf("GetProxiedImage disk fallback: %v", err)
	}
	if ct2 != "image/png" || !bytes.Equal(got2, rawBytes) {
		t.Fatalf("disk cache mismatch: ct=%q len=%d", ct2, len(got2))
	}
	if hits.Load() != 1 {
		t.Fatalf("expected 1 upstream hit total, got %d", hits.Load())
	}
}

func TestImageService_DownscalesOversizedJPEG(t *testing.T) {
	// Generate noisy 1200x1600 JPEG > 100KB so resize path is exercised cleanly.
	img := image.NewRGBA(image.Rect(0, 0, 1200, 1600))
	for y := 0; y < 1600; y++ {
		for x := 0; x < 1200; x++ {
			img.SetRGBA(x, y, color.RGBA{
				R: uint8((x*7 + y*13) % 255),
				G: uint8((x*11 + y*5) % 255),
				B: uint8((x*3 + y*17) % 255),
				A: 255,
			})
		}
	}
	var rawBuf bytes.Buffer
	if err := jpeg.Encode(&rawBuf, img, &jpeg.Options{Quality: 95}); err != nil {
		t.Fatalf("jpeg.Encode: %v", err)
	}
	if rawBuf.Len() <= passthroughMaxBytes {
		t.Fatalf("test fixture too small (%d bytes), expected > %d", rawBuf.Len(), passthroughMaxBytes)
	}

	srv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Content-Type", "image/jpeg")
		_, _ = w.Write(rawBuf.Bytes())
	}))
	defer srv.Close()

	svc := NewImageServiceWithDir(t.TempDir())
	out, ct, err := svc.GetProxiedImage(srv.URL+"/large.jpg", 300) // bucket 360
	if err != nil {
		t.Fatalf("GetProxiedImage: %v", err)
	}
	if ct != "image/jpeg" {
		t.Fatalf("expected image/jpeg, got %q", ct)
	}
	cfg, _, err := image.DecodeConfig(bytes.NewReader(out))
	if err != nil {
		t.Fatalf("DecodeConfig: %v", err)
	}
	if cfg.Width != 360 {
		t.Fatalf("expected resized width 360, got %d", cfg.Width)
	}
}

func TestImageService_CoalescesConcurrentRequests(t *testing.T) {
	img := image.NewRGBA(image.Rect(0, 0, 100, 150))
	var rawBuf bytes.Buffer
	_ = jpeg.Encode(&rawBuf, img, &jpeg.Options{Quality: 85})
	rawBytes := rawBuf.Bytes()

	var hits atomic.Int32
	srv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		hits.Add(1)
		time.Sleep(40 * time.Millisecond)
		w.Header().Set("Content-Type", "image/jpeg")
		_, _ = w.Write(rawBytes)
	}))
	defer srv.Close()

	svc := NewImageServiceWithDir(t.TempDir())
	targetURL := srv.URL + "/shared.jpg"

	const workers = 12
	var wg sync.WaitGroup
	errs := make(chan error, workers)
	for i := 0; i < workers; i++ {
		wg.Add(1)
		go func() {
			defer wg.Done()
			data, ct, err := svc.GetProxiedImage(targetURL, 360)
			if err != nil {
				errs <- err
				return
			}
			if ct != "image/jpeg" || !bytes.Equal(data, rawBytes) {
				errs <- os.ErrInvalid
			}
		}()
	}
	wg.Wait()
	close(errs)

	for err := range errs {
		t.Fatalf("concurrent worker error: %v", err)
	}
	if got := hits.Load(); got != 1 {
		t.Fatalf("expected exactly 1 upstream fetch for %d concurrent callers, got %d", workers, got)
	}
}

func TestImageService_WarmURLsPrePopulatesCache(t *testing.T) {
	img := image.NewRGBA(image.Rect(0, 0, 80, 120))
	var rawBuf bytes.Buffer
	_ = png.Encode(&rawBuf, img)
	rawBytes := rawBuf.Bytes()

	var hits atomic.Int32
	srv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		hits.Add(1)
		w.Header().Set("Content-Type", "image/png")
		_, _ = w.Write(rawBytes)
	}))
	defer srv.Close()

	svc := NewImageServiceWithDir(t.TempDir())
	targetURL := srv.URL + "/warm-cover.png"
	svc.WarmURLs([]string{targetURL, targetURL}, 360)

	deadline := time.Now().Add(1 * time.Second)
	key := ImageCacheKey(targetURL, 360)
	var warmed bool
	for time.Now().Before(deadline) {
		if _, _, ok := svc.lookupCache(key); ok {
			warmed = true
			break
		}
		time.Sleep(15 * time.Millisecond)
	}
	if !warmed {
		t.Fatal("expected WarmURLs to populate cache")
	}
	if hits.Load() != 1 {
		t.Fatalf("expected 1 upstream fetch for deduplicated WarmURLs, got %d", hits.Load())
	}
}
