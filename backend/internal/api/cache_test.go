package api

import (
	"context"
	"fmt"
	"net/http"
	"net/http/httptest"
	"net/url"
	"sync"
	"sync/atomic"
	"testing"
	"time"

	"streamflow-backend/internal/models"
	"streamflow-backend/internal/scraper"

	"github.com/go-chi/chi/v5"
)

type countingMovieProvider struct {
	detailCalls atomic.Int32
	homeCalls   atomic.Int32
}

func (p *countingMovieProvider) GetMoviesByCategory(category string, page int) ([]models.RophimMovie, error) {
	p.homeCalls.Add(1)
	return []models.RophimMovie{
		{ID: "m1", Title: "Movie 1", Slug: "movie-1", Thumbnail: "https://cdn.example.org/p1.jpg", Year: 2026},
	}, nil
}

func (p *countingMovieProvider) GetMoviesByCountry(string, int) ([]models.RophimMovie, error) {
	return nil, nil
}

func (p *countingMovieProvider) GetMovieDetail(slug string) (*models.RophimMovie, error) {
	p.detailCalls.Add(1)
	return &models.RophimMovie{
		ID:       "m1",
		Title:    "Movie 1",
		Slug:     slug,
		Provider: "CountingSource",
		Episodes: []models.Episode{
			{Number: 1, Title: "Ep 1", URL: "https://cdn.example.org/ep1.m3u8", ServerName: "Server 1"},
		},
	}, nil
}

func (p *countingMovieProvider) Search(string, int) ([]models.RophimMovie, error) {
	return nil, nil
}

func TestSWRCache_FreshStaleSingleflightEvictionAndClear(t *testing.T) {
	t.Run("coalesces concurrent misses via singleflight", func(t *testing.T) {
		c := newSWRCache[int](10, time.Minute, 5*time.Minute)
		var calls atomic.Int32
		gate := make(chan struct{})

		var wg sync.WaitGroup
		results := make([]int, 16)
		for i := 0; i < 16; i++ {
			wg.Add(1)
			go func(idx int) {
				defer wg.Done()
				val, err := c.GetOrFetch("same-key", func() (int, error) {
					n := calls.Add(1)
					<-gate
					return int(n * 100), nil
				})
				if err != nil {
					t.Errorf("unexpected error: %v", err)
				}
				results[idx] = val
			}(i)
		}
		time.Sleep(25 * time.Millisecond)
		close(gate)
		wg.Wait()

		if calls.Load() != 1 {
			t.Fatalf("expected singleflight calls=1, got %d", calls.Load())
		}
		for i, r := range results {
			if r != 100 {
				t.Fatalf("caller %d got %d, want 100", i, r)
			}
		}
	})

	t.Run("serves stale immediately and refreshes in background", func(t *testing.T) {
		c := newSWRCache[string](10, 20*time.Millisecond, time.Second)
		var calls atomic.Int32
		val1, err := c.GetOrFetch("swr-key", func() (string, error) {
			return fmt.Sprintf("v%d", calls.Add(1)), nil
		})
		if err != nil || val1 != "v1" {
			t.Fatalf("initial fetch got (%q, %v)", val1, err)
		}

		// Wait until past freshTTL but well inside staleTTL.
		time.Sleep(35 * time.Millisecond)

		val2, err := c.GetOrFetch("swr-key", func() (string, error) {
			return fmt.Sprintf("v%d", calls.Add(1)), nil
		})
		if err != nil || val2 != "v1" {
			t.Fatalf("stale hit should immediately return v1, got (%q, %v)", val2, err)
		}

		deadline := time.Now().Add(500 * time.Millisecond)
		for time.Now().Before(deadline) {
			if v, ok := c.Peek("swr-key"); ok && v == "v2" {
				break
			}
			time.Sleep(10 * time.Millisecond)
		}
		v, ok := c.Peek("swr-key")
		if !ok || v != "v2" {
			t.Fatalf("expected background refresh to populate v2, got (%q, %v)", v, ok)
		}
	})

	t.Run("evicts oldest entry at maxEntries and Clear wipes entries", func(t *testing.T) {
		c := newSWRCache[int](2, time.Minute, time.Minute)
		c.Set("k1", 1)
		time.Sleep(5 * time.Millisecond)
		c.Set("k2", 2)
		time.Sleep(5 * time.Millisecond)
		c.Set("k3", 3)

		if _, ok := c.Peek("k1"); ok {
			t.Fatalf("expected oldest key k1 to be evicted")
		}
		if v, ok := c.Peek("k2"); !ok || v != 2 {
			t.Fatalf("expected k2=2, got (%d, %v)", v, ok)
		}
		if v, ok := c.Peek("k3"); !ok || v != 3 {
			t.Fatalf("expected k3=3, got (%d, %v)", v, ok)
		}

		c.Clear()
		if _, ok := c.Peek("k2"); ok {
			t.Fatalf("expected k2 to be cleared after Clear()")
		}
	})
}

func TestGetMovieDetail_CachesAndInvalidates(t *testing.T) {
	prov := &countingMovieProvider{}
	h := &Handler{
		Providers:     []scraper.MovieProvider{prov},
		validateURLFn: func(string) error { return nil },
	}

	doReq := func(slug string) *httptest.ResponseRecorder {
		req := httptest.NewRequest(http.MethodGet, "/api/videos/"+slug, nil)
		rctx := chi.NewRouteContext()
		rctx.URLParams.Add("slug", slug)
		req = req.WithContext(context.WithValue(req.Context(), chi.RouteCtxKey, rctx))
		rec := httptest.NewRecorder()
		h.GetMovieDetail(rec, req)
		return rec
	}

	rec1 := doReq("movie-1")
	if rec1.Code != http.StatusOK {
		t.Fatalf("1st status=%d", rec1.Code)
	}
	if rec1.Header().Get("X-KV-Cache") != "MISS" {
		t.Fatalf("expected 1st X-KV-Cache=MISS, got %q", rec1.Header().Get("X-KV-Cache"))
	}

	rec2 := doReq("movie-1")
	if rec2.Code != http.StatusOK {
		t.Fatalf("2nd status=%d", rec2.Code)
	}
	if rec2.Header().Get("X-KV-Cache") != "HIT" {
		t.Fatalf("expected 2nd X-KV-Cache=HIT, got %q", rec2.Header().Get("X-KV-Cache"))
	}
	if prov.detailCalls.Load() != 1 {
		t.Fatalf("expected 1 upstream provider detail call, got %d", prov.detailCalls.Load())
	}

	h.InvalidateCaches()
	rec3 := doReq("movie-1")
	if rec3.Header().Get("X-KV-Cache") != "MISS" {
		t.Fatalf("expected 3rd X-KV-Cache=MISS after InvalidateCaches, got %q", rec3.Header().Get("X-KV-Cache"))
	}
	if prov.detailCalls.Load() != 2 {
		t.Fatalf("expected 2 upstream calls after invalidate, got %d", prov.detailCalls.Load())
	}
}

func TestStreamVideo_CachesRewrittenManifest(t *testing.T) {
	var upstreamHits atomic.Int32
	mux := http.NewServeMux()
	mux.HandleFunc("/ep1/index.m3u8", func(w http.ResponseWriter, r *http.Request) {
		upstreamHits.Add(1)
		w.Header().Set("Content-Type", "application/vnd.apple.mpegurl")
		_, _ = fmt.Fprint(w, "#EXTM3U\n#EXTINF:4.0,\nseg0.ts\n")
	})

	upstream := httptest.NewServer(mux)
	defer upstream.Close()

	h := &Handler{
		StreamClient:  upstream.Client(),
		validateURLFn: func(string) error { return nil },
	}

	target := "/api/stream?url=" + url.QueryEscape(upstream.URL+"/ep1/index.m3u8")

	rec1 := httptest.NewRecorder()
	h.StreamVideo(rec1, httptest.NewRequest(http.MethodGet, target, nil))
	if rec1.Code != http.StatusOK || rec1.Header().Get("X-KV-Cache") != "MISS" {
		t.Fatalf("1st response unexpected: status=%d cache=%q", rec1.Code, rec1.Header().Get("X-KV-Cache"))
	}

	rec2 := httptest.NewRecorder()
	h.StreamVideo(rec2, httptest.NewRequest(http.MethodGet, target, nil))
	if rec2.Code != http.StatusOK || rec2.Header().Get("X-KV-Cache") != "HIT" {
		t.Fatalf("2nd response unexpected: status=%d cache=%q", rec2.Code, rec2.Header().Get("X-KV-Cache"))
	}
	if upstreamHits.Load() != 1 {
		t.Fatalf("expected 1 upstream manifest hit, got %d", upstreamHits.Load())
	}
}
