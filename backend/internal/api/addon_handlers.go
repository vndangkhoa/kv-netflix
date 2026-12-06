package api

import (
	"encoding/json"
	"net/http"
	"strconv"

	"streamflow-backend/internal/models"

	"github.com/go-chi/chi/v5"
)

func (h *Handler) ListAddons(w http.ResponseWriter, r *http.Request) {
	if h.AddonManager == nil {
		w.Header().Set("Content-Type", "application/json")
		_ = json.NewEncoder(w).Encode(map[string]any{"addons": []models.ScraperAddon{}})
		return
	}
	addons, err := h.AddonManager.List()
	if err != nil {
		http.Error(w, err.Error(), http.StatusInternalServerError)
		return
	}
	w.Header().Set("Content-Type", "application/json")
	_ = json.NewEncoder(w).Encode(map[string]any{"addons": addons})
}

func (h *Handler) AddAddon(w http.ResponseWriter, r *http.Request) {
	if h.AddonManager == nil {
		http.Error(w, "addon manager not initialized", http.StatusServiceUnavailable)
		return
	}
	var req struct {
		URL string `json:"url"`
	}
	if err := json.NewDecoder(r.Body).Decode(&req); err != nil {
		http.Error(w, "invalid json", http.StatusBadRequest)
		return
	}
	rec, err := h.AddonManager.AddOrUpdate(req.URL)
	if err != nil {
		http.Error(w, err.Error(), http.StatusBadRequest)
		return
	}
	h.InvalidateCaches()
	w.Header().Set("Content-Type", "application/json")
	w.WriteHeader(http.StatusCreated)
	_ = json.NewEncoder(w).Encode(rec)
}

func (h *Handler) ToggleAddon(w http.ResponseWriter, r *http.Request) {
	if h.AddonManager == nil {
		http.Error(w, "addon manager not initialized", http.StatusServiceUnavailable)
		return
	}
	id, err := strconv.ParseUint(chi.URLParam(r, "id"), 10, 64)
	if err != nil {
		http.Error(w, "invalid addon id", http.StatusBadRequest)
		return
	}
	var req struct {
		Enabled bool `json:"enabled"`
	}
	if err := json.NewDecoder(r.Body).Decode(&req); err != nil {
		http.Error(w, "invalid json", http.StatusBadRequest)
		return
	}
	rec, err := h.AddonManager.SetEnabled(uint(id), req.Enabled)
	if err != nil {
		http.Error(w, err.Error(), http.StatusNotFound)
		return
	}
	h.InvalidateCaches()
	w.Header().Set("Content-Type", "application/json")
	_ = json.NewEncoder(w).Encode(rec)
}

func (h *Handler) RefreshAddon(w http.ResponseWriter, r *http.Request) {
	if h.AddonManager == nil {
		http.Error(w, "addon manager not initialized", http.StatusServiceUnavailable)
		return
	}
	id, err := strconv.ParseUint(chi.URLParam(r, "id"), 10, 64)
	if err != nil {
		http.Error(w, "invalid addon id", http.StatusBadRequest)
		return
	}
	rec, err := h.AddonManager.Refresh(uint(id))
	if err != nil {
		http.Error(w, err.Error(), http.StatusBadGateway)
		return
	}
	h.InvalidateCaches()
	w.Header().Set("Content-Type", "application/json")
	_ = json.NewEncoder(w).Encode(rec)
}

func (h *Handler) RemoveAddon(w http.ResponseWriter, r *http.Request) {
	if h.AddonManager == nil {
		http.Error(w, "addon manager not initialized", http.StatusServiceUnavailable)
		return
	}
	id, err := strconv.ParseUint(chi.URLParam(r, "id"), 10, 64)
	if err != nil {
		http.Error(w, "invalid addon id", http.StatusBadRequest)
		return
	}
	if err := h.AddonManager.Remove(uint(id)); err != nil {
		http.Error(w, err.Error(), http.StatusNotFound)
		return
	}
	h.InvalidateCaches()
	w.Header().Set("Content-Type", "application/json")
	_ = json.NewEncoder(w).Encode(map[string]any{"deleted": id})
}
