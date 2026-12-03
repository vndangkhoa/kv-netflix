package addon

import (
	"crypto/tls"
	"encoding/json"
	"fmt"
	"io"
	"net/http"
	"net/url"
	"strings"
	"time"

	"streamflow-backend/internal/models"
)

const maxAddonBodyBytes = 10 << 20

// MultiDetailProvider allows a single external scraper addon (which may aggregate multiple
// upstream sources) to return multiple RophimMovie records for a slug so the client
// deduplicates and merges all servers uniformly.
type MultiDetailProvider interface {
	GetMovieDetails(slug string) ([]models.RophimMovie, error)
}

type Provider struct {
	BaseURL string
	Name    string
	client  *http.Client
}

func NewProvider(baseURL, name string, client *http.Client) *Provider {
	if client == nil {
		client = &http.Client{
			Transport: &http.Transport{
				TLSClientConfig: &tls.Config{InsecureSkipVerify: true},
				MaxIdleConns:    50,
				IdleConnTimeout: 60 * time.Second,
			},
			Timeout: 25 * time.Second,
		}
	}
	return &Provider{
		BaseURL: strings.TrimRight(baseURL, "/"),
		Name:    name,
		client:  client,
	}
}

func (p *Provider) FetchManifest() (*AddonManifest, error) {
	var m AddonManifest
	if err := p.getJSON(p.BaseURL+"/manifest.json", &m); err != nil {
		return nil, err
	}
	return &m, nil
}

func (p *Provider) GetMoviesByCategory(category string, page int) ([]models.RophimMovie, error) {
	if page < 1 {
		page = 1
	}
	u := fmt.Sprintf("%s/api/catalog?category=%s&page=%d", p.BaseURL, url.QueryEscape(category), page)
	var movies []models.RophimMovie
	if err := p.getJSON(u, &movies); err != nil {
		return nil, err
	}
	return movies, nil
}

func (p *Provider) GetMoviesByCountry(country string, page int) ([]models.RophimMovie, error) {
	if page < 1 {
		page = 1
	}
	u := fmt.Sprintf("%s/api/country?country=%s&page=%d", p.BaseURL, url.QueryEscape(country), page)
	var movies []models.RophimMovie
	if err := p.getJSON(u, &movies); err != nil {
		return nil, err
	}
	return movies, nil
}

func (p *Provider) Search(query string, page int) ([]models.RophimMovie, error) {
	if page < 1 {
		page = 1
	}
	u := fmt.Sprintf("%s/api/search?q=%s&page=%d", p.BaseURL, url.QueryEscape(query), page)
	var movies []models.RophimMovie
	if err := p.getJSON(u, &movies); err != nil {
		return nil, err
	}
	return movies, nil
}

func (p *Provider) GetMovieDetails(slug string) ([]models.RophimMovie, error) {
	if strings.TrimSpace(slug) == "" {
		return nil, fmt.Errorf("slug required")
	}
	u := fmt.Sprintf("%s/api/movie/%s?all=1", p.BaseURL, url.PathEscape(slug))
	body, err := p.getBytes(u)
	if err != nil {
		return nil, err
	}
	trimmed := strings.TrimSpace(string(body))
	if strings.HasPrefix(trimmed, "[") {
		var list []models.RophimMovie
		if err := json.Unmarshal(body, &list); err != nil {
			return nil, err
		}
		return list, nil
	}
	var single models.RophimMovie
	if err := json.Unmarshal(body, &single); err != nil {
		return nil, err
	}
	return []models.RophimMovie{single}, nil
}

func (p *Provider) GetMovieDetail(slug string) (*models.RophimMovie, error) {
	details, err := p.GetMovieDetails(slug)
	if err != nil {
		return nil, err
	}
	if len(details) == 0 {
		return nil, fmt.Errorf("movie not found")
	}
	m := details[0]
	return &m, nil
}

func (p *Provider) GetGenres() ([]models.Category, error) {
	var cats []models.Category
	if err := p.getJSON(p.BaseURL+"/api/genres", &cats); err != nil {
		return nil, err
	}
	return cats, nil
}

func (p *Provider) GetCountries() ([]models.Category, error) {
	var cats []models.Category
	if err := p.getJSON(p.BaseURL+"/api/countries", &cats); err != nil {
		return nil, err
	}
	return cats, nil
}

func (p *Provider) getBytes(targetURL string) ([]byte, error) {
	req, err := http.NewRequest(http.MethodGet, targetURL, nil)
	if err != nil {
		return nil, err
	}
	req.Header.Set("Accept", "application/json")
	resp, err := p.client.Do(req)
	if err != nil {
		return nil, err
	}
	defer resp.Body.Close()

	if resp.StatusCode < 200 || resp.StatusCode >= 300 {
		return nil, fmt.Errorf("addon returned status %d", resp.StatusCode)
	}
	return io.ReadAll(io.LimitReader(resp.Body, maxAddonBodyBytes))
}

func (p *Provider) getJSON(targetURL string, dst any) error {
	body, err := p.getBytes(targetURL)
	if err != nil {
		return err
	}
	return json.Unmarshal(body, dst)
}
