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
import { CATEGORIES, GENRES } from '../constants';
import { useLang } from '../context/LanguageContext';
import { useTheme } from '../context/ThemeContext';

import { useMyList } from '../hooks/useMyList';
import { useSmartRecommendations } from '../hooks/useSmartRecommendations';
import { useWatchProgress } from '../hooks/useWatchProgress';

export const HomeContent = () => {
    const [movies, setMovies] = useState<Movie[]>([]);
    const [loading, setLoading] = useState(true);
    const [fetchingMore, setFetchingMore] = useState(false);
    const [page, setPage] = useState(1);
    const [hasMore, setHasMore] = useState(true);

    const { watchHistory, savedMovies } = useMyList();
    const { getContinueWatchingMovies } = useWatchProgress();
    const continueWatching = getContinueWatchingMovies();
    const [searchParams] = useSearchParams();
    const query = searchParams.get('q');
    const category = searchParams.get('category');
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
        setMovies([]);
        setPage(1);
        setHasMore(true);
        setLoading(true);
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
        const fetchMovies = async () => {
            if (page === 1) setLoading(true);
            else setFetchingMore(true);

            try {
                let endpoint = '/api/videos/home';
                if (query) {
                    endpoint = `/api/videos/search?q=${encodeURIComponent(query)}&page=${page}`;
                } else if (category && category !== 'home') {
                    endpoint = `/api/videos/home?category=${category}&page=${page}`;
                } else {
                    endpoint = `/api/videos/home?page=${page}`;
                }

                const res = await fetch(endpoint);
                if (!res.ok) throw new Error(`HTTP error! status: ${res.status}`);
                const data = await res.json();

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
            } catch {
                console.error("Failed to fetch movies");
            } finally {
                setLoading(false);
                setFetchingMore(false);
            }
        };

        fetchMovies();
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
        if (query) return `Kết quả cho "${query}"`;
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

    // ── Filtered View (search / category) ────────────────────────────
    if (isFiltered) {
        return (
            <div>
                <MobileGenreBar />
                <div className="px-4 sm:px-6 lg:px-12 pt-4 pb-12">
                    <h2 className="text-xl font-bold mb-6 flex items-center gap-3 text-[var(--text-primary)]">
                        <span className="w-1 h-6 bg-accent rounded-full" />
                        {getTitle()}
                    </h2>

                    <div className="grid grid-cols-3 min-[400px]:grid-cols-4 md:grid-cols-5 lg:grid-cols-6 gap-3 md:gap-4">
                        {movies.map((movie, index) => (
                            <MovieCard key={`${movie.id}-${index}`} movie={movie} />
                        ))}
                    </div>

                    <div ref={lastElementRef} className="h-10 w-full" />

                    {loading && (
                        <div className="grid grid-cols-3 min-[400px]:grid-cols-4 md:grid-cols-5 lg:grid-cols-6 gap-3 md:gap-4 mt-4">
                            {[...Array(12)].map((_, i) => (
                                <div key={i} className="aspect-[2/3] bg-[var(--bg-elevated)] rounded-lg animate-pulse" />
                            ))}
                        </div>
                    )}

                    {!loading && movies.length === 0 && (
                        <div className="text-center py-16 text-[var(--text-muted)]">
                            {t.exploreEmpty}
                        </div>
                    )}
                </div>
            </div>
        );
    }

    // ── Home View (curated rows) ─────────────────────────────────────
    return (
        <div className="space-y-10 pb-12">
            {/* Hero Carousel Banner at the very top */}
            {movies.length > 0 ? (
                <div className="-mt-14 relative z-10">
                    <Hero movies={movies.slice(0, 5)} />
                </div>
            ) : !loading && (
                <div className="px-4 sm:px-6 lg:px-12 pt-4">
                    <div className="rounded-2xl border border-[var(--border-subtle)] bg-[var(--bg-secondary)]/90 p-5 sm:p-6 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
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
                            className="inline-flex items-center justify-center gap-2 px-4 py-2.5 rounded-xl bg-[var(--accent)] text-black font-semibold text-sm shrink-0 hover:opacity-90 transition-opacity"
                        >
                            <Puzzle className="w-4 h-4" />
                            Configure Sources
                        </Link>
                    </div>
                </div>
            )}

            {/* Mobile Genre Quick Filter Bar */}
            <MobileGenreBar />

            {/* Community charts: Trending / Favorite / Hot Genres */}
            {isNewLayout && <ChartColumns />}

            <div className="px-4 sm:px-6 lg:px-12 space-y-10">
                {/* Personal Section */}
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

                {/* Smart Recommendations */}
                {recommendations.length > 0 && (
                    <section>
                        {recommendations.map(rec => (
                            <MovieRow key={rec.id} title={rec.title} category={rec.category} cardAspect="poster" />
                        ))}
                    </section>
                )}

                {/* Director / Cast Suggestions */}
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

                {/* New Updates */}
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

                {/* Top 10 by Category */}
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

                {/* Genre Rows */}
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

            {/* FAQ section (mamphim style) */}
            {isNewLayout && <FAQSection />}
        </div>
    );
};
