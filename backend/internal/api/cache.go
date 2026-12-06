package api

import (
	"sync"
	"time"
)

type cacheEntry[T any] struct {
	value     T
	fetchedAt time.Time
}

type inflightCall[T any] struct {
	done chan struct{}
	val  T
	err  error
}

// swrCache is a thread-safe stale-while-revalidate in-memory cache with
// singleflight request coalescing and bounded capacity.
type swrCache[T any] struct {
	mu         sync.RWMutex
	maxEntries int
	freshTTL   time.Duration
	staleTTL   time.Duration
	entries    map[string]cacheEntry[T]
	inflight   map[string]*inflightCall[T]
	version    uint64
}

func newSWRCache[T any](maxEntries int, freshTTL, staleTTL time.Duration) *swrCache[T] {
	if maxEntries < 1 {
		maxEntries = 64
	}
	if staleTTL < freshTTL {
		staleTTL = freshTTL
	}
	return &swrCache[T]{
		maxEntries: maxEntries,
		freshTTL:   freshTTL,
		staleTTL:   staleTTL,
		entries:    make(map[string]cacheEntry[T], maxEntries),
		inflight:   make(map[string]*inflightCall[T]),
	}
}

// Peek returns a cached entry if it is within freshTTL.
func (c *swrCache[T]) Peek(key string) (T, bool) {
	var zero T
	if c == nil || key == "" {
		return zero, false
	}
	now := time.Now()
	c.mu.RLock()
	entry, ok := c.entries[key]
	c.mu.RUnlock()
	if !ok || now.Sub(entry.fetchedAt) >= c.freshTTL {
		return zero, false
	}
	return entry.value, true
}

// Set stores a value directly in the cache, evicting the oldest entry when full.
func (c *swrCache[T]) Set(key string, val T) {
	if c == nil || key == "" {
		return
	}
	c.mu.Lock()
	c.setLocked(key, val, time.Now(), c.version)
	c.mu.Unlock()
}

func (c *swrCache[T]) setLocked(key string, val T, now time.Time, startVersion uint64) {
	if startVersion != c.version {
		return
	}
	if _, exists := c.entries[key]; !exists && len(c.entries) >= c.maxEntries {
		var oldestKey string
		var oldestTime time.Time
		first := true
		for k, e := range c.entries {
			if first || e.fetchedAt.Before(oldestTime) {
				oldestKey = k
				oldestTime = e.fetchedAt
				first = false
			}
		}
		if !first {
			delete(c.entries, oldestKey)
		}
	}
	c.entries[key] = cacheEntry[T]{
		value:     val,
		fetchedAt: now,
	}
}

// Clear removes all cached entries and invalidates any in-flight populates.
func (c *swrCache[T]) Clear() {
	if c == nil {
		return
	}
	c.mu.Lock()
	c.version++
	c.entries = make(map[string]cacheEntry[T], c.maxEntries)
	c.mu.Unlock()
}

// GetOrFetch returns a fresh cached value immediately, serves a stale entry
// while refreshing asynchronously in the background, or coalesces concurrent
// misses into a single upstream fetch.
func (c *swrCache[T]) GetOrFetch(key string, fetch func() (T, error)) (T, error) {
	if c == nil {
		return fetch()
	}

	now := time.Now()
	c.mu.RLock()
	entry, ok := c.entries[key]
	age := now.Sub(entry.fetchedAt)
	c.mu.RUnlock()

	if ok && age < c.freshTTL {
		return entry.value, nil
	}

	if ok && age < c.staleTTL {
		c.triggerRefresh(key, fetch)
		return entry.value, nil
	}

	return c.doSingleflight(key, fetch)
}

func (c *swrCache[T]) triggerRefresh(key string, fetch func() (T, error)) {
	c.mu.Lock()
	if _, active := c.inflight[key]; active {
		c.mu.Unlock()
		return
	}
	call := &inflightCall[T]{done: make(chan struct{})}
	c.inflight[key] = call
	startVersion := c.version
	c.mu.Unlock()

	go func() {
		defer close(call.done)
		val, err := fetch()
		c.mu.Lock()
		if err == nil {
			c.setLocked(key, val, time.Now(), startVersion)
		}
		delete(c.inflight, key)
		c.mu.Unlock()
	}()
}

func (c *swrCache[T]) doSingleflight(key string, fetch func() (T, error)) (T, error) {
	c.mu.Lock()
	if existing, active := c.inflight[key]; active {
		c.mu.Unlock()
		<-existing.done
		return existing.val, existing.err
	}
	call := &inflightCall[T]{done: make(chan struct{})}
	c.inflight[key] = call
	startVersion := c.version
	c.mu.Unlock()

	val, err := fetch()

	c.mu.Lock()
	call.val = val
	call.err = err
	if err == nil {
		c.setLocked(key, val, time.Now(), startVersion)
	}
	delete(c.inflight, key)
	c.mu.Unlock()

	close(call.done)
	return val, err
}
