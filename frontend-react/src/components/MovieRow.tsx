import { useEffect, useState, useRef } from 'react';
import { Link } from 'react-router-dom';
import { ChevronLeft, ChevronRight } from 'lucide-react';
import type { Movie } from '../types';
import { MovieCard } from './MovieCard';
import { useLang } from '../context/LanguageContext';
import { fetchCatalog, getCachedCatalog } from '../services/cache';

interface MovieRowProps {
    rowId?: string;
    title: string;
    category?: string;
    searchQuery?: string;
    limit?: number;
    layout?: 'row' | 'grid';
    cardAspect?: 'poster' | 'landscape';
    movies?: Movie[];
    excludeIds?: Set<string>;
    onMoviesLoaded?: (rowId: string, movies: Movie[]) => void;
}

function deduplicateMovies(list: Movie[], excludeIds?: Set<string>): Movie[] {
    const localSeen = new Set<string>();
    const unique: Movie[] = [];
    for (const m of list) {
        if (!m) continue;

        const normTitle = (m.title || '')
            .toLowerCase()
            .replace(/[[({].*?[)\]}]/g, '')
            .replace(/[^a-z0-9]/g, '');

        const key = m.id || m.slug || normTitle;

        const isExcluded = excludeIds && (
            (m.id && excludeIds.has(m.id)) ||
            (m.slug && excludeIds.has(m.slug)) ||
            (normTitle && excludeIds.has(normTitle))
        );

        if (!isExcluded && key && !localSeen.has(key) && (!normTitle || !localSeen.has(normTitle))) {
            if (key) localSeen.add(key);
            if (normTitle) localSeen.add(normTitle);
            unique.push(m);
        }
    }
    return unique;
}

const MovieRow = ({ rowId, title, category, searchQuery, limit, layout = 'row', cardAspect = 'poster', movies: manualMovies, excludeIds, onMoviesLoaded }: MovieRowProps) => {
    const { t } = useLang();
    const endpoint = searchQuery
        ? `/api/videos/search?q=${encodeURIComponent(searchQuery)}`
        : (category && category !== 'home')
            ? `/api/videos/home?category=${category}`
            : '/api/videos/home';

    const cachedInitial = !manualMovies ? getCachedCatalog(endpoint) : null;
    const [movies, setMovies] = useState<Movie[]>(() => {
        if (!cachedInitial) return [];
        let result = deduplicateMovies(cachedInitial, excludeIds);
        result.sort((a, b) => (b.year || 0) - (a.year || 0));
        if (limit && result.length > 0) result = result.slice(0, limit);
        return result;
    });
    const [loading, setLoading] = useState(!manualMovies && !cachedInitial);
    const [inView, setInView] = useState(() =>
        !!manualMovies || !!cachedInitial || rowId === 'latestUpdates' || typeof IntersectionObserver === 'undefined'
    );
    const sectionWrapRef = useRef<HTMLDivElement>(null);
    const rowRef = useRef<HTMLDivElement>(null);
    const [isDragging, setIsDragging] = useState(false);
    const isDown = useRef(false);
    const startX = useRef(0);
    const scrollLeft = useRef(0);
    const prevLoadedKeysRef = useRef<string>('');
    const prevRenderedKeysRef = useRef<string>('');

    useEffect(() => {
        if (inView || !sectionWrapRef.current || typeof IntersectionObserver === 'undefined') return;
        const obs = new IntersectionObserver(
            (entries) => {
                if (entries.some(e => e.isIntersecting)) {
                    setInView(true);
                    obs.disconnect();
                }
            },
            { rootMargin: '700px 0px' }
        );
        obs.observe(sectionWrapRef.current);
        return () => obs.disconnect();
    }, [inView]);

    useEffect(() => {
        if (!manualMovies && !inView) return;
        let cancelled = false;

        const applyData = (raw: Movie[], shouldSort: boolean) => {
            if (cancelled) return;
            let result = deduplicateMovies(raw, excludeIds);
            if (shouldSort) {
                result.sort((a, b) => (b.year || 0) - (a.year || 0));
            }
            if (limit && result.length > 0) {
                result = result.slice(0, limit);
            }
            const keys = result.map(m => m.id || m.slug || m.title).join(',');
            if (prevRenderedKeysRef.current !== keys) {
                prevRenderedKeysRef.current = keys;
                setMovies(result);
            }
            if (rowId && onMoviesLoaded && prevLoadedKeysRef.current !== keys) {
                prevLoadedKeysRef.current = keys;
                onMoviesLoaded(rowId, result);
            }
        };

        const loadMovies = async () => {
            if (manualMovies) {
                applyData(manualMovies, rowId !== 'continueWatching');
                setLoading(false);
                return;
            }

            try {
                const data = await fetchCatalog(endpoint, {
                    onRevalidate: (fresh) => applyData(fresh, true),
                });
                applyData(data, true);
            } catch {
                console.error(`Failed to fetch movies for row ${title}`);
            } finally {
                if (!cancelled) setLoading(false);
            }
        };
        loadMovies();
        return () => { cancelled = true; };
    }, [endpoint, inView, limit, manualMovies, title, excludeIds, rowId, onMoviesLoaded]);

    const scroll = (direction: 'left' | 'right') => {
        if (rowRef.current) {
            const { current } = rowRef;
            const scrollAmount = direction === 'left' ? -current.clientWidth * 0.85 : current.clientWidth * 0.85;
            current.scrollBy({ left: scrollAmount, behavior: 'smooth' });
        }
    };

    const cardWidthClass = cardAspect === 'landscape'
        ? 'w-[210px] sm:w-[250px] md:w-[280px] lg:w-[310px] xl:w-[340px]'
        : 'w-[132px] sm:w-[154px] md:w-[172px] lg:w-[186px] xl:w-[200px]';

    const skeletonWidthClass = cardAspect === 'landscape'
        ? 'min-w-[210px] sm:min-w-[250px] md:min-w-[280px] lg:min-w-[310px] xl:min-w-[340px] aspect-video'
        : 'min-w-[132px] sm:min-w-[154px] md:min-w-[172px] lg:min-w-[186px] xl:min-w-[200px] aspect-[2/3]';

    const gridColsClass = cardAspect === 'landscape'
        ? 'grid-cols-2 sm:grid-cols-4'
        : 'grid-cols-2 sm:grid-cols-4 xl:grid-cols-6';

    if (loading) return (
        <div ref={sectionWrapRef} className="mb-8 space-y-3.5">
            <div className="h-6 w-44 bg-[var(--bg-tertiary)] rounded-lg animate-pulse" />
            {layout === 'row' ? (
                <div className="flex gap-3 sm:gap-4 overflow-hidden">
                    {[...Array(6)].map((_, i) => (
                        <div
                            key={i}
                            className={`${skeletonWidthClass} bg-[var(--bg-tertiary)] rounded-2xl animate-pulse`}
                        />
                    ))}
                </div>
            ) : (
                <div className={`grid ${gridColsClass} gap-3 sm:gap-4`}>
                    {[...Array(12)].map((_, i) => (
                        <div key={i} className={`${cardAspect === 'landscape' ? 'aspect-video' : 'aspect-[2/3]'} bg-[var(--bg-tertiary)] rounded-2xl animate-pulse`} />
                    ))}
                </div>
            )}
        </div>
    );

    const handlePointerDown = (e: React.PointerEvent) => {
        if (e.pointerType !== 'mouse' || !rowRef.current) return;
        isDown.current = true;
        startX.current = e.pageX - rowRef.current.offsetLeft;
        scrollLeft.current = rowRef.current.scrollLeft;
    };

    const handlePointerUp = (e: React.PointerEvent) => {
        if (!isDown.current) return;
        isDown.current = false;
        if (isDragging) {
            setIsDragging(false);
            e.currentTarget.releasePointerCapture(e.pointerId);
        }
    };

    const handlePointerMove = (e: React.PointerEvent) => {
        if (!isDown.current || !rowRef.current) return;
        e.preventDefault();
        const x = e.pageX - rowRef.current.offsetLeft;
        const walk = (x - startX.current) * 2;

        if (Math.abs(x - startX.current) > 5) {
            if (!isDragging) {
                setIsDragging(true);
                e.currentTarget.setPointerCapture(e.pointerId);
            }
        }

        if (isDragging) {
            rowRef.current.scrollLeft = scrollLeft.current - walk;
        }
    };

    if (movies.length === 0) return null;

    return (
        <section ref={sectionWrapRef} className="mb-8 group/row relative">
            <div className="flex items-center justify-between gap-3 mb-3.5">
                <h2 className="text-lg sm:text-xl font-bold tracking-tight text-[var(--text-primary)]">
                    {title}
                </h2>
                {category && (
                    <Link
                        to={`/?category=${category}`}
                        tabIndex={0}
                        className="inline-flex items-center gap-0.5 text-xs font-semibold text-[var(--text-muted)] hover:text-[var(--accent)] transition-colors px-2 py-1 rounded-full shrink-0"
                    >
                        <span>{t.viewAll}</span>
                        <ChevronRight size={14} />
                    </Link>
                )}
            </div>

            {layout === 'row' ? (
                <div className="relative group">
                    <div className="hidden lg:block absolute left-0 top-0 bottom-4 z-10 w-10 opacity-0 group-hover:opacity-100 transition-opacity duration-250 pointer-events-none scroll-fade-left" />
                    <button
                        type="button"
                        onClick={() => scroll('left')}
                        className="hidden lg:flex absolute left-2 top-[38%] -translate-y-1/2 z-20 w-11 h-11 rounded-full liquid-glass items-center justify-center opacity-0 group-hover:opacity-100 text-[var(--text-primary)] hover:text-[var(--accent)] transition-all"
                        aria-label="Scroll left"
                    >
                        <ChevronLeft size={22} />
                    </button>

                    <div
                        ref={rowRef}
                        className={`flex gap-3 sm:gap-4 overflow-x-auto pb-2 scrollbar-hide select-none overscroll-x-contain ${
                            isDragging ? 'cursor-grabbing snap-none' : 'cursor-grab snap-x snap-mandatory'
                        }`}
                        style={{ scrollbarWidth: 'none', msOverflowStyle: 'none' }}
                        onPointerDown={handlePointerDown}
                        onPointerUp={handlePointerUp}
                        onPointerMove={handlePointerMove}
                    >
                        {movies.map((movie, idx) => (
                            <div
                                key={`${rowId || title}-${movie.id || movie.slug || movie.title}`}
                                className={`${cardWidthClass} flex-shrink-0 snap-start`}
                            >
                                <MovieCard
                                    movie={movie}
                                    isDragging={isDragging}
                                    aspectRatio={cardAspect}
                                    priority={idx < 6}
                                />
                            </div>
                        ))}
                    </div>

                    <div className="hidden lg:block absolute right-0 top-0 bottom-4 z-10 w-10 opacity-0 group-hover:opacity-100 transition-opacity duration-250 pointer-events-none scroll-fade-right" />
                    <button
                        type="button"
                        onClick={() => scroll('right')}
                        className="hidden lg:flex absolute right-2 top-[38%] -translate-y-1/2 z-20 w-11 h-11 rounded-full liquid-glass items-center justify-center opacity-0 group-hover:opacity-100 text-[var(--text-primary)] hover:text-[var(--accent)] transition-all"
                        aria-label="Scroll right"
                    >
                        <ChevronRight size={22} />
                    </button>
                </div>
            ) : (
                <div className={`grid ${gridColsClass} gap-3 sm:gap-4`}>
                    {movies.map((movie, idx) => (
                        <MovieCard key={`${rowId || title}-${movie.id || movie.slug || movie.title}`} movie={movie} aspectRatio={cardAspect} priority={idx < 6} />
                    ))}
                </div>
            )}
        </section>
    );
};

export default MovieRow;
