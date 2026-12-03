package api

import (
	"testing"

	"streamflow-backend/internal/models"
)

func TestMergeMovies_DeduplicatesByTMDBAndPreservesRemakesByYear(t *testing.T) {
	h := &Handler{}
	listA := []models.RophimMovie{
		{
			ID:        "a-1",
			Title:     "Big Buck Bunny",
			Slug:      "big-buck-bunny",
			Thumbnail: "https://cdn.example.org/bbb.jpg",
			Year:      2008,
			TMDBID:    "10378",
			Episodes: []models.Episode{
				{Number: 1, Title: "Full", URL: "https://cdn-a.example.org/bbb.m3u8", ServerName: "Mirror A - HLS"},
			},
		},
		{
			ID:        "a-2",
			Title:     "Dune",
			Slug:      "dune-1984",
			Thumbnail: "https://cdn.example.org/dune1984.jpg",
			Year:      1984,
		},
	}
	listB := []models.RophimMovie{
		{
			ID:            "b-9",
			Title:         "Big Buck Bunny (Vietsub)",
			OriginalTitle: "Big Buck Bunny",
			Slug:          "big-buck-bunny-cc",
			Year:          2008,
			TMDBID:        "10378",
			Episodes: []models.Episode{
				{Number: 1, Title: "Full HD", URL: "https://cdn-b.example.org/bbb.m3u8", ServerName: "Mirror B - HLS"},
			},
		},
		{
			ID:        "b-10",
			Title:     "Dune",
			Slug:      "dune-2021",
			Thumbnail: "https://cdn.example.org/dune2021.jpg",
			Year:      2021,
		},
	}

	merged := h.mergeMovies([][]models.RophimMovie{listA, listB}, 2)
	if len(merged) != 3 {
		t.Fatalf("expected 3 unique movies (BBB merged + Dune 1984 + Dune 2021), got %d", len(merged))
	}
	if len(merged[0].Episodes) != 2 {
		t.Fatalf("expected 2 merged episode servers for Big Buck Bunny, got %d", len(merged[0].Episodes))
	}
}
