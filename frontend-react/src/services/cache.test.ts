import { describe, it, expect, vi, beforeEach, afterEach } from 'vitest';
import {
    clearAllCaches,
    fetchCatalog,
    fetchMovieDetail,
    getCachedCatalog,
    getCachedMovieDetail,
    getCachedStreamProbe,
    getMoviePreview,
    preprobeEpisodeStream,
    seedMoviePreview,
} from './cache';
import type { Movie, MovieDetail } from '../types';

describe('services/cache', () => {
    beforeEach(() => {
        clearAllCaches();
    });

    afterEach(() => {
        vi.unstubAllGlobals();
        vi.restoreAllMocks();
    });

    it('deduplicates concurrent catalog fetches and serves cached entries', async () => {
        const sampleMovies: Movie[] = [
            { id: '1', title: 'Test Film', slug: 'test-film', thumbnail: 'https://img.example.org/1.jpg', category: 'phim-le', year: 2026 },
        ];
        const fetchMock = vi.fn(async () => new Response(JSON.stringify(sampleMovies), { status: 200 }));
        vi.stubGlobal('fetch', fetchMock);

        const [a, b] = await Promise.all([
            fetchCatalog('/api/videos/home?page=1'),
            fetchCatalog('/api/videos/home?page=1'),
        ]);

        expect(fetchMock).toHaveBeenCalledTimes(1);
        expect(a).toHaveLength(1);
        expect(b[0].slug).toBe('test-film');
        expect(getCachedCatalog('/api/videos/home?page=1')?.[0].title).toBe('Test Film');

        // Second sequential call hits memory cache without another fetch
        const c = await fetchCatalog('/api/videos/home?page=1');
        expect(c[0].id).toBe('1');
        expect(fetchMock).toHaveBeenCalledTimes(1);
    });

    it('seeds movie preview instantly and caches/coalesces movie detail requests', async () => {
        const preview: Movie = {
            id: '42',
            title: 'Instant Poster',
            slug: 'instant-poster',
            thumbnail: 'https://img.example.org/p.jpg',
            category: 'movies',
            year: 2026,
        };
        seedMoviePreview(preview);
        expect(getMoviePreview('instant-poster')?.title).toBe('Instant Poster');

        const detail: MovieDetail = {
            ...preview,
            description: 'Fast load',
            episodes: [{ number: 1, title: 'Ep 1', url: 'https://cdn.example.org/ep1.m3u8', serverName: 'S1' }],
        };
        const fetchMock = vi.fn(async () => new Response(JSON.stringify(detail), { status: 200 }));
        vi.stubGlobal('fetch', fetchMock);

        const [d1, d2] = await Promise.all([
            fetchMovieDetail('instant-poster'),
            fetchMovieDetail('instant-poster'),
        ]);
        expect(fetchMock).toHaveBeenCalledTimes(1);
        expect(d1.episodes).toHaveLength(1);
        expect(d2.slug).toBe('instant-poster');
        expect(getCachedMovieDetail('instant-poster')?.description).toBe('Fast load');
    });

    it('pre-probes direct HLS episode stream and stores fastest winner', async () => {
        const movie: MovieDetail = {
            id: '99',
            title: 'Fast Stream',
            slug: 'fast-stream',
            thumbnail: '',
            description: '',
            category: 'movies',
            episodes: [
                { number: 1, title: 'Ep 1', url: 'https://cdn.example.org/ep1/master.m3u8', serverName: 'VIP' },
            ],
        };

        const fetchMock = vi.fn(async () => new Response('#EXTM3U\n#EXTINF:4.0,\nseg0.ts\n', { status: 200 }));
        vi.stubGlobal('fetch', fetchMock);

        const probed = await preprobeEpisodeStream('fast-stream', movie, 1);
        expect(probed).not.toBeNull();
        expect(probed?.server).toBe('VIP');
        expect(probed?.formatId).toBe('hls');
        expect(getCachedStreamProbe('fast-stream', 1, 'VIP')?.proxyUrl).toContain('master.m3u8');
    });
});
