import { useState, useEffect, useMemo } from 'react';
import { Link } from 'react-router-dom';
import { Play, Plus, Check, Info } from 'lucide-react';
import type { Movie } from '../types';
import { useMyList } from '../hooks/useMyList';
import { useLang } from '../context/LanguageContext';
import {
    getProxiedImageUrl,
    prefetchMovieDetail,
    prefetchWatchMovie,
    seedMoviePreview,
} from '../services/cache';

interface HeroProps {
    movies: Movie[];
}

export const Hero = ({ movies }: HeroProps) => {
    const [index, setIndex] = useState(0);
    const [isFocused, setIsFocused] = useState(false);
    const { addToList, removeFromList, isSaved } = useMyList();
    const { t, lang } = useLang();
    const isVi = lang === 'vi';

    useEffect(() => {
        if (movies.length <= 1 || isFocused) return;
        const reduced = typeof window !== 'undefined' && window.matchMedia?.('(prefers-reduced-motion: reduce)').matches;
        if (reduced) return;
        const interval = setInterval(() => {
            setIndex((prev) => (prev + 1) % movies.length);
        }, 8000);
        return () => clearInterval(interval);
    }, [movies, isFocused]);

    const getProxyUrl = (url: string | undefined, width: number) => {
        return getProxiedImageUrl(url, width);
    };

    const preloadImages = useMemo(() => {
        if (!movies || movies.length === 0) return [];
        return movies
            .slice(index + 1, index + 3)
            .map(m => getProxiedImageUrl(m.backdrop || m.thumbnail, 1280))
            .filter(Boolean);
    }, [movies, index]);

    // Warm the active Hero slide's detail + watch route/player chunks in the background
    useEffect(() => {
        const activeMovie = movies[index];
        if (!activeMovie?.slug) return;
        seedMoviePreview(activeMovie);
        const timer = setTimeout(() => {
            prefetchMovieDetail(activeMovie.slug, activeMovie);
            prefetchWatchMovie(activeMovie.slug, activeMovie, 1);
        }, 450);
        return () => clearTimeout(timer);
    }, [movies, index]);

    useEffect(() => {
        const links: HTMLLinkElement[] = [];
        preloadImages.forEach(src => {
            if (!src) return;
            const link = document.createElement('link');
            link.rel = 'prefetch';
            link.as = 'image';
            link.href = src;
            document.head.appendChild(link);
            links.push(link);
        });
        return () => links.forEach(link => link.remove());
    }, [preloadImages]);

    if (!movies || movies.length === 0) return null;

    const movie = movies[index];
    const saved = isSaved(movie.id);
    const backdropUrl = getProxyUrl(movie.backdrop || movie.thumbnail, 1280);

    const toggleList = () => {
        if (saved) removeFromList(movie.id);
        else addToList(movie);
    };

    return (
        <section
            aria-label={isVi ? 'Phim nổi bật' : 'Featured Cinema'}
            onMouseEnter={() => setIsFocused(true)}
            onMouseLeave={() => setIsFocused(false)}
            className="relative w-full h-[64vh] sm:h-[70vh] lg:h-[78vh] min-h-[460px] max-h-[820px] overflow-hidden bg-[#0B0C10]"
        >
            {/* Full-bleed Cinema Artwork */}
            <div className="absolute inset-0">
                <img
                    key={`bg-${movie.id}`}
                    src={backdropUrl}
                    alt={movie.title}
                    fetchPriority="high"
                    decoding="async"
                    className="w-full h-full object-cover object-top sm:object-center transition-opacity duration-700"
                    onError={(e) => {
                        if (movie.thumbnail && e.currentTarget.src !== getProxyUrl(movie.thumbnail, 1280)) {
                            e.currentTarget.src = getProxyUrl(movie.thumbnail, 1280);
                        }
                    }}
                />

                {/* Top gradient for translucent Liquid Glass toolbar legibility */}
                <div className="absolute top-0 left-0 right-0 h-28 bg-gradient-to-b from-black/80 via-black/35 to-transparent pointer-events-none" />

                {/* Leading & bottom dark cinema scrim for guaranteed >7:1 white text contrast */}
                <div className="absolute inset-0 bg-gradient-to-r from-black/88 via-black/50 to-transparent pointer-events-none" />
                <div className="absolute bottom-0 left-0 right-0 h-56 bg-gradient-to-t from-black/85 via-black/45 to-transparent pointer-events-none" />

                {/* Bottom edge transition into page canvas */}
                <div className="absolute bottom-0 left-0 right-0 h-16 bg-gradient-to-t from-[var(--bg-primary)] to-transparent pointer-events-none" />
            </div>

            {/* Foreground Content */}
            <div className="relative z-10 h-full flex items-end pb-12 sm:pb-14 lg:pb-16 px-4 sm:px-8 lg:px-12">
                <div className="max-w-2xl space-y-3 sm:space-y-4">
                    {/* Metadata */}
                    <div className="flex flex-wrap items-center gap-2.5 text-xs sm:text-sm text-[var(--text-on-image-dim)] font-medium tabular-nums">
                        <span className="text-[#F5C451] font-bold">
                            {movie.rating ? `★ ${movie.rating}` : '98% Match'}
                        </span>
                        <span aria-hidden="true" className="opacity-50">·</span>
                        <span>{movie.year || '2026'}</span>
                        {movie.quality && (
                            <>
                                <span aria-hidden="true" className="opacity-50">·</span>
                                <span className="px-2 py-0.5 rounded-md bg-white/15 text-[var(--text-on-image)] text-[11px] font-semibold uppercase tracking-wider">
                                    {movie.quality}
                                </span>
                            </>
                        )}
                    </div>

                    {/* Title */}
                    <h1 className="text-3xl sm:text-5xl lg:text-[54px] font-bold text-[var(--text-on-image)] leading-[1.1] tracking-tight line-clamp-2 drop-shadow-sm">
                        {movie.title}
                    </h1>

                    {/* Synopsis */}
                    {movie.description && (
                        <p
                            className="hidden sm:block text-[var(--text-on-image-dim)] text-sm sm:text-[15px] leading-relaxed line-clamp-2 max-w-xl"
                            dangerouslySetInnerHTML={{ __html: movie.description }}
                        />
                    )}

                    {/* Action Row: Single prominent CTA + dark Clear Liquid Glass secondaries over cinema art */}
                    <div className="flex flex-wrap items-center gap-3 pt-1">
                        <Link
                            to={`/watch/${movie.slug}`}
                            state={{ movie }}
                            tabIndex={0}
                            onPointerEnter={() => prefetchWatchMovie(movie.slug, movie, 1)}
                            onPointerDown={() => { seedMoviePreview(movie); prefetchWatchMovie(movie.slug, movie, 1); }}
                            onFocus={() => setIsFocused(true)}
                            onBlur={() => setIsFocused(false)}
                            className="min-h-[44px] inline-flex items-center gap-2 px-6 py-2.5 rounded-full bg-[var(--accent)] hover:bg-[var(--accent-hover)] text-[var(--accent-contrast)] font-semibold text-sm shadow-lg transition-colors active:scale-95"
                        >
                            <Play className="w-4 h-4 fill-current" />
                            <span>{isVi ? 'Xem ngay' : 'Play Now'}</span>
                        </Link>

                        <button
                            type="button"
                            onClick={toggleList}
                            tabIndex={0}
                            onFocus={() => setIsFocused(true)}
                            onBlur={() => setIsFocused(false)}
                            className="min-h-[44px] inline-flex items-center gap-2 px-4 py-2.5 rounded-full bg-black/50 hover:bg-black/70 backdrop-blur-md border border-white/20 text-white text-sm font-medium transition-colors active:scale-95"
                        >
                            {saved ? <Check className="w-4 h-4 text-[#F5C451]" /> : <Plus className="w-4 h-4" />}
                            <span>{saved ? t.inList : t.myList}</span>
                        </button>

                        <Link
                            to={`/phim/${movie.slug}`}
                            state={{ movie }}
                            tabIndex={0}
                            onPointerEnter={() => prefetchMovieDetail(movie.slug, movie)}
                            onPointerDown={() => { seedMoviePreview(movie); prefetchMovieDetail(movie.slug, movie); }}
                            onFocus={() => setIsFocused(true)}
                            onBlur={() => setIsFocused(false)}
                            className="min-h-[44px] inline-flex items-center gap-1.5 px-4 py-2.5 rounded-full bg-black/50 hover:bg-black/70 backdrop-blur-md border border-white/20 text-white text-sm font-medium transition-colors active:scale-95"
                            aria-label={`${isVi ? 'Chi tiết' : 'Details'}: ${movie.title}`}
                        >
                            <Info className="w-4 h-4" />
                            <span className="hidden sm:inline">{isVi ? 'Chi tiết' : 'Details'}</span>
                        </Link>
                    </div>
                </div>
            </div>

            {/* Carousel Indicators */}
            {movies.length > 1 && (
                <div className="absolute bottom-5 right-4 sm:right-8 lg:right-12 flex items-center gap-1.5 z-20">
                    {movies.map((_, i) => (
                        <button
                            key={i}
                            type="button"
                            tabIndex={0}
                            onClick={() => setIndex(i)}
                            onFocus={() => { setIndex(i); setIsFocused(true); }}
                            onBlur={() => setIsFocused(false)}
                            className="min-h-[28px] px-1 flex items-center justify-center"
                            aria-label={`Slide ${i + 1}`}
                        >
                            <span
                                className={`block rounded-full h-1.5 transition-all duration-300 ${
                                    i === index
                                        ? 'w-7 bg-[var(--accent)]'
                                        : 'w-2 bg-white/40 hover:bg-white/70'
                                }`}
                            />
                        </button>
                    ))}
                </div>
            )}
        </section>
    );
};
