import type { Movie, MovieDetail, Episode } from '../types';

const CATALOG_FRESH_MS = 3 * 60 * 1000;
const CATALOG_STALE_MS = 15 * 60 * 1000;
const DETAIL_FRESH_MS = 10 * 60 * 1000;
const DETAIL_STALE_MS = 30 * 60 * 1000;
const PROBE_TTL_MS = 2 * 60 * 1000;
const MAX_CATALOG_ENTRIES = 80;
const MAX_DETAIL_ENTRIES = 160;
const MAX_PREVIEW_ENTRIES = 160;
const MAX_PROBE_ENTRIES = 80;
const MAX_IMAGE_PREFETCH = 200;
const MAX_CONCURRENT_PREFETCH = 4;

interface TimestampedEntry<T> {
    data: T;
    ts: number;
}

export interface CachedStreamProbe {
    server: string;
    proxyUrl: string;
    formatId: 'hls' | 'mp4';
    checkedAt: number;
}

const isTestEnv = (): boolean => {
    try {
        return typeof import.meta !== 'undefined' && import.meta.env?.MODE === 'test';
    } catch {
        return false;
    }
};

const catalogMem = new Map<string, TimestampedEntry<Movie[]>>();
const catalogInflight = new Map<string, Promise<Movie[]>>();

const detailMem = new Map<string, TimestampedEntry<MovieDetail>>();
const detailInflight = new Map<string, Promise<MovieDetail>>();

const previewMem = new Map<string, Movie>();

const streamProbeMem = new Map<string, CachedStreamProbe>();
const streamProbeInflight = new Map<string, Promise<CachedStreamProbe | null>>();

const prefetchedRoutes = new Set<string>();
const prefetchedImages = new Set<string>();

let activePrefetchCount = 0;
const prefetchQueue: Array<() => void> = [];

function runWithPrefetchLimit<T>(fn: () => Promise<T>): Promise<T> {
    return new Promise<T>((resolve, reject) => {
        const execute = () => {
            activePrefetchCount++;
            fn()
                .then(resolve, reject)
                .finally(() => {
                    activePrefetchCount = Math.max(0, activePrefetchCount - 1);
                    const next = prefetchQueue.shift();
                    if (next) next();
                });
        };
        if (activePrefetchCount < MAX_CONCURRENT_PREFETCH) {
            execute();
        } else {
            prefetchQueue.push(execute);
        }
    });
}

function setBoundedMap<K, V>(map: Map<K, V>, key: K, value: V, maxSize: number): void {
    if (map.has(key)) {
        map.delete(key);
    } else if (map.size >= maxSize) {
        const oldestKey = map.keys().next().value;
        if (oldestKey !== undefined) {
            map.delete(oldestKey);
        }
    }
    map.set(key, value);
}

function readSession<T>(storageKey: string, maxAgeMs: number): TimestampedEntry<T> | null {
    if (isTestEnv() || typeof window === 'undefined') return null;
    try {
        const raw = window.sessionStorage?.getItem(storageKey);
        if (!raw) return null;
        const parsed = JSON.parse(raw) as TimestampedEntry<T>;
        if (!parsed || typeof parsed.ts !== 'number') return null;
        if (Date.now() - parsed.ts >= maxAgeMs) {
            window.sessionStorage.removeItem(storageKey);
            return null;
        }
        return parsed;
    } catch {
        return null;
    }
}

function writeSession<T>(storageKey: string, entry: TimestampedEntry<T>): void {
    if (isTestEnv() || typeof window === 'undefined') return;
    try {
        window.sessionStorage?.setItem(storageKey, JSON.stringify(entry));
    } catch {
        // Ignore quota exceeded / private browsing errors
    }
}

export function cleanMediaUrl(url?: string): string {
    if (!url) return '';
    let clean = url.trim();
    if (!clean) return '';
    if (clean.includes('{') && clean.includes('}')) {
        try {
            const start = clean.indexOf('{');
            const end = clean.lastIndexOf('}');
            const parsed = JSON.parse(clean.substring(start, end + 1));
            const path = parsed.original || parsed.poster || parsed.resize || '';
            if (path) clean = String(path);
        } catch {
            // Ignore malformed JSON thumbnails
        }
    }
    if (clean.startsWith('/api/')) return clean;
    if (clean.startsWith('//')) return `https:${clean}`;
    if (!clean.startsWith('http://') && !clean.startsWith('https://')) {
        return `https://${clean}`;
    }
    return clean;
}

export function getProxiedImageUrl(url?: string, width = 360): string {
    const raw = cleanMediaUrl(url);
    if (!raw) return '';
    if (raw.startsWith('/api/images/proxy')) return raw;
    return `/api/images/proxy?url=${encodeURIComponent(raw)}&width=${width}`;
}

export const isEmbedStreamUrl = (rawUrl: string): boolean => {
    const lower = rawUrl.trim().toLowerCase();
    if (!lower) return false;
    return lower.includes('embed.php') || lower.includes('/embed/') || lower.includes('/player/');
};

export const isDirectHlsStreamUrl = (rawUrl: string): boolean => {
    const lower = rawUrl.trim().toLowerCase();
    if (!lower || isEmbedStreamUrl(lower)) return false;
    try {
        const u = new URL(lower);
        return u.pathname.endsWith('.m3u8') || lower.includes('.m3u8') || lower.includes('index.m3u8');
    } catch {
        return lower.includes('.m3u8') || lower.includes('index.m3u8');
    }
};

export const isDirectVideoFileUrl = (rawUrl: string): boolean => {
    const lower = rawUrl.trim().toLowerCase();
    if (!lower || isEmbedStreamUrl(lower)) return false;
    try {
        const u = new URL(lower);
        if (/\.(mp4|webm|mkv)$/i.test(u.pathname)) return true;
    } catch {
        // fallback regex below
    }
    return /\.(mp4|webm|mkv)(\?|$)/i.test(lower);
};

// ---------------------------------------------------------------------------
// Catalog SWR Cache
// ---------------------------------------------------------------------------

export function getCachedCatalog(endpoint: string): Movie[] | null {
    const mem = catalogMem.get(endpoint);
    if (mem && Date.now() - mem.ts < CATALOG_STALE_MS) {
        return mem.data;
    }
    const stored = readSession<Movie[]>(`kv_cat_v1:${endpoint}`, CATALOG_STALE_MS);
    if (stored && Array.isArray(stored.data)) {
        setBoundedMap(catalogMem, endpoint, stored, MAX_CATALOG_ENTRIES);
        return stored.data;
    }
    return null;
}

export function fetchCatalog(
    endpoint: string,
    options?: { force?: boolean; onRevalidate?: (fresh: Movie[]) => void }
): Promise<Movie[]> {
    const now = Date.now();
    const mem = catalogMem.get(endpoint) || readSession<Movie[]>(`kv_cat_v1:${endpoint}`, CATALOG_STALE_MS);
    if (mem && !catalogMem.has(endpoint)) {
        setBoundedMap(catalogMem, endpoint, mem, MAX_CATALOG_ENTRIES);
    }

    if (!options?.force && mem) {
        const age = now - mem.ts;
        if (age < CATALOG_FRESH_MS) {
            return Promise.resolve(mem.data);
        }
        if (age < CATALOG_STALE_MS) {
            if (!catalogInflight.has(endpoint)) {
                void refreshCatalog(endpoint).then((fresh) => {
                    if (fresh.length > 0) options?.onRevalidate?.(fresh);
                }).catch(() => {});
            }
            return Promise.resolve(mem.data);
        }
    }

    return refreshCatalog(endpoint);
}

function refreshCatalog(endpoint: string): Promise<Movie[]> {
    const existing = catalogInflight.get(endpoint);
    if (existing) return existing;

    const promise = (async () => {
        try {
            const res = await fetch(endpoint);
            if (!res.ok) throw new Error(`HTTP ${res.status}`);
            const data = (await res.json()) as Movie[];
            const list = Array.isArray(data) ? data : [];
            if (list.length > 0) {
                const entry: TimestampedEntry<Movie[]> = { data: list, ts: Date.now() };
                setBoundedMap(catalogMem, endpoint, entry, MAX_CATALOG_ENTRIES);
                writeSession(`kv_cat_v1:${endpoint}`, entry);
            }
            return list;
        } finally {
            catalogInflight.delete(endpoint);
        }
    })();

    catalogInflight.set(endpoint, promise);
    return promise;
}

// ---------------------------------------------------------------------------
// Movie Preview & Detail SWR Cache
// ---------------------------------------------------------------------------

export function seedMoviePreview(movie: Movie | null | undefined): void {
    if (!movie?.slug) return;
    setBoundedMap(previewMem, movie.slug, movie, MAX_PREVIEW_ENTRIES);
}

export function getMoviePreview(slug: string): Movie | null {
    if (!slug) return null;
    return previewMem.get(slug) || null;
}

export function getCachedMovieDetail(slug: string): MovieDetail | null {
    if (!slug) return null;
    const mem = detailMem.get(slug);
    if (mem && Date.now() - mem.ts < DETAIL_STALE_MS) {
        return mem.data;
    }
    const stored = readSession<MovieDetail>(`kv_det_v1:${slug}`, DETAIL_STALE_MS);
    if (stored?.data) {
        setBoundedMap(detailMem, slug, stored, MAX_DETAIL_ENTRIES);
        return stored.data;
    }
    return null;
}

export function fetchMovieDetail(
    slug: string,
    options?: { force?: boolean; onRevalidate?: (fresh: MovieDetail) => void }
): Promise<MovieDetail> {
    const now = Date.now();
    const mem = detailMem.get(slug) || readSession<MovieDetail>(`kv_det_v1:${slug}`, DETAIL_STALE_MS);
    if (mem && !detailMem.has(slug)) {
        setBoundedMap(detailMem, slug, mem, MAX_DETAIL_ENTRIES);
    }

    if (!options?.force && mem) {
        const age = now - mem.ts;
        if (age < DETAIL_FRESH_MS) {
            return Promise.resolve(mem.data);
        }
        if (age < DETAIL_STALE_MS) {
            if (!detailInflight.has(slug)) {
                void refreshMovieDetail(slug).then((fresh) => {
                    options?.onRevalidate?.(fresh);
                }).catch(() => {});
            }
            return Promise.resolve(mem.data);
        }
    }

    return refreshMovieDetail(slug);
}

function refreshMovieDetail(slug: string): Promise<MovieDetail> {
    const existing = detailInflight.get(slug);
    if (existing) return existing;

    const promise = (async () => {
        try {
            const res = await fetch(`/api/videos/${slug}`);
            if (!res.ok) throw new Error('Failed to fetch details');
            const data = (await res.json()) as MovieDetail;
            if (data && data.slug) {
                const entry: TimestampedEntry<MovieDetail> = { data, ts: Date.now() };
                setBoundedMap(detailMem, slug, entry, MAX_DETAIL_ENTRIES);
                writeSession(`kv_det_v1:${slug}`, entry);
            }
            return data;
        } finally {
            detailInflight.delete(slug);
        }
    })();

    detailInflight.set(slug, promise);
    return promise;
}

// ---------------------------------------------------------------------------
// Stream Probe Cache & Direct Candidate Pre-Probing
// ---------------------------------------------------------------------------

function makeProbeKey(slug: string, episode: number, server?: string): string {
    return `${slug}|${episode}|${server || '*'}`;
}

export function getCachedStreamProbe(slug: string, episode: number, server?: string): CachedStreamProbe | null {
    const now = Date.now();
    if (server) {
        const exact = streamProbeMem.get(makeProbeKey(slug, episode, server));
        if (exact && now - exact.checkedAt < PROBE_TTL_MS) return exact;
        const anyEntry = streamProbeMem.get(makeProbeKey(slug, episode));
        if (anyEntry && anyEntry.server === server && now - anyEntry.checkedAt < PROBE_TTL_MS) return anyEntry;
        return null;
    }
    const best = streamProbeMem.get(makeProbeKey(slug, episode));
    if (best && now - best.checkedAt < PROBE_TTL_MS) return best;
    return null;
}

export function setCachedStreamProbe(slug: string, episode: number, probe: CachedStreamProbe): void {
    if (!slug) return;
    setBoundedMap(streamProbeMem, makeProbeKey(slug, episode, probe.server), probe, MAX_PROBE_ENTRIES);
    setBoundedMap(streamProbeMem, makeProbeKey(slug, episode), probe, MAX_PROBE_ENTRIES);
}

export async function probeDirectStreamCandidate(
    serverName: string,
    directUrl: string,
    parentSignal?: AbortSignal,
    timeoutMs = 4500
): Promise<{ server: string; proxyUrl: string; formatId: 'hls' | 'mp4'; latency: number } | null> {
    const isHls = isDirectHlsStreamUrl(directUrl);
    const isVideo = isDirectVideoFileUrl(directUrl);
    if (!isHls && !isVideo) return null;

    const proxyUrl = `/api/stream?url=${encodeURIComponent(directUrl)}`;
    const ctrl = new AbortController();
    const onParent = () => ctrl.abort();
    parentSignal?.addEventListener('abort', onParent);
    const timer = setTimeout(() => ctrl.abort(), timeoutMs);
    const start = typeof performance !== 'undefined' ? performance.now() : Date.now();

    try {
        if (isHls) {
            // Omit Range on .m3u8 so browser cache & Go manifestCache coalesce directly with hls.js!
            const probe = await fetch(proxyUrl, { signal: ctrl.signal });
            if (!probe || !probe.ok) return null;
            const head = (await probe.text()).trimStart();
            if (!head.startsWith('#EXTM3U') || head.toLowerCase().includes('enc-aesgcm')) {
                return null;
            }
        } else {
            const probe = await fetch(proxyUrl, {
                headers: { Range: 'bytes=0-63' },
                signal: ctrl.signal,
            });
            if (!probe || !probe.ok) return null;
            const ct = (probe.headers?.get?.('Content-Type') || '').toLowerCase();
            if (ct.includes('text/html')) return null;
        }
        const end = typeof performance !== 'undefined' ? performance.now() : Date.now();
        return {
            server: serverName,
            proxyUrl,
            formatId: isHls ? 'hls' : 'mp4',
            latency: end - start,
        };
    } catch {
        return null;
    } finally {
        clearTimeout(timer);
        parentSignal?.removeEventListener('abort', onParent);
    }
}

export function preprobeEpisodeStream(
    slug: string,
    movie: MovieDetail,
    episode: number,
    preferredServer?: string
): Promise<CachedStreamProbe | null> {
    if (!slug || !movie?.episodes || movie.episodes.length === 0) return Promise.resolve(null);

    const cached = getCachedStreamProbe(slug, episode, preferredServer);
    if (cached) return Promise.resolve(cached);

    const inflightKey = makeProbeKey(slug, episode, preferredServer);
    const existing = streamProbeInflight.get(inflightKey);
    if (existing) return existing;

    const episodes: Episode[] = movie.episodes;
    const findEp = (srv: string) =>
        episodes.find(e => e.number === episode && (e.serverName || e.server_name) === srv) ||
        (episodes.filter(e => (e.serverName || e.server_name) === srv).length === 1
            ? episodes.find(e => (e.serverName || e.server_name) === srv)
            : undefined);

    const servers = preferredServer
        ? [preferredServer]
        : Array.from(new Set(episodes.map(e => e.serverName || e.server_name).filter((s): s is string => !!s)));

    const directCandidates: Array<{ server: string; url: string }> = [];
    for (const server of servers) {
        const ep = findEp(server);
        if (ep?.url && (isDirectHlsStreamUrl(ep.url) || isDirectVideoFileUrl(ep.url))) {
            directCandidates.push({ server, url: ep.url });
            if (directCandidates.length >= 3) break;
        }
    }

    if (directCandidates.length === 0) return Promise.resolve(null);

    const promise = (async () => {
        const ctrl = new AbortController();
        try {
            const raceWinner = await new Promise<CachedStreamProbe | null>((resolve) => {
                let settled = false;
                let remaining = directCandidates.length;

                directCandidates.forEach((cand) => {
                    probeDirectStreamCandidate(cand.server, cand.url, ctrl.signal, 4500)
                        .then((res) => {
                            if (res && !settled) {
                                settled = true;
                                ctrl.abort();
                                resolve({
                                    server: res.server,
                                    proxyUrl: res.proxyUrl,
                                    formatId: res.formatId,
                                    checkedAt: Date.now(),
                                });
                                return;
                            }
                            remaining--;
                            if (remaining <= 0 && !settled) {
                                settled = true;
                                resolve(null);
                            }
                        })
                        .catch(() => {
                            remaining--;
                            if (remaining <= 0 && !settled) {
                                settled = true;
                                resolve(null);
                            }
                        });
                });
            });

            if (raceWinner) {
                setCachedStreamProbe(slug, episode, raceWinner);
            }
            return raceWinner;
        } finally {
            streamProbeInflight.delete(inflightKey);
        }
    })();

    streamProbeInflight.set(inflightKey, promise);
    return promise;
}

// ---------------------------------------------------------------------------
// Predictive Route, Image, Detail & Watch Prefetching
// ---------------------------------------------------------------------------

export type PrefetchRouteName =
    | 'detail'
    | 'watch'
    | 'catalog'
    | 'schedule'
    | 'mylist'
    | 'extensions'
    | 'actor';

export function prefetchRoute(route: PrefetchRouteName): void {
    if (isTestEnv() || prefetchedRoutes.has(route)) return;
    prefetchedRoutes.add(route);

    switch (route) {
        case 'detail':
            void import('../pages/MovieDetailPage');
            break;
        case 'watch':
            void import('../pages/Watch');
            break;
        case 'catalog':
            void import('../pages/CatalogPage');
            break;
        case 'schedule':
            void import('../pages/SchedulePage');
            break;
        case 'mylist':
            void import('../pages/MyList');
            break;
        case 'extensions':
            void import('../pages/ExtensionsPage');
            break;
        case 'actor':
            void import('../pages/ActorPage');
            break;
    }
}

export function prefetchImage(url: string | undefined): void {
    if (isTestEnv() || !url || typeof Image === 'undefined') return;
    if (prefetchedImages.has(url)) return;
    if (prefetchedImages.size >= MAX_IMAGE_PREFETCH) {
        const first = prefetchedImages.values().next().value;
        if (first) prefetchedImages.delete(first);
    }
    prefetchedImages.add(url);
    const img = new Image();
    img.decoding = 'async';
    img.src = url;
}

export function prefetchMovieDetail(slug: string | undefined, preview?: Movie | null): void {
    if (!slug) return;
    if (preview) seedMoviePreview(preview);
    prefetchRoute('detail');

    const imgUrl = getProxiedImageUrl(preview?.backdrop || preview?.thumbnail, 1280);
    if (imgUrl) prefetchImage(imgUrl);

    if (isTestEnv()) return;

    const existing = detailMem.get(slug);
    if (existing && Date.now() - existing.ts < DETAIL_FRESH_MS) return;

    void runWithPrefetchLimit(() => fetchMovieDetail(slug).catch(() => null));
}

export function prefetchWatchMovie(
    slug: string | undefined,
    preview?: Movie | null,
    episode = 1
): void {
    if (!slug) return;
    if (preview) seedMoviePreview(preview);
    prefetchRoute('watch');

    const imgUrl = getProxiedImageUrl(preview?.backdrop || preview?.thumbnail, 1280);
    if (imgUrl) prefetchImage(imgUrl);

    if (isTestEnv()) return;

    void runWithPrefetchLimit(async () => {
        try {
            const detail = await fetchMovieDetail(slug);
            if (detail) {
                await preprobeEpisodeStream(slug, detail, episode);
            }
        } catch {
            // Silent best-effort prefetch
        }
    });
}

export function clearAllCaches(): void {
    catalogMem.clear();
    catalogInflight.clear();
    detailMem.clear();
    detailInflight.clear();
    previewMem.clear();
    streamProbeMem.clear();
    streamProbeInflight.clear();
    prefetchedRoutes.clear();
    prefetchedImages.clear();
}
