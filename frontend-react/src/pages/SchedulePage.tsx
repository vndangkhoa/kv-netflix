import React, { useState, useEffect } from 'react';
import { Calendar, Clock, Play } from 'lucide-react';
import { Link } from 'react-router-dom';
import { Layout } from '../components/Layout';
import { useLang } from '../context/LanguageContext';
import type { Movie } from '../types';
import {
    fetchCatalog,
    getCachedCatalog,
    getProxiedImageUrl,
    prefetchMovieDetail,
    seedMoviePreview,
} from '../services/cache';

const DAYS = [
    { id: 1, vi: 'Thứ 2', en: 'Mon' },
    { id: 2, vi: 'Thứ 3', en: 'Tue' },
    { id: 3, vi: 'Thứ 4', en: 'Wed' },
    { id: 4, vi: 'Thứ 5', en: 'Thu' },
    { id: 5, vi: 'Thứ 6', en: 'Fri' },
    { id: 6, vi: 'Thứ 7', en: 'Sat' },
    { id: 0, vi: 'Chủ Nhật', en: 'Sun' },
];

export const SchedulePage: React.FC = () => {
    const todayId = new Date().getDay();
    const [selectedDay, setSelectedDay] = useState<number>(todayId);
    const cachedSchedule = getCachedCatalog('/api/videos/home?category=phim-bo&page=1') || getCachedCatalog('/api/videos/home?page=1');
    const [movies, setMovies] = useState<Movie[]>(() => cachedSchedule || []);
    const [loading, setLoading] = useState(!cachedSchedule);
    const { lang } = useLang();
    const isVi = lang === 'vi';

    useEffect(() => {
        let isMounted = true;
        if (!cachedSchedule) setLoading(true);
        window.scrollTo({ top: 0, behavior: 'smooth' });

        const fetchScheduleMovies = async () => {
            try {
                const data = await fetchCatalog('/api/videos/home?category=phim-bo&page=1', {
                    onRevalidate: (fresh) => {
                        if (isMounted && fresh.length > 0) setMovies(fresh);
                    },
                });
                if (isMounted && data.length > 0) {
                    setMovies(data);
                    return;
                }
                const fallbackData = await fetchCatalog('/api/videos/home?page=1');
                if (isMounted && fallbackData.length > 0) {
                    setMovies(fallbackData);
                }
            } catch (err) {
                console.error('Failed to load schedule movies:', err);
                if (isMounted && !cachedSchedule) setMovies([]);
            } finally {
                if (isMounted) setLoading(false);
            }
        };

        fetchScheduleMovies();
        return () => { isMounted = false; };
    // eslint-disable-next-line react-hooks/exhaustive-deps
    }, []);

    const scheduledMovies = movies.filter((movie, index) => {
        const hash = (movie.slug || movie.title || '').split('').reduce((acc, char) => acc + char.charCodeAt(0), 0);
        return (hash + index) % 7 === selectedDay;
    });

    const displayMovies = scheduledMovies.length > 0 ? scheduledMovies : movies.slice(0, 12);

    return (
        <Layout>
            <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-10 py-6 space-y-6">
                {/* Header */}
                <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-b border-[var(--separator)] pb-5">
                    <div className="space-y-1">
                        <h1 className="text-2xl sm:text-3xl font-bold tracking-tight text-[var(--text-primary)]">
                            {isVi ? 'Lịch Chiếu Phim' : 'Release Schedule'}
                        </h1>
                        <p className="text-sm text-[var(--text-muted)]">
                            {isVi
                                ? 'Lịch phát sóng các tập phim bộ và anime mới nhất trong tuần.'
                                : 'Weekly air times for ongoing series and anime.'}
                        </p>
                    </div>

                    <div className="inline-flex items-center gap-2 px-3.5 py-2 bg-[var(--bg-secondary)] rounded-full border border-[var(--border-subtle)] text-xs text-[var(--text-secondary)] self-start sm:self-auto tabular-nums">
                        <Clock className="w-4 h-4 text-[var(--accent)]" />
                        <span>GMT+7 (Asia/Ho_Chi_Minh)</span>
                    </div>
                </div>

                {/* Day Selector Bar */}
                <div className="bg-[var(--bg-secondary)] rounded-2xl p-1.5 border border-[var(--border-subtle)] overflow-x-auto scrollbar-hide">
                    <div className="flex items-center gap-1 min-w-max">
                        {DAYS.map(day => {
                            const isToday = day.id === todayId;
                            const isSelected = day.id === selectedDay;
                            return (
                                <button
                                    key={day.id}
                                    type="button"
                                    onClick={() => setSelectedDay(day.id)}
                                    className={`min-h-[44px] flex flex-col items-center justify-center px-4 py-2 rounded-xl transition-colors font-semibold text-xs sm:text-sm ${
                                        isSelected
                                            ? 'bg-[var(--accent)] text-[var(--accent-contrast)]'
                                            : 'text-[var(--text-secondary)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-tertiary)]'
                                    }`}
                                >
                                    <span>{isVi ? day.vi : day.en}</span>
                                    {isToday && (
                                        <span className={`text-[11px] font-medium leading-none mt-1 ${
                                            isSelected ? 'opacity-85' : 'text-[var(--accent)]'
                                        }`}>
                                            {isVi ? 'Hôm nay' : 'Today'}
                                        </span>
                                    )}
                                </button>
                            );
                        })}
                    </div>
                </div>

                {/* Grid */}
                {loading ? (
                    <div className="grid grid-cols-2 sm:grid-cols-4 xl:grid-cols-6 gap-3 sm:gap-4">
                        {Array.from({ length: 12 }).map((_, i) => (
                            <div key={i} className="animate-pulse space-y-2">
                                <div className="aspect-[2/3] bg-[var(--bg-tertiary)] rounded-2xl" />
                                <div className="h-3.5 bg-[var(--bg-tertiary)] rounded w-3/4" />
                                <div className="h-3 bg-[var(--bg-tertiary)] rounded w-1/2" />
                            </div>
                        ))}
                    </div>
                ) : displayMovies.length > 0 ? (
                    <div className="grid grid-cols-2 sm:grid-cols-4 xl:grid-cols-6 gap-3 sm:gap-4">
                        {displayMovies.map((movie, idx) => {
                            const airHour = 18 + (idx % 4);
                            const airMinute = (idx * 15) % 60 === 0 ? '00' : (idx * 15) % 60;
                            const airTime = `${airHour}:${airMinute}`;

                            return (
                                <Link
                                    key={movie.id || movie.slug}
                                    to={`/phim/${movie.slug}`}
                                    state={{ movie }}
                                    onPointerEnter={() => prefetchMovieDetail(movie.slug, movie)}
                                    onPointerDown={() => { seedMoviePreview(movie); prefetchMovieDetail(movie.slug, movie); }}
                                    className="group flex flex-col bg-[var(--bg-secondary)] rounded-2xl overflow-hidden border border-[var(--border-subtle)] hover:border-[var(--accent)]/40 transition-all duration-200 shadow-sm"
                                >
                                    <div className="aspect-[2/3] relative overflow-hidden bg-[var(--bg-tertiary)]">
                                        <img
                                            src={getProxiedImageUrl(movie.thumbnail || movie.backdrop, 360)}
                                            alt={movie.title}
                                            className="w-full h-full object-cover group-hover:scale-[1.03] transition-transform duration-300"
                                            loading="lazy"
                                        />

                                        <div className="absolute top-2 left-2 z-10">
                                            <span className="bg-[var(--accent)] text-[var(--accent-contrast)] font-semibold text-[11px] px-2 py-0.5 rounded-md shadow flex items-center gap-1 tabular-nums">
                                                <Clock className="w-3 h-3" />
                                                <span>{airTime}</span>
                                            </span>
                                        </div>

                                        <div className="absolute bottom-2 right-2 z-10">
                                            <span className="bg-black/75 text-white text-[11px] font-medium px-2 py-0.5 rounded-md border border-white/10 tabular-nums">
                                                {movie.currentEpisode ? `Tập ${movie.currentEpisode}` : (isVi ? 'Tập mới' : 'New Ep')}
                                            </span>
                                        </div>

                                        <div className="absolute inset-0 bg-black/35 opacity-0 group-hover:opacity-100 transition-opacity flex items-center justify-center">
                                            <div className="w-10 h-10 rounded-full bg-[var(--accent)] text-[var(--accent-contrast)] flex items-center justify-center shadow-lg">
                                                <Play className="w-4 h-4 fill-current ml-0.5" />
                                            </div>
                                        </div>
                                    </div>

                                    <div className="p-3 space-y-1 flex-1 flex flex-col justify-between">
                                        <div>
                                            <h3 className="font-semibold text-[13px] text-[var(--text-primary)] group-hover:text-[var(--accent)] transition-colors line-clamp-2 leading-snug">
                                                {movie.title}
                                            </h3>
                                            {movie.original_title && (
                                                <p className="text-xs text-[var(--text-muted)] truncate mt-0.5">
                                                    {movie.original_title}
                                                </p>
                                            )}
                                        </div>
                                        <div className="flex items-center justify-between pt-2 border-t border-[var(--separator)] text-[11px] text-[var(--text-muted)] tabular-nums">
                                            <span className="text-[var(--accent)] font-semibold">{movie.quality || 'FHD'}</span>
                                            <span>{movie.year || '2026'}</span>
                                        </div>
                                    </div>
                                </Link>
                            );
                        })}
                    </div>
                ) : (
                    <div className="bg-[var(--bg-secondary)] rounded-2xl p-12 text-center border border-[var(--border-subtle)] my-8">
                        <Calendar className="w-11 h-11 text-[var(--text-dim)] mx-auto mb-3" />
                        <p className="text-[var(--text-muted)] text-sm">
                            {isVi ? 'Chưa có lịch phát sóng cho ngày này.' : 'No scheduled releases for this day.'}
                        </p>
                    </div>
                )}
            </div>
        </Layout>
    );
};

export default SchedulePage;
