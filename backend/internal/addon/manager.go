package addon

import (
	"crypto/tls"
	"fmt"
	"net/http"
	"sync"
	"time"

	"streamflow-backend/internal/models"
	"streamflow-backend/internal/scraper"

	"gorm.io/gorm"
)

// Manager persists and coordinates enabled external scraper addons.
type Manager struct {
	db         *gorm.DB
	allowLocal bool
	client     *http.Client
	mu         sync.RWMutex
	providers  []*Provider
}

func NewManager(db *gorm.DB, allowLocal bool) *Manager {
	tr := &http.Transport{
		TLSClientConfig:     &tls.Config{InsecureSkipVerify: true},
		MaxIdleConns:        100,
		MaxIdleConnsPerHost: 20,
		IdleConnTimeout:     60 * time.Second,
	}
	m := &Manager{
		db:         db,
		allowLocal: allowLocal,
		client: &http.Client{
			Transport: tr,
			Timeout:   25 * time.Second,
		},
	}
	m.Reload()
	return m
}

func (m *Manager) Reload() {
	if m.db == nil {
		return
	}
	var rows []models.ScraperAddon
	if err := m.db.Where("enabled = ?", true).Order("id ASC").Find(&rows).Error; err != nil {
		return
	}
	next := make([]*Provider, 0, len(rows))
	for _, row := range rows {
		next = append(next, NewProvider(row.URL, row.Name, m.client))
	}
	m.mu.Lock()
	m.providers = next
	m.mu.Unlock()
}

func (m *Manager) ActiveProviders() []scraper.MovieProvider {
	m.mu.RLock()
	defer m.mu.RUnlock()

	out := make([]scraper.MovieProvider, len(m.providers))
	for i, p := range m.providers {
		out[i] = p
	}
	return out
}

func (m *Manager) List() ([]models.ScraperAddon, error) {
	var rows []models.ScraperAddon
	if err := m.db.Order("id ASC").Find(&rows).Error; err != nil {
		return nil, err
	}
	return rows, nil
}

func (m *Manager) AddOrUpdate(rawURL string) (*models.ScraperAddon, error) {
	normURL, err := NormalizeAddonURL(rawURL, m.allowLocal)
	if err != nil {
		return nil, err
	}

	probe := NewProvider(normURL, "", m.client)
	manifest, err := probe.FetchManifest()
	if err != nil {
		return nil, fmt.Errorf("failed to reach addon %s/manifest.json: %w", normURL, err)
	}

	name := manifest.Name
	if name == "" {
		name = normURL
	}

	var existing models.ScraperAddon
	tx := m.db.Where("url = ?", normURL).First(&existing)
	if tx.Error == nil {
		existing.Name = name
		existing.Description = manifest.Description
		existing.Version = manifest.Version
		existing.SourceCount = manifest.SourceCount
		existing.Enabled = true
		if err := m.db.Save(&existing).Error; err != nil {
			return nil, err
		}
		m.Reload()
		return &existing, nil
	}

	rec := models.ScraperAddon{
		Name:        name,
		URL:         normURL,
		Description: manifest.Description,
		Version:     manifest.Version,
		SourceCount: manifest.SourceCount,
		Enabled:     true,
	}
	if err := m.db.Create(&rec).Error; err != nil {
		return nil, err
	}
	m.Reload()
	return &rec, nil
}

func (m *Manager) SetEnabled(id uint, enabled bool) (*models.ScraperAddon, error) {
	var rec models.ScraperAddon
	if err := m.db.First(&rec, id).Error; err != nil {
		return nil, err
	}
	rec.Enabled = enabled
	if err := m.db.Save(&rec).Error; err != nil {
		return nil, err
	}
	m.Reload()
	return &rec, nil
}

func (m *Manager) Refresh(id uint) (*models.ScraperAddon, error) {
	var rec models.ScraperAddon
	if err := m.db.First(&rec, id).Error; err != nil {
		return nil, err
	}
	probe := NewProvider(rec.URL, rec.Name, m.client)
	manifest, err := probe.FetchManifest()
	if err != nil {
		return nil, fmt.Errorf("failed to refresh manifest: %w", err)
	}
	if manifest.Name != "" {
		rec.Name = manifest.Name
	}
	rec.Description = manifest.Description
	rec.Version = manifest.Version
	rec.SourceCount = manifest.SourceCount
	if err := m.db.Save(&rec).Error; err != nil {
		return nil, err
	}
	m.Reload()
	return &rec, nil
}

func (m *Manager) Remove(id uint) error {
	res := m.db.Delete(&models.ScraperAddon{}, id)
	if res.Error != nil {
		return res.Error
	}
	if res.RowsAffected == 0 {
		return fmt.Errorf("addon %d not found", id)
	}
	m.Reload()
	return nil
}
