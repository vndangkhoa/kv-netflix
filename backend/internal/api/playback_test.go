package api

import (
	"fmt"
	"net/http"
	"net/http/httptest"
	"net/url"
	"strings"
	"testing"

	"streamflow-backend/internal/models"
	"streamflow-backend/internal/scraper"
)

type stubMovieProvider struct {
	detailsBySlug map[string][]models.RophimMovie
	searchResults []models.RophimMovie
}

func (s *stubMovieProvider) GetMoviesByCategory(string, int) ([]models.RophimMovie, error) {
	return nil, nil
}

func (s *stubMovieProvider) GetMoviesByCountry(string, int) ([]models.RophimMovie, error) {
	return nil, nil
}

func (s *stubMovieProvider) GetMovieDetail(slug string) (*models.RophimMovie, error) {
	list, ok := s.detailsBySlug[slug]
	if !ok || len(list) == 0 {
		return nil, fmt.Errorf("not found")
	}
	m := list[0]
	return &m, nil
}

func (s *stubMovieProvider) GetMovieDetails(slug string) ([]models.RophimMovie, error) {
	list, ok := s.detailsBySlug[slug]
	if !ok || len(list) == 0 {
		return nil, fmt.Errorf("not found")
	}
	return list, nil
}

func (s *stubMovieProvider) Search(string, int) ([]models.RophimMovie, error) {
	return s.searchResults, nil
}

func TestFetchMovieDetail_PreservesEmbedAndExtensionlessEpisodesAndSortsPriority(t *testing.T) {
	provA := &stubMovieProvider{
		detailsBySlug: map[string][]models.RophimMovie{
			"sample-show": {
				{
					ID:       "srcA-1",
					Title:    "Sample Show",
					Slug:     "sample-show",
					Provider: "Alpha",
					Episodes: []models.Episode{
						{
							Number:     1,
							Title:      "Ep 1",
							URL:        "",
							EmbedURL:   "https://player.example.org/embed/1",
							ServerName: "Mirror A",
							Subtitles:  []models.SubtitleTrack{{Label: "EN", Lang: "en", URL: "https://subs.example.org/1.vtt"}},
						},
						{
							Number:     1,
							Title:      "Ep 1",
							URL:        "https://cdn.example.org/watch/ep1",
							ServerName: "Extractable",
						},
					},
				},
			},
		},
	}

	provB := &stubMovieProvider{
		detailsBySlug: map[string][]models.RophimMovie{
			"sample-show": {
				{
					ID:       "srcB-1",
					Title:    "Sample Show",
					Slug:     "sample-show",
					Provider: "Alpha",
					Episodes: []models.Episode{
						{
							Number:     1,
							Title:      "Ep 1 Direct",
							URL:        "https://cdn.example.org/hls/ep1/index.m3u8",
							ServerName: "Mirror A",
						},
					},
				},
				{
					ID:       "srcC-1",
					Title:    "Sample Show",
					Slug:     "sample-show",
					Provider: "Beta",
					Episodes: []models.Episode{
						{
							Number:     1,
							Title:      "Ep 1 MP4",
							URL:        "https://cdn.example.org/video/ep1.mp4",
							ServerName: "MP4 Server",
						},
					},
				},
			},
		},
	}

	h := &Handler{
		Providers: []scraper.MovieProvider{provA, provB},
	}

	movie, err := h.fetchMovieDetail("sample-show")
	if err != nil {
		t.Fatalf("fetchMovieDetail failed: %v", err)
	}
	if len(movie.Episodes) != 3 {
		t.Fatalf("expected 3 deduplicated episodes across servers, got %d (%+v)", len(movie.Episodes), movie.Episodes)
	}

	// Sorted order: HLS (.m3u8) first, MP4 second, extensionless/embed third.
	if !strings.Contains(movie.Episodes[0].URL, ".m3u8") {
		t.Fatalf("expected first episode to be .m3u8, got %q", movie.Episodes[0].URL)
	}
	if movie.Episodes[0].EmbedURL != "https://player.example.org/embed/1" {
		t.Fatalf("expected kept .m3u8 episode to preserve EmbedURL fallback, got %q", movie.Episodes[0].EmbedURL)
	}
	if len(movie.Episodes[0].Subtitles) != 1 {
		t.Fatalf("expected kept .m3u8 episode to preserve Subtitles, got %d", len(movie.Episodes[0].Subtitles))
	}
	if !strings.Contains(movie.Episodes[1].URL, ".mp4") {
		t.Fatalf("expected second episode to be .mp4, got %q", movie.Episodes[1].URL)
	}
	if movie.Episodes[2].URL != "https://cdn.example.org/watch/ep1" {
		t.Fatalf("expected third episode to preserve extensionless URL, got %q", movie.Episodes[2].URL)
	}
}

func TestStreamVideo_RedirectExtensionlessHLS403RetryAndBinaryPassthrough(t *testing.T) {
	mux := http.NewServeMux()
	mux.HandleFunc("/redirect.m3u8", func(w http.ResponseWriter, r *http.Request) {
		http.Redirect(w, r, "/cdn/v2/master.m3u8", http.StatusFound)
	})
	mux.HandleFunc("/cdn/v2/master.m3u8", func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Content-Type", "application/vnd.apple.mpegurl")
		_, _ = fmt.Fprint(w, "#EXTM3U\n#EXTINF:6.0,\nseg0.ts\n")
	})
	mux.HandleFunc("/token-stream", func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Content-Type", "text/plain")
		_, _ = fmt.Fprint(w, "\xef\xbb\xbf#EXTM3U\n#EXTINF:5.0,\n/chunks/chunk1.ts\n")
	})
	mux.HandleFunc("/strict-cdn/video.mp4", func(w http.ResponseWriter, r *http.Request) {
		if r.Header.Get("Origin") != "" || r.Header.Get("Referer") != "" {
			http.Error(w, "hotlink blocked", http.StatusForbidden)
			return
		}
		w.Header().Set("Content-Type", "video/mp4")
		_, _ = fmt.Fprint(w, "MP4DATA-OK")
	})
	mux.HandleFunc("/segment.bin", func(w http.ResponseWriter, r *http.Request) {
		w.Header().Set("Content-Type", "application/octet-stream")
		_, _ = fmt.Fprint(w, "BINARY-PREFIX-12345")
	})

	upstream := httptest.NewServer(mux)
	defer upstream.Close()

	h := &Handler{
		StreamClient:  upstream.Client(),
		validateURLFn: func(string) error { return nil },
	}

	t.Run("redirect resolves relative segment against final URL", func(t *testing.T) {
		req := httptest.NewRequest(http.MethodGet, "/api/stream?url="+url.QueryEscape(upstream.URL+"/redirect.m3u8"), nil)
		rec := httptest.NewRecorder()
		h.StreamVideo(rec, req)
		if rec.Code != http.StatusOK {
			t.Fatalf("expected 200, got %d: %s", rec.Code, rec.Body.String())
		}
		expected := "/api/stream?url=" + url.QueryEscape(upstream.URL+"/cdn/v2/seg0.ts")
		if !strings.Contains(rec.Body.String(), expected) {
			t.Fatalf("expected rewritten redirected segment %q in:\n%s", expected, rec.Body.String())
		}
	})

	t.Run("extensionless BOM text/plain HLS is sniffed and rewritten", func(t *testing.T) {
		req := httptest.NewRequest(http.MethodGet, "/api/stream?url="+url.QueryEscape(upstream.URL+"/token-stream"), nil)
		rec := httptest.NewRecorder()
		h.StreamVideo(rec, req)
		if rec.Code != http.StatusOK {
			t.Fatalf("expected 200, got %d", rec.Code)
		}
		if ct := rec.Header().Get("Content-Type"); ct != "application/vnd.apple.mpegurl" {
			t.Fatalf("expected mpegurl content-type, got %q", ct)
		}
		expected := "/api/stream?url=" + url.QueryEscape(upstream.URL+"/chunks/chunk1.ts")
		if !strings.Contains(rec.Body.String(), expected) {
			t.Fatalf("expected rewritten segment %q in:\n%s", expected, rec.Body.String())
		}
	})

	t.Run("403 with synthetic Origin/Referer retries cleanly without them", func(t *testing.T) {
		req := httptest.NewRequest(http.MethodGet, "/api/stream?url="+url.QueryEscape(upstream.URL+"/strict-cdn/video.mp4"), nil)
		rec := httptest.NewRecorder()
		h.StreamVideo(rec, req)
		if rec.Code != http.StatusOK {
			t.Fatalf("expected 200 after 403 retry, got %d: %s", rec.Code, rec.Body.String())
		}
		if rec.Body.String() != "MP4DATA-OK" {
			t.Fatalf("unexpected body: %q", rec.Body.String())
		}
	})

	t.Run("non-HLS binary payload preserves peeked prefix bytes", func(t *testing.T) {
		req := httptest.NewRequest(http.MethodGet, "/api/stream?url="+url.QueryEscape(upstream.URL+"/segment.bin"), nil)
		rec := httptest.NewRecorder()
		h.StreamVideo(rec, req)
		if rec.Code != http.StatusOK {
			t.Fatalf("expected 200, got %d", rec.Code)
		}
		if rec.Body.String() != "BINARY-PREFIX-12345" {
			t.Fatalf("peeked bytes corrupted: %q", rec.Body.String())
		}
	})
}
