package main

import (
	"context"
	"log"
	"mime"
	"net/http"
	"os"
	"os/signal"
	"path/filepath"
	"strings"
	"syscall"
	"time"

	"streamflow-backend/internal/addon"
	"streamflow-backend/internal/api"
	"streamflow-backend/internal/config"
	"streamflow-backend/internal/database"
	"streamflow-backend/internal/scraper"
	"streamflow-backend/internal/service"

	"github.com/go-chi/chi/v5"
	"github.com/go-chi/chi/v5/middleware"
	"github.com/go-chi/cors"
)

func main() {
	_ = mime.AddExtensionType(".apk", "application/vnd.android.package-archive")

	cfg := config.Load()

	database.InitDB(cfg.DatabaseURL)

	videoRepo := database.NewVideoRepository(database.DB)
	addonMgr := addon.NewManager(database.DB, cfg.AllowLocalAddons)
	tmdbService := service.NewTMDBService()
	extractorService := service.NewVideoExtractor()
	imageCacheDir := filepath.Join(filepath.Dir(cfg.DatabaseURL), "image-cache")
	imageService := service.NewImageServiceWithDir(imageCacheDir)
	actorService := scraper.NewActorScraper()

	handler := api.NewHandler(videoRepo, nil, tmdbService, extractorService, imageService, actorService, cfg.JWTSecret)
	handler.AddonManager = addonMgr
	handler.PublicURL = cfg.PublicURL

	r := chi.NewRouter()

	r.Use(middleware.Logger)
	r.Use(middleware.Recoverer)
	r.Use(middleware.RequestID)
	r.Use(middleware.Compress(5,
		"application/json",
		"text/html",
		"text/css",
		"application/javascript",
		"text/javascript",
		"image/svg+xml",
		"application/vnd.apple.mpegurl",
		"text/vtt",
		"application/manifest+json",
	))
	r.Use(api.OGCrawlerMiddleware(handler))
	r.Use(cors.Handler(cors.Options{
		AllowedOrigins:   cfg.AllowedOrigins,
		AllowedMethods:   []string{"GET", "POST", "PUT", "DELETE", "OPTIONS"},
		AllowedHeaders:   []string{"Accept", "Authorization", "Content-Type", "X-CSRF-Token", "X-Request-ID"},
		ExposedHeaders:   []string{"Link", "X-Request-ID"},
		AllowCredentials: true,
		MaxAge:           300,
	}))

	r.Route("/api", func(r chi.Router) {
		r.Get("/health", func(w http.ResponseWriter, r *http.Request) {
			_, _ = w.Write([]byte(`{"status":"healthy", "version":"v3.7"}`))
		})

		api.RegisterRoutes(r, handler)
	})

	workDir, _ := os.Getwd()
	frontendDir := filepath.Join(workDir, "dist")

	if _, err := os.Stat(frontendDir); os.IsNotExist(err) {
		frontendDir = filepath.Join(workDir, "..", "frontend-react", "dist")
	}

	if _, err := os.Stat(frontendDir); os.IsNotExist(err) {
		log.Println("Frontend build not found at", frontendDir)
	} else {
		log.Println("Serving frontend from", frontendDir)
		FileServer(r, "/", http.Dir(frontendDir))
	}

	srv := &http.Server{
		Addr:    ":" + cfg.Port,
		Handler: r,
		// Scraper calls can legitimately take up to 30s (provider client
		// timeouts) before a handler writes its response; a 15s write
		// timeout killed those connections mid-flight and nginx surfaced
		// them as random 502s. Long-lived video streams also need room.
		ReadTimeout:  30 * time.Second,
		WriteTimeout: 120 * time.Second,
		IdleTimeout:  60 * time.Second,
	}

	go func() {
		log.Printf("Server starting on port %s", cfg.Port)
		if err := srv.ListenAndServe(); err != nil && err != http.ErrServerClosed {
			log.Fatalf("Server error: %v", err)
		}
	}()

	quit := make(chan os.Signal, 1)
	signal.Notify(quit, syscall.SIGINT, syscall.SIGTERM)
	<-quit

	log.Println("Shutting down server...")

	ctx, cancel := context.WithTimeout(context.Background(), 30*time.Second)
	defer cancel()

	if err := srv.Shutdown(ctx); err != nil {
		log.Fatalf("Server forced to shutdown: %v", err)
	}

	log.Println("Server exited")
}

func FileServer(r chi.Router, path string, root http.FileSystem) {
	if path != "/" && path[len(path)-1] != '/' {
		r.Get(path, http.RedirectHandler(path+"/", 301).ServeHTTP)
		path += "/"
	}
	path += "*"

	r.Get(path, func(w http.ResponseWriter, r *http.Request) {
		rctx := chi.RouteContext(r.Context())
		pathPrefix := strings.TrimSuffix(rctx.RoutePattern(), "/*")
		reqPath := strings.TrimPrefix(r.URL.Path, pathPrefix)
		if reqPath == "" {
			reqPath = "/"
		}

		// Check if file exists in the static directory
		f, err := root.Open(reqPath)
		if err == nil {
			f.Close()
		} else {
			// If not found, serve index.html directly for SPA routing.
			// We must NOT rewrite the URL to "/index.html" and hand it to
			// http.FileServer: Go's FileServer redirects any URL ending in
			// "index.html" to "./", which turns SPA fallbacks into redirect
			// loops (e.g. /watch/ -> ./ -> /watch/).
			indexFile, err := root.Open("/index.html")
			if err != nil {
				http.NotFound(w, r)
				return
			}
			defer indexFile.Close()

			info, err := indexFile.Stat()
			if err != nil {
				http.NotFound(w, r)
				return
			}

			w.Header().Set("Content-Type", "text/html; charset=utf-8")
			w.Header().Set("Cache-Control", "no-cache")
			http.ServeContent(w, r, "index.html", info.ModTime(), indexFile)
			return
		}

		switch {
		case strings.HasPrefix(reqPath, "/assets/"):
			w.Header().Set("Cache-Control", "public, max-age=31536000, immutable")
		case reqPath == "/" || reqPath == "/index.html" || reqPath == "/sw.js" || reqPath == "/manifest.webmanifest":
			w.Header().Set("Cache-Control", "no-cache")
		default:
			w.Header().Set("Cache-Control", "public, max-age=86400")
		}

		fs := http.StripPrefix(pathPrefix, http.FileServer(root))
		fs.ServeHTTP(w, r)
	})
}
