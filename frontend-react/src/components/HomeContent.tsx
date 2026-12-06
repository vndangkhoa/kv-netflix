import { useState, useEffect, useRef, useCallback, useMemo } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { Puzzle } from 'lucide-react';
import type { Movie } from '../types';
import MovieRow from './MovieRow';
import { MovieCard } from './MovieCard';
import { Hero } from './Hero';
import { ChartColumns } from './ChartColumns';
import { FAQSection } from './FAQSection';
import { MobileGenreBar } from './MobileGenreBar';
import { CATEGORIES, GENRES, COUNTRIES } from '../constants';
import { useLang } from '../context/LanguageContext';
import { useTheme } from '../context/ThemeContext';

import { useMyList } from '../hooks/useMyList';
import { useSmartRecommendations } from '../hooks/useSmartRecommendations';
import { useWatchProgress } from '../hooks/useWatchProgress';
import { fetchCatalog, getCachedCatalog } from '../services/cache';

const buildHomeEndpoint = (query: string | null, category: string | null, page: number) => {
    if (query) return `/api/videos/search?q=${encodeURIComponent(query)}&page=${page}`;
    if (category && category !== 'home') return `/api/videos/home?category=${category}&page=${page}`;
    return `/api/videos/home?page=${page}`;
};

export const HomeContent = () => {
    const [searchParams] = useSearchParams();
    const query = searchParams.get('q');
    const category = searchParams.get('category');

    const initialEndpoint = buildHomeEndpoint(query, category, 1);
    const initialCached = getCachedCatalog(initialEndpoint);

    const [movies, setMovies] = useState<Movie[]>(() =>
        initialCached ? [...initialCached].sort((a, b) => (b.year || 0) - (a.year || 0)) : []
    );
    const [loading, setLoading] = useState(!initialCached);
    const [fetchingMore, setFetchingMore] = useState(false);
    const [page, setPage] = useState(1);
    const [hasMore, setHasMore] = useState(true);

    const { watchHistory, savedMovies } = useMyList();
    const { getContinueWatchingMovies } = useWatchProgress();
    const continueWatching = getContinueWatchingMovies();
    const { t, lang } = useLang();
    const { layoutTheme } = useTheme();

    const isFiltered = !!(query || (category && category !== 'home'));
    const isNewLayout = layoutTheme === 'new';

    const observer = useRef<IntersectionObserver | null>(null);
    const [rowMoviesMap, setRowMoviesMap] = useState<Record<string, Movie[]>>({});

    const handleRowMoviesLoaded = useCallback((rowId: string, loadedMovies: Movie[]) => {
        setRowMoviesMap(prev => {
            const existing = prev[rowId];
            if (existing && existing.length === loadedMovies.length && existing.every((m, i) => m.id === loadedMovies[i].id)) {
                return prev;
            }
            return { ...prev, [rowId]: loadedMovies };
        });
    }, []);

    useEffect(() => {
        setRowMoviesMap({});
        const cachedFirst = getCachedCatalog(buildHomeEndpoint(query, category, 1));
        if (cachedFirst) {
            setMovies([...cachedFirst].sort((a, b) => (b.year || 0) - (a.year || 0)));
            setLoading(false);
        } else {
            setMovies([]);
            setLoading(true);
        }
        setPage(1);
        setHasMore(true);
    }, [query, category]);

    const rowOrder = useMemo(() => [
        'continueWatching',
        'myList',
        'latestUpdates',
        ...CATEGORIES.filter(c => c.id !== 'my-list').map(c => `cat-${c.id}`),
        ...GENRES.slice(0, 8).map(g => `genre-${g.id}`),
    ], []);

    const getExcludeIds = useCallback((rowId: string): Set<string> => {
        const excludeSet = new Set<string>();

        if (movies.length > 0) {
            movies.slice(0, 5).forEach(m => {
                if (m.id) excludeSet.add(m.id);
                if (m.slug) excludeSet.add(m.slug);
                const normTitle = (m.title || '').toLowerCase().replace(/[[({].*?[)\]}]/g, '').replace(/[^a-z0-9]/g, '');
                if (normTitle) excludeSet.add(normTitle);
            });
        }

        const targetIdx = rowOrder.indexOf(rowId);
        if (targetIdx > 0) {
            for (let i = 0; i < targetIdx; i++) {
                const prevRowId = rowOrder[i];
                const prevMovies = rowMoviesMap[prevRowId] || [];
                for (const m of prevMovies) {
                    if (m.id) excludeSet.add(m.id);
                    if (m.slug) excludeSet.add(m.slug);
                    const normTitle = (m.title || '').toLowerCase().replace(/[[({].*?[)\]}]/g, '').replace(/[^a-z0-9]/g, '');
                    if (normTitle) excludeSet.add(normTitle);
                }
            }
        }
        return excludeSet;
    }, [movies, rowOrder, rowMoviesMap]);

    useEffect(() => {
        let cancelled = false;
        const endpoint = buildHomeEndpoint(query, category, page);
        const cached = page === 1 ? getCachedCatalog(endpoint) : null;

        const applyData = (data: Movie[]) => {
            if (cancelled) return;
            if (!data || data.length === 0) {
                setHasMore(false);
            } else {
                setMovies(prev => {
                    const sortedData = [...data].sort((a: Movie, b: Movie) => (b.year || 0) - (a.year || 0));
                    if (page === 1) return sortedData;
                    const existingIds = new Set(prev.map(m => m.id));
                    const combined = [...prev, ...sortedData.filter((m: Movie) => !existingIds.has(m.id))];
                    return combined.sort((a: Movie, b: Movie) => (b.year || 0) - (a.year || 0));
                });
            }
        };

        const run = async () => {
            if (page === 1) {
                if (!cached) setLoading(true);
            } else {
                setFetchingMore(true);
            }

            try {
                const data = await fetchCatalog(endpoint, {
                    onRevalidate: (fresh) => {
                        if (page === 1) applyData(fresh);
                    },
                });
                applyData(data);
            } catch {
                console.error("Failed to fetch movies");
            } finally {
                if (!cancelled) {
                    setLoading(false);
                    setFetchingMore(false);
                }
            }
        };

        run();
        return () => { cancelled = true; };
    }, [page, query, category]);

    const lastElementRef = useCallback((node: HTMLDivElement) => {
        if (loading || fetchingMore) return;
        if (observer.current) observer.current.disconnect();

        observer.current = new IntersectionObserver(entries => {
            if (entries[0].isIntersecting && hasMore) {
                setPage(prevPage => prevPage + 1);
            }
        });

        if (node) observer.current.observe(node);
    }, [loading, fetchingMore, hasMore]);

    const getTitle = () => {
        if (query) return `${lang === 'vi' ? 'Kết quả cho' : 'Results for'} "${query}"`;
        if (category === 'phim-le') return t.movies;
        if (category === 'phim-bo') return t.series;
        if (category === 'hoat-hinh') return t.animation;
        if (category === 'tv-shows') return t.tvShows;
        if (category === 'phim-sap-chieu') return t.upcoming;
        if (category === 'phim-hay') return t.movies;
        if (category) {
            const cat = CATEGORIES.find(c => c.id === category);
            if (cat) return t[cat.nameKey as keyof typeof t] as string;
            const genre = GENRES.find(g => g.id === category);
            if (genre) return lang === 'vi' ? genre.vi : genre.en;
            const country = COUNTRIES.find(c => c.id === category);
            if (country) return lang === 'vi' ? country.vi : country.en;
            return category;
        }
        return t.home;
    };

    const lastWatched = watchHistory.length > 0 ? watchHistory[0] : null;
    const recommendations = useSmartRecommendations(watchHistory);

    // Filtered View (search / category) — offset below fixed top toolbar
    if (isFiltered) {
        return (
            <div className="pt-14 sm:pt-16">
                <MobileGenreBar />
                <div className="px-4 sm:px-6 lg:px-10 pt-5 pb-12">
                    <h1 className="text-xl sm:text-2xl font-bold mb-6 tracking-tight text-[var(--text-primary)]">
                        {getTitle()}
                    </h1>

                    <div className="grid grid-cols-2 sm:grid-cols-4 xl:grid-cols-6 gap-3 sm:gap-4">
                        {movies.map((movie, index) => (
                            <MovieCard key={`${movie.id}-${index}`} movie={movie} />
                        ))}
                    </div>

                    <div ref={lastElementRef} className="h-10 w-full" />

                    {loading && (
                        <div className="grid grid-cols-2 sm:grid-cols-4 xl:grid-cols-6 gap-3 sm:gap-4 mt-4">
                            {[...Array(12)].map((_, i) => (
                                <div key={i} className="aspect-[2/3] bg-[var(--bg-tertiary)] rounded-2xl animate-pulse" />
                            ))}
                        </div>
                    )}

                    {!loading && movies.length === 0 && (
                        <div className="rounded-2xl bg-[var(--bg-secondary)] border border-[var(--border-subtle)] text-center py-16 px-4 text-[var(--text-muted)]">
                            {t.noResults}
                        </div>
                    )}
                </div>
            </div>
        );
    }

    // Home View (curated rows)
    return (
        <div className="space-y-8 sm:space-y-10 pb-10">
            {movies.length > 0 ? (
                <Hero movies={movies.slice(0, 5)} />
            ) : loading ? (
                <div
                    aria-hidden="true"
                    className="relative w-full h-[64vh] sm:h-[70vh] lg:h-[78vh] min-h-[460px] max-h-[820px] bg-[var(--bg-secondary)] animate-pulse flex items-end pb-12 sm:pb-14 lg:pb-16 px-4 sm:px-8 lg:px-12"
                >
                    <div className="max-w-xl w-full space-y-4">
                        <div className="h-4 w-40 rounded-full bg-[var(--bg-tertiary)]" />
                        <div className="h-12 w-3/4 rounded-2xl bg-[var(--bg-tertiary)]" />
                        <div className="flex gap-3 pt-1">
                            <div className="h-11 w-32 rounded-full bg-[var(--bg-tertiary)]" />
                            <div className="h-11 w-28 rounded-full bg-[var(--bg-tertiary)]" />
                        </div>
                    </div>
                </div>
            ) : (
                <div className="pt-20 sm:pt-24 px-4 sm:px-6 lg:px-10">
                    <div className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-secondary)] p-5 sm:p-6 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
                        <div className="space-y-1">
                            <h2 className="text-base font-semibold flex items-center gap-2 text-[var(--text-primary)]">
                                <Puzzle className="w-5 h-5 text-[var(--accent)]" />
                                No Media Sources Active
                            </h2>
                            <p className="text-sm text-[var(--text-muted)]">
                                Connect an external scraper URL to browse and stream your movie catalog across all servers.
                            </p>
                        </div>
                        <Link
                            to="/extensions"
                            className="min-h-[44px] inline-flex items-center justify-center gap-2 px-5 py-2.5 rounded-full bg-[var(--accent)] text-[var(--accent-contrast)] font-semibold text-sm shrink-0 hover:bg-[var(--accent-hover)] transition-colors"
                        >
                            <Puzzle className="w-4 h-4" />
                            Configure Sources
                        </Link>
                    </div>
                </div>
            )}

            <MobileGenreBar />

            {isNewLayout && <ChartColumns />}

            <div className="px-4 sm:px-6 lg:px-10 space-y-8 sm:space-y-10">
                {(continueWatching.length > 0 || savedMovies.length > 0) && (
                    <section>
                        {continueWatching.length > 0 && (
                            <MovieRow
                                rowId="continueWatching"
                                title={t.continueWatching}
                                movies={continueWatching}
                                cardAspect="poster"
                                onMoviesLoaded={handleRowMoviesLoaded}
                            />
                        )}
                        {savedMovies.length > 0 && (
                            <MovieRow
                                rowId="myList"
                                title={t.myList}
                                movies={savedMovies}
                                cardAspect="poster"
                                excludeIds={getExcludeIds("myList")}
                                onMoviesLoaded={handleRowMoviesLoaded}
                            />
                        )}
                    </section>
                )}

                {recommendations.length > 0 && (
                    <section>
                        {recommendations.map(rec => (
                            <MovieRow key={rec.id} title={rec.title} category={rec.category} cardAspect="poster" />
                        ))}
                    </section>
                )}

                {lastWatched && (lastWatched.director || (lastWatched.cast && lastWatched.cast.length > 0)) && (
                    <section>
                        {lastWatched.director && (
                            <MovieRow
                                title={`${t.director} ${lastWatched.director.replace(/,$/, '').trim()}`}
                                searchQuery={lastWatched.director.replace(/,$/, '').trim()}
                                cardAspect="poster"
                                key={`dir-${lastWatched.id}`}
                            />
                        )}
                        {lastWatched.cast && lastWatched.cast.length > 0 && (
                            <MovieRow
                                title={`${t.castMember} ${lastWatched.cast[0].replace(/,$/, '').trim()}`}
                                searchQuery={lastWatched.cast[0].replace(/,$/, '').trim()}
                                cardAspect="poster"
                                key={`act-${lastWatched.id}`}
                            />
                        )}
                    </section>
                )}

                <section>
                    <MovieRow
                        rowId="latestUpdates"
                        title={t.latestUpdates}
                        category="home"
                        cardAspect="poster"
                        excludeIds={getExcludeIds("latestUpdates")}
                        onMoviesLoaded={handleRowMoviesLoaded}
                    />
                </section>

                <section>
                    {CATEGORIES.filter(c => c.id !== 'my-list').map((cat) => (
                        <MovieRow
                            key={cat.id}
                            rowId={`cat-${cat.id}`}
                            title={`Top 10 ${cat.id === 'han-quoc' ? 'K-drama' : cat.id === 'trung-quoc' ? 'C-drama' : t[cat.nameKey as keyof typeof t] || cat.nameKey}`}
                            category={cat.id}
                            limit={10}
                            cardAspect="poster"
                            excludeIds={getExcludeIds(`cat-${cat.id}`)}
                            onMoviesLoaded={handleRowMoviesLoaded}
                        />
                    ))}
                </section>

                <section>
                    {GENRES.slice(0, 8).map(g => (
                        <MovieRow
                            key={g.id}
                            rowId={`genre-${g.id}`}
                            title={lang === 'vi' ? g.vi : g.en}
                            category={g.id}
                            excludeIds={getExcludeIds(`genre-${g.id}`)}
                            onMoviesLoaded={handleRowMoviesLoaded}
                        />
                    ))}
                </section>
            </div>

            {isNewLayout && <FAQSection />}
        </div>
    );
};
