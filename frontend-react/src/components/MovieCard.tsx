import { useState, useEffect, useRef, useCallback } from 'react';
import { Link } from 'react-router-dom';
import { Play, Image as ImageIcon } from 'lucide-react';
import type { Movie } from '../types';
import {
    cleanMediaUrl,
    getProxiedImageUrl,
    prefetchMovieDetail,
    prefetchWatchMovie,
    seedMoviePreview,
} from '../services/cache';

const loadedImageCache = new Set<string>();

interface MovieCardProps {
    movie: Movie;
    className?: string;
    isDragging?: boolean;
    aspectRatio?: 'poster' | 'landscape';
    rank?: number;
    linkTo?: 'detail' | 'watch';
    priority?: boolean;
}

export const MovieCard = ({ movie, className = '', isDragging = false, aspectRatio = 'poster', rank, linkTo = 'detail', priority = false }: MovieCardProps) => {
    const hoverTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);

    const triggerPrefetch = useCallback(() => {
        if (!movie?.slug) return;
        if (linkTo === 'watch') {
            prefetchWatchMovie(movie.slug, movie, movie.currentEpisode || 1);
        } else {
            prefetchMovieDetail(movie.slug, movie);
        }
    }, [linkTo, movie]);

    const handlePointerEnter = useCallback(() => {
        if (hoverTimerRef.current) clearTimeout(hoverTimerRef.current);
        hoverTimerRef.current = setTimeout(() => {
            triggerPrefetch();
        }, 65);
    }, [triggerPrefetch]);

    const handlePointerLeave = useCallback(() => {
        if (hoverTimerRef.current) {
            clearTimeout(hoverTimerRef.current);
            hoverTimerRef.current = null;
        }
    }, []);

    useEffect(() => {
        return () => {
            if (hoverTimerRef.current) clearTimeout(hoverTimerRef.current);
        };
    }, []);

    const imageWidth = aspectRatio === 'landscape' ? 640 : 360;
    const primaryRaw = cleanMediaUrl(aspectRatio === 'landscape' ? (movie.backdrop || movie.thumbnail) : (movie.thumbnail || movie.backdrop));
    const secondaryRaw = cleanMediaUrl(aspectRatio === 'landscape' ? movie.thumbnail : movie.backdrop);

    const candidates: string[] = [];
    if (primaryRaw) {
        candidates.push(getProxiedImageUrl(primaryRaw, imageWidth));
        candidates.push(primaryRaw);
    }
    if (secondaryRaw && secondaryRaw !== primaryRaw) {
        candidates.push(getProxiedImageUrl(secondaryRaw, imageWidth));
        candidates.push(secondaryRaw);
    }

    const [candidateIndex, setCandidateIndex] = useState(0);
    const [imgLoaded, setImgLoaded] = useState(() => {
        return candidates.length > 0 && loadedImageCache.has(candidates[0]);
    });
    const [imgError, setImgError] = useState(false);

    const currentCandidate = candidates[candidateIndex] || '';

    /* eslint-disable react-hooks/set-state-in-effect */
    useEffect(() => {
        setCandidateIndex(0);
        setImgError(candidates.length === 0);
        if (candidates[0] && loadedImageCache.has(candidates[0])) {
            setImgLoaded(true);
        } else {
            setImgLoaded(false);
        }
    }, [primaryRaw, secondaryRaw]);
    /* eslint-enable react-hooks/set-state-in-effect */

    const handleImgLoad = () => {
        if (currentCandidate) loadedImageCache.add(currentCandidate);
        setImgLoaded(true);
    };

    const handleImgError = () => {
        if (candidateIndex + 1 < candidates.length) {
            setCandidateIndex(i => i + 1);
        } else {
            setImgError(true);
        }
    };

    const progressPercent = movie.watchedTimestamp && movie.duration
        ? (movie.watchedTimestamp / movie.duration) * 100
        : 0;

    const formatTime = (seconds: number) => {
        const h = Math.floor(seconds / 3600);
        const m = Math.floor((seconds % 3600) / 60);
        const s = Math.floor(seconds % 60);
        if (h > 0) return `${h}:${m.toString().padStart(2, '0')}:${s.toString().padStart(2, '0')}`;
        return `${m}:${s.toString().padStart(2, '0')}`;
    };

    const remainingTime = movie.watchedTimestamp && movie.duration
        ? movie.duration - movie.watchedTimestamp
        : 0;

    const aspectClass = aspectRatio === 'landscape' ? 'aspect-video' : 'aspect-[2/3]';
    const targetUrl = linkTo === 'watch' ? `/watch/${movie.slug}` : `/phim/${movie.slug}`;

    const getBadgeLabel = () => {
        if (movie.lang) {
            const l = movie.lang.toLowerCase();
            if (l.includes('lồng tiếng')) return 'L.Tiếng';
            if (l.includes('thuyết minh')) return 'T.Minh';
            if (l.includes('vietsub') || l.includes('phụ đề')) return 'P.Đề';
            return movie.lang;
        }
        return 'P.Đề';
    };

    return (
        <div className={`group/card relative flex flex-col h-full ${className}`}>
            <Link
                to={targetUrl}
                state={{ movie }}
                tabIndex={0}
                onPointerEnter={handlePointerEnter}
                onPointerLeave={handlePointerLeave}
                onPointerDown={() => { seedMoviePreview(movie); triggerPrefetch(); }}
                onTouchStart={() => { seedMoviePreview(movie); triggerPrefetch(); }}
                onFocus={(e) => {
                    seedMoviePreview(movie);
                    triggerPrefetch();
                    e.currentTarget.scrollIntoView?.({ behavior: 'smooth', block: 'nearest', inline: 'center' });
                }}
                className={`block relative ${aspectClass} rounded-2xl overflow-hidden bg-[var(--bg-secondary)] border border-[var(--border-subtle)] shadow-sm group-hover/card:shadow-lg transition-all duration-300 tv-card-focus ${isDragging ? 'pointer-events-none' : ''}`}
                draggable={false}
            >
                {!imgError ? (
                    <>
                        {!imgLoaded && (
                            <div className="absolute inset-0 bg-[var(--bg-tertiary)] animate-pulse flex items-center justify-center">
                                <ImageIcon className="w-8 h-8 text-[var(--text-dim)] opacity-30" />
                            </div>
                        )}
                        {currentCandidate && (
                            <img
                                src={currentCandidate}
                                alt={movie.title}
                                loading={priority ? 'eager' : 'lazy'}
                                fetchPriority={priority ? 'high' : undefined}
                                decoding="async"
                                referrerPolicy="no-referrer"
                                onLoad={handleImgLoad}
                                onError={handleImgError}
                                className={`w-full h-full object-cover transition-transform duration-500 group-hover/card:scale-[1.03] group-focus-within/card:scale-[1.03] ${imgLoaded ? 'opacity-100' : 'opacity-0'}`}
                                draggable={false}
                            />
                        )}
                    </>
                ) : (
                    <div className="w-full h-full flex flex-col items-center justify-center bg-[var(--bg-elevated)] text-[var(--text-muted)] p-4 text-center">
                        <ImageIcon className="w-8 h-8 mb-2 opacity-50" />
                        <span className="text-xs font-medium leading-tight">{movie.title}</span>
                    </div>
                )}

                {/* Rank number */}
                {rank !== undefined && (
                    <div
                        className="absolute top-1.5 right-2.5 z-10 pointer-events-none text-white text-3xl sm:text-4xl font-bold leading-none tabular-nums"
                        style={{ textShadow: '0 2px 6px rgba(0,0,0,0.75)' }}
                    >
                        {rank}
                    </div>
                )}

                {/* Hover Play Overlay */}
                <div className="absolute inset-0 bg-gradient-to-t from-black/75 via-black/15 to-transparent opacity-0 group-hover/card:opacity-100 group-focus-within/card:opacity-100 transition-opacity duration-250 flex items-center justify-center pointer-events-none">
                    <div className="w-11 h-11 rounded-full bg-[var(--accent)] text-[var(--accent-contrast)] flex items-center justify-center shadow-lg">
                        <Play className="w-5 h-5 fill-current ml-0.5" />
                    </div>
                </div>

                {/* Top-left episode / remaining time */}
                {(movie.currentEpisode || (movie.watchedTimestamp && movie.duration && remainingTime > 0)) && (
                    <div className="absolute top-2 left-2 flex flex-col gap-1 z-10 pointer-events-none">
                        {movie.currentEpisode && (
                            <span className="bg-[var(--accent)] text-[var(--accent-contrast)] px-2 py-0.5 rounded-md text-[11px] font-semibold shadow-sm tabular-nums">
                                Tập {movie.currentEpisode}
                            </span>
                        )}
                        {movie.watchedTimestamp && movie.duration && remainingTime > 0 && (
                            <span className="bg-black/75 px-2 py-0.5 rounded-md text-[11px] font-medium text-white tabular-nums">
                                {formatTime(remainingTime)} left
                            </span>
                        )}
                    </div>
                )}

                {/* Bottom-right subtle translation badge */}
                <div className="absolute bottom-2 right-2 z-10 pointer-events-none">
                    <span className="inline-block bg-black/70 px-2 py-0.5 rounded-md text-[11px] font-medium text-white/95 border border-white/10">
                        {getBadgeLabel()}
                    </span>
                </div>

                {/* Playback Progress Bar */}
                {progressPercent > 0 && (
                    <div className="absolute bottom-0 left-0 right-0 h-1 bg-white/25">
                        <div
                            className="h-full bg-[var(--accent)] transition-all duration-300"
                            style={{ width: `${Math.min(progressPercent, 100)}%` }}
                        />
                    </div>
                )}
            </Link>

            {/* Title & Subtitle */}
            <div className="mt-2 text-left px-0.5 space-y-0.5">
                <Link
                    to={targetUrl}
                    state={{ movie }}
                    onPointerEnter={handlePointerEnter}
                    onPointerLeave={handlePointerLeave}
                    onPointerDown={() => { seedMoviePreview(movie); triggerPrefetch(); }}
                    className="block font-semibold text-[var(--text-primary)] text-[13px] sm:text-sm leading-snug line-clamp-1 group-hover/card:text-[var(--accent)] transition-colors"
                    title={movie.title}
                >
                    {movie.title}
                </Link>
                <p className="text-xs text-[var(--text-muted)] line-clamp-1 tabular-nums">
                    {movie.original_title || movie.year || (movie.rating ? `★ ${movie.rating}` : '')}
                </p>
            </div>
        </div>
    );
};
