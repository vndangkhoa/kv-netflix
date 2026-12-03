package scraper

import (
	"fmt"
	"strings"

	"streamflow-backend/internal/models"
)

// ActorScraper is a neutral actor directory stub with zero hardcoded third-party streaming domains.
type ActorScraper struct{}

func NewActorScraper() *ActorScraper {
	return &ActorScraper{}
}

func (s *ActorScraper) GetActors(page, limit int, region, query string) ([]models.Actor, int, error) {
	return []models.Actor{}, 0, nil
}

func (s *ActorScraper) GetActorDetail(rawSlug string) (*models.ActorDetail, error) {
	slug := strings.Trim(strings.TrimSpace(rawSlug), "/")
	if slug == "" {
		return nil, fmt.Errorf("actor slug required")
	}
	return nil, fmt.Errorf("actor directory not configured for %q", slug)
}
