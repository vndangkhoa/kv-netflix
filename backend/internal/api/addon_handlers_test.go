package api

import (
	"bytes"
	"encoding/json"
	"net/http"
	"net/http/httptest"
	"testing"

	"streamflow-backend/internal/addon"
	"streamflow-backend/internal/models"

	"github.com/glebarez/sqlite"
	"github.com/go-chi/chi/v5"
	"gorm.io/gorm"
)

func TestAddonHandlers_AddToggleAndMultiServerDedup(t *testing.T) {
	db, err := gorm.Open(sqlite.Open(":memory:"), &gorm.Config{})
	if err != nil {
		t.Fatalf("open sqlite: %v", err)
	}
	if err := db.AutoMigrate(&models.ScraperAddon{}); err != nil {
		t.Fatalf("automigrate: %v", err)
	}

	// Mock external kv-scraper returning 2 overlapping items & 2 detail records (?all=1).
	addonSrv := httptest.NewServer(http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		switch r.URL.Path {
		case "/manifest.json":
			_ = json.NewEncoder(w).Encode(addon.AddonManifest{
				ID:           "kv-scraper-test",
				Name:         "Test External Scraper",
				Version:      "1.0.0",
				Description:  "Test scraper addon",
				Capabilities: []string{"movie", "search"},
				SourceCount:  2,
			})
		case "/api/catalog":
			_ = json.NewEncoder(w).Encode([]models.RophimMovie{
				{
					ID:        "a-1",
					Title:     "Big Buck Bunny",
					Slug:      "big-buck-bunny",
					Thumbnail: "https://cdn.example.org/bbb.jpg",
					Year:      2008,
					TMDBID:    "10378",
				},
				{
					ID:        "b-1",
					Title:     "Big Buck Bunny (HD)",
					Slug:      "big-buck-bunny-cc",
					Thumbnail: "https://cdn.example.org/bbb.jpg",
					Year:      2008,
					TMDBID:    "10378",
				},
			})
		case "/api/movie/big-buck-bunny":
			_ = json.NewEncoder(w).Encode([]models.RophimMovie{
				{
					ID:        "a-1",
					Title:     "Big Buck Bunny",
					Slug:      "big-buck-bunny",
					Thumbnail: "https://cdn.example.org/bbb.jpg",
					Year:      2008,
					TMDBID:    "10378",
					Provider:  "Mirror A",
					Episodes: []models.Episode{
						{Number: 1, Title: "Full", URL: "https://cdn-a.example.org/bbb.m3u8", ServerName: "Mirror A - HLS"},
					},
				},
				{
					ID:        "b-1",
					Title:     "Big Buck Bunny",
					Slug:      "big-buck-bunny-cc",
					Year:      2008,
					TMDBID:    "10378",
					Provider:  "Mirror B",
					Episodes: []models.Episode{
						{Number: 1, Title: "Full", URL: "https://cdn-b.example.org/bbb.m3u8", ServerName: "Mirror B - HLS"},
					},
				},
			})
		default:
			http.NotFound(w, r)
		}
	}))
	defer addonSrv.Close()

	mgr := addon.NewManager(db, true)
	h := NewHandler(nil, nil, nil, nil, nil, nil, "test-secret")
	h.AddonManager = mgr

	router := chi.NewRouter()
	router.Route("/api", func(r chi.Router) {
		RegisterRoutes(r, h)
	})

	// 1. Register addon via POST /api/addons.
	req := httptest.NewRequest(http.MethodPost, "/api/addons", bytes.NewBufferString(`{"url":"`+addonSrv.URL+`"}`))
	rec := httptest.NewRecorder()
	router.ServeHTTP(rec, req)
	if rec.Code != http.StatusCreated {
		t.Fatalf("expected 201 on POST /api/addons, got %d: %s", rec.Code, rec.Body.String())
	}

	// 2. Detail endpoint merges both Mirror A and Mirror B servers cleanly.
	detReq := httptest.NewRequest(http.MethodGet, "/api/videos/big-buck-bunny", nil)
	detRec := httptest.NewRecorder()
	router.ServeHTTP(detRec, detReq)
	if detRec.Code != http.StatusOK {
		t.Fatalf("expected 200 on movie detail, got %d", detRec.Code)
	}
	var movie models.RophimMovie
	if err := json.NewDecoder(detRec.Body).Decode(&movie); err != nil {
		t.Fatalf("decode movie: %v", err)
	}
	if len(movie.Episodes) != 2 {
		t.Fatalf("expected 2 merged episode servers, got %d", len(movie.Episodes))
	}

	// 3. Toggle addon OFF -> detail returns 404 (no active providers).
	togReq := httptest.NewRequest(http.MethodPatch, "/api/addons/1", bytes.NewBufferString(`{"enabled":false}`))
	togRec := httptest.NewRecorder()
	router.ServeHTTP(togRec, togReq)
	if togRec.Code != http.StatusOK {
		t.Fatalf("expected 200 on toggle off, got %d", togRec.Code)
	}

	detReq2 := httptest.NewRequest(http.MethodGet, "/api/videos/big-buck-bunny", nil)
	detRec2 := httptest.NewRecorder()
	router.ServeHTTP(detRec2, detReq2)
	if detRec2.Code != http.StatusNotFound {
		t.Fatalf("expected 404 after disabling addon, got %d", detRec2.Code)
	}
}
