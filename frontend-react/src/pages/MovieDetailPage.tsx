import React, { useState, useEffect, useMemo } from 'react';
import { useParams, Link, useNavigate, useLocation } from 'react-router-dom';
import { Play, Heart, Check, Share2, MessageSquare, Star } from 'lucide-react';
import { Layout } from '../components/Layout';
import { MovieCard } from '../components/MovieCard';
import { useMyList } from '../hooks/useMyList';
import { useLang } from '../context/LanguageContext';
import type { MovieDetail, Episode, Movie } from '../types';
import {
    fetchCatalog,
    fetchMovieDetail,
    getCachedCatalog,
    getCachedMovieDetail,
    getMoviePreview,
    getProxiedImageUrl,
    prefetchWatchMovie,
    seedMoviePreview,
} from '../services/cache';

export const MovieDetailPage: React.FC = () => {
    const { slug } = useParams<{ slug: string }>();
    const navigate = useNavigate();
    const location = useLocation();
    const { addToList, removeFromList, isSaved } = useMyList();
    const { lang } = useLang();
    const isVi = lang === 'vi';

    const routeStateMovie = (location.state as { movie?: Movie } | null)?.movie;
    const previewMovie = routeStateMovie || (slug ? getMoviePreview(slug) : null);

    const [movie, setMovie] = useState<MovieDetail | null>(() => (slug ? getCachedMovieDetail(slug) : null));
    const [loading, setLoading] = useState(() => !(slug && (getCachedMovieDetail(slug) || previewMovie)));
    const [activeTab, setActiveTab] = useState<'episodes' | 'gallery' | 'cast' | 'recommended'>('episodes');
    const [selectedSeason, setSelectedSeason] = useState('Phần 1');
    const [audioMode, setAudioMode] = useState<'vietsub' | 'longtieng'>('vietsub');
    const [isCompact, setIsCompact] = useState(false);
    const [commentText, setCommentText] = useState('');
    const [isSpoiler, setIsSpoiler] = useState(false);
    const [comments, setComments] = useState<{ id: string; text: string; spoiler: boolean }[]>([]);
    const [recommended, setRecommended] = useState<Movie[]>(() => {
        const cachedHome = getCachedCatalog('/api/videos/home?page=1');
        return cachedHome ? cachedHome.slice(0, 12) : [];
    });
    const [copied, setCopied] = useState(false);

    useEffect(() => {
        if (!slug) return;
        let cancelled = false;
        window.scrollTo({ top: 0, behavior: 'smooth' });

        if (routeStateMovie) {
            seedMoviePreview(routeStateMovie);
        }

        const cachedDetail = getCachedMovieDetail(slug);
        if (cachedDetail) {
            setMovie(cachedDetail);
            setLoading(false);
        } else {
            setMovie(null);
            if (!previewMovie) setLoading(true);
        }

        const loadMovie = async () => {
            try {
                const data = await fetchMovieDetail(slug, {
                    onRevalidate: (fresh) => {
                        if (!cancelled) setMovie(fresh);
                    },
                });
                if (!cancelled) setMovie(data);
            } catch (err) {
                console.error('Failed to load movie details:', err);
            } finally {
                if (!cancelled) setLoading(false);
            }
        };

        const loadRecommended = async () => {
            try {
                const data = await fetchCatalog('/api/videos/home?page=1');
                if (!cancelled && Array.isArray(data)) {
                    setRecommended(data.slice(0, 12));
                }
            } catch { /* ignore */ }
        };

        loadMovie();
        loadRecommended();
        return () => { cancelled = true; };
    // eslint-disable-next-line react-hooks/exhaustive-deps
    }, [slug]);

    const rawEpisodes: Episode[] = useMemo(() => movie?.episodes || [], [movie?.episodes]);

    const isEpisodeDubbed = (ep: Episode) => {
        const s = `${ep.serverName || ''} ${ep.server_name || ''} ${ep.title || ''}`.toLowerCase();
        return /lồng\s*tiếng|long\s*tieng|thuyết\s*minh|thuyet\s*minh|dub/i.test(s);
    };

    const hasDubbed = useMemo(() => rawEpisodes.some(isEpisodeDubbed), [rawEpisodes]);
    const hasVietsub = useMemo(() => rawEpisodes.some(ep => !isEpisodeDubbed(ep)), [rawEpisodes]);

    useEffect(() => {
        if (hasDubbed && !hasVietsub) {
            setAudioMode('longtieng');
        } else {
            setAudioMode('vietsub');
        }
    }, [hasDubbed, hasVietsub]);

    const uniqueEpisodes = useMemo(() => {
        const uniqueMap = new Map<number, Episode>();
        for (const ep of rawEpisodes) {
            if (!uniqueMap.has(ep.number)) {
                uniqueMap.set(ep.number, ep);
            }
        }
        return Array.from(uniqueMap.values()).sort((a, b) => a.number - b.number);
    }, [rawEpisodes]);

    const displayedEpisodes = useMemo(() => {
        if (rawEpisodes.length === 0) return [];

        let filtered = rawEpisodes;
        if (hasDubbed && hasVietsub) {
            filtered = audioMode === 'longtieng'
                ? rawEpisodes.filter(isEpisodeDubbed)
                : rawEpisodes.filter(ep => !isEpisodeDubbed(ep));
        } else if (hasDubbed && !hasVietsub) {
            filtered = rawEpisodes.filter(isEpisodeDubbed);
        } else if (hasVietsub && !hasDubbed) {
            filtered = rawEpisodes.filter(ep => !isEpisodeDubbed(ep));
        }

        const uniqueMap = new Map<number, Episode>();
        for (const ep of filtered) {
            if (!uniqueMap.has(ep.number)) {
                uniqueMap.set(ep.number, ep);
            }
        }
        return Array.from(uniqueMap.values()).sort((a, b) => a.number - b.number);
    }, [rawEpisodes, audioMode, hasDubbed, hasVietsub]);

    const activeMovie: MovieDetail | null = movie || (previewMovie ? {
        ...previewMovie,
        description: previewMovie.description || '',
        episodes: [],
    } : null);
    const isHydratingEpisodes = !movie && !!activeMovie;

    const saved = activeMovie ? isSaved(activeMovie.id) : false;
    const firstEp = displayedEpisodes.length > 0
        ? displayedEpisodes[0].number
        : (uniqueEpisodes.length > 0 ? uniqueEpisodes[0].number : 1);
    const rawBackdrop = activeMovie ? (activeMovie.backdrop || activeMovie.thumbnail || '') : '';
    const rawPoster = activeMovie ? (activeMovie.thumbnail || activeMovie.backdrop || '') : '';
    const backdropUrl = getProxiedImageUrl(rawBackdrop, 1280);
    const posterUrl = getProxiedImageUrl(rawPoster, 360);

    // Pre-warm player bundle + first episode manifest/stream once full detail arrives
    useEffect(() => {
        if (!movie || !slug) return;
        const timer = setTimeout(() => {
            prefetchWatchMovie(slug, movie, firstEp);
        }, 120);
        return () => clearTimeout(timer);
    }, [movie, slug, firstEp]);

    const handleToggleSave = () => {
        if (!activeMovie) return;
        if (saved) removeFromList(activeMovie.id);
        else addToList(activeMovie);
    };

    const handleShare = () => {
        if (!activeMovie) return;
        if (navigator.share) {
            navigator.share({
                title: activeMovie.title,
                url: window.location.href,
            }).catch(() => {});
        } else {
            navigator.clipboard?.writeText(window.location.href);
            setCopied(true);
            setTimeout(() => setCopied(false), 2000);
        }
    };

    const genreList = activeMovie?.genre
        ? activeMovie.genre.split(',').map(g => g.trim()).filter(Boolean)
        : ['Chính kịch', 'Tình Cảm'];

    if (loading && !activeMovie) {
        return (
            <Layout fullBleedHero>
                <div className="min-h-screen flex items-center justify-center bg-[var(--bg-primary)]">
                    <div className="w-10 h-10 border-4 border-[var(--accent)] border-t-transparent rounded-full animate-spin" />
                </div>
            </Layout>
        );
    }

    if (!activeMovie) {
        return (
            <Layout>
                <div className="min-h-[70vh] flex flex-col items-center justify-center bg-[var(--bg-primary)] text-[var(--text-primary)] px-4 text-center">
                    <h2 className="text-2xl font-bold mb-2">{isVi ? 'Không tìm thấy phim' : 'Title not found'}</h2>
                    <p className="text-sm text-[var(--text-muted)] mb-6">
                        {isVi ? 'Nội dung này có thể đã bị gỡ hoặc đường dẫn không đúng.' : 'This title may have been removed or the URL is invalid.'}
                    </p>
                    <Link
                        to="/"
                        className="min-h-[44px] inline-flex items-center px-6 py-2.5 rounded-full bg-[var(--accent)] text-[var(--accent-contrast)] font-semibold text-sm"
                    >
                        {isVi ? 'Về trang chủ' : 'Back to Home'}
                    </Link>
                </div>
            </Layout>
        );
    }

    const displayMovie = activeMovie;

    return (
        <Layout fullBleedHero>
            <div className="min-h-screen bg-[var(--bg-primary)] text-[var(--text-primary)] pb-16">
                {/* 1. Full-Bleed Atmospheric Backdrop */}
                <div className="relative w-full h-[360px] sm:h-[460px] lg:h-[540px] overflow-hidden bg-[var(--bg-secondary)]">
                    {backdropUrl && (
                        <>
                            <img
                                src={backdropUrl}
                                alt=""
                                aria-hidden="true"
                                onError={(e) => {
                                    if (rawBackdrop && e.currentTarget.src !== rawBackdrop) e.currentTarget.src = rawBackdrop;
                                }}
                                className="w-full h-full object-cover object-top sm:object-center opacity-70"
                            />
                            <div className="absolute top-0 left-0 right-0 h-28 bg-gradient-to-b from-black/75 via-black/35 to-transparent pointer-events-none" />
                            <div className="absolute bottom-0 left-0 right-0 h-60 bg-gradient-to-t from-[var(--bg-primary)] via-[var(--bg-primary)]/85 to-transparent pointer-events-none" />
                        </>
                    )}
                </div>

                {/* 2. Two-Column Foldable-Safe Split Content (Opaque Semantic Surfaces) */}
                <div className="max-w-[1440px] mx-auto px-4 sm:px-6 lg:px-10 -mt-44 sm:-mt-56 lg:-mt-64 relative z-10">
                    <div className="fold-split-grid">
                        {/* Left Column: Poster & Metadata Card (Opaque Surface) */}
                        <aside className="bg-[var(--bg-secondary)] rounded-3xl p-5 sm:p-6 border border-[var(--border-subtle)] shadow-lg space-y-5">
                            <div className="relative aspect-[2/3] w-44 sm:w-56 lg:w-full max-w-[260px] mx-auto rounded-2xl overflow-hidden shadow-xl border border-[var(--border-subtle)] bg-[var(--bg-tertiary)]">
                                <img
                                    src={posterUrl}
                                    alt={displayMovie.title}
                                    onError={(e) => {
                                        if (rawPoster && e.currentTarget.src !== rawPoster) e.currentTarget.src = rawPoster;
                                    }}
                                    className="w-full h-full object-cover"
                                />
                                {displayMovie.quality && (
                                    <span className="absolute top-2.5 left-2.5 bg-black/75 px-2 py-0.5 rounded-md text-[11px] font-semibold text-white border border-white/10">
                                        {displayMovie.quality}
                                    </span>
                                )}
                            </div>

                            <div className="text-center lg:text-left space-y-1">
                                <h1 className="text-2xl sm:text-[26px] font-bold tracking-tight text-[var(--text-primary)] leading-tight">
                                    {displayMovie.title}
                                </h1>
                                <p className="text-sm font-medium text-[var(--accent)]">
                                    {displayMovie.original_title || displayMovie.title}
                                </p>
                            </div>

                            {/* Metadata Badges */}
                            <div className="flex flex-wrap items-center justify-center lg:justify-start gap-2 text-xs font-medium tabular-nums">
                                <span className="tag-imdb">{displayMovie.rating || '7.8'}</span>
                                <span className="bg-[var(--bg-tertiary)] px-2.5 py-1 rounded-md text-[var(--text-secondary)]">
                                    {displayMovie.year || 2026}
                                </span>
                                <span className="bg-[var(--bg-tertiary)] px-2.5 py-1 rounded-md text-[var(--text-secondary)]">
                                    {selectedSeason}
                                </span>
                                {uniqueEpisodes.length > 0 && (
                                    <span className="bg-[var(--bg-tertiary)] px-2.5 py-1 rounded-md text-[var(--text-secondary)]">
                                        {uniqueEpisodes.length} {isVi ? 'tập' : 'ep'}
                                    </span>
                                )}
                            </div>

                            {/* Genres */}
                            <div className="flex flex-wrap gap-1.5 justify-center lg:justify-start">
                                {genreList.map((g, idx) => (
                                    <span
                                        key={idx}
                                        className="bg-[var(--bg-tertiary)] text-xs px-2.5 py-1 rounded-full text-[var(--text-secondary)] font-medium"
                                    >
                                        {g}
                                    </span>
                                ))}
                            </div>

                            {/* Status Pill */}
                            <div className="flex justify-center lg:justify-start">
                                <div className="inline-flex items-center gap-2 bg-emerald-500/12 border border-emerald-500/25 text-emerald-500 dark:text-emerald-400 text-xs font-semibold px-3 py-1.5 rounded-full">
                                    <span className="w-2 h-2 rounded-full bg-emerald-500" />
                                    <span>
                                        {isHydratingEpisodes
                                            ? (isVi ? 'Đang tải tập...' : 'Loading episodes...')
                                            : uniqueEpisodes.length <= 1
                                                ? (isVi ? 'Phim trọn bộ' : 'Full Movie')
                                                : displayMovie.quality?.toLowerCase().includes('hoàn tất')
                                                    ? `${isVi ? 'Hoàn thành' : 'Completed'}: ${uniqueEpisodes.length} ${isVi ? 'tập' : 'eps'}`
                                                    : `${isVi ? 'Đang phát sóng: Tập' : 'Airing: Ep'} ${uniqueEpisodes.length}`}
                                    </span>
                                </div>
                            </div>

                            {/* Synopsis */}
                            <div className="space-y-2 pt-4 border-t border-[var(--separator)]">
                                <h2 className="text-xs font-semibold text-[var(--text-muted)] uppercase tracking-wider">
                                    {isVi ? 'Giới thiệu' : 'Synopsis'}
                                </h2>
                                <p
                                    className="text-sm leading-relaxed text-[var(--text-secondary)] max-h-40 overflow-y-auto pr-1"
                                    dangerouslySetInnerHTML={{ __html: displayMovie.description || (isHydratingEpisodes ? (isVi ? 'Đang tải thông tin chi tiết...' : 'Loading details...') : (isVi ? 'Chưa có thông tin giới thiệu.' : 'No synopsis available.')) }}
                                />
                            </div>

                            {/* Grouped Metadata Table */}
                            <div className="divide-y divide-[var(--separator)] pt-2 border-t border-[var(--separator)] text-xs sm:text-sm">
                                <div className="flex justify-between py-2.5 gap-3">
                                    <span className="text-[var(--text-muted)]">{isVi ? 'Thời lượng' : 'Runtime'}</span>
                                    <span className="text-[var(--text-primary)] font-medium tabular-nums">{displayMovie.time || `${displayMovie.duration || 45}m`}</span>
                                </div>
                                <div className="flex justify-between py-2.5 gap-3">
                                    <span className="text-[var(--text-muted)]">{isVi ? 'Quốc gia' : 'Country'}</span>
                                    <span className="text-[var(--text-primary)] font-medium">{displayMovie.country || 'N/A'}</span>
                                </div>
                                <div className="flex justify-between py-2.5 gap-3">
                                    <span className="text-[var(--text-muted)]">{isVi ? 'Đạo diễn' : 'Director'}</span>
                                    <span className="text-[var(--text-primary)] font-medium text-right">{displayMovie.director || (isVi ? 'Đang cập nhật' : 'Updating')}</span>
                                </div>
                            </div>
                        </aside>

                        {/* Right Column: Actions, Segmented Tabs & Comments (Opaque Surface) */}
                        <div className="bg-[var(--bg-secondary)] rounded-3xl p-5 sm:p-7 border border-[var(--border-subtle)] shadow-lg flex flex-col space-y-7">
                            {/* Top Action Row */}
                            <div className="flex flex-wrap items-center justify-between gap-4 pb-6 border-b border-[var(--separator)]">
                                <div className="flex flex-wrap items-center gap-2.5">
                                    <button
                                        type="button"
                                        onPointerEnter={() => prefetchWatchMovie(displayMovie.slug, displayMovie, firstEp)}
                                        onPointerDown={() => prefetchWatchMovie(displayMovie.slug, displayMovie, firstEp)}
                                        onClick={() => navigate(`/watch/${displayMovie.slug}/${firstEp}`, { state: { movie: displayMovie } })}
                                        className="min-h-[46px] px-6 py-2.5 rounded-full bg-[var(--accent)] hover:bg-[var(--accent-hover)] text-[var(--accent-contrast)] font-semibold text-sm inline-flex items-center gap-2.5 shadow-md transition-colors active:scale-95"
                                    >
                                        <Play className="w-4 h-4 fill-current" />
                                        <span>{isVi ? `Xem Tập ${firstEp}` : `Watch Ep ${firstEp}`}</span>
                                    </button>

                                    <button
                                        type="button"
                                        onClick={handleToggleSave}
                                        className={`min-h-[44px] px-4 py-2 rounded-full border text-xs font-semibold inline-flex items-center gap-2 transition-colors ${
                                            saved
                                                ? 'bg-[var(--accent-bg)] border-[var(--accent)]/40 text-[var(--accent)]'
                                                : 'bg-[var(--bg-tertiary)] border-[var(--border-subtle)] text-[var(--text-primary)] hover:bg-[var(--bg-elevated)]'
                                        }`}
                                    >
                                        {saved ? <Check size={16} /> : <Heart size={16} />}
                                        <span>{saved ? (isVi ? 'Đã lưu' : 'Saved') : (isVi ? 'Yêu thích' : 'My List')}</span>
                                    </button>

                                    <button
                                        type="button"
                                        onClick={handleShare}
                                        className="min-h-[44px] px-4 py-2 rounded-full bg-[var(--bg-tertiary)] hover:bg-[var(--bg-elevated)] border border-[var(--border-subtle)] text-[var(--text-primary)] text-xs font-semibold inline-flex items-center gap-2 transition-colors"
                                    >
                                        <Share2 size={15} />
                                        <span>{copied ? (isVi ? 'Đã chép' : 'Copied') : (isVi ? 'Chia sẻ' : 'Share')}</span>
                                    </button>

                                    <a
                                        href="#comments"
                                        className="min-h-[44px] px-4 py-2 rounded-full bg-[var(--bg-tertiary)] hover:bg-[var(--bg-elevated)] border border-[var(--border-subtle)] text-[var(--text-primary)] text-xs font-semibold inline-flex items-center gap-2 transition-colors"
                                    >
                                        <MessageSquare size={15} />
                                        <span>{isVi ? 'Bình luận' : 'Comments'}</span>
                                    </a>
                                </div>

                                <div className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-full bg-[var(--bg-tertiary)] border border-[var(--border-subtle)] text-xs font-semibold text-[var(--text-primary)] tabular-nums">
                                    <Star size={14} className="fill-[var(--accent)] text-[var(--accent)]" />
                                    <span>{displayMovie.rating || '9.0'}</span>
                                    <span className="text-[var(--text-muted)] font-normal">/ 10</span>
                                </div>
                            </div>

                            {/* Segmented Tab Control */}
                            <div className="space-y-6">
                                <div className="overflow-x-auto scrollbar-hide">
                                    <div className="inline-flex items-center p-1 rounded-2xl bg-[var(--bg-tertiary)] border border-[var(--border-subtle)] gap-1 min-w-max">
                                        {([
                                            { id: 'episodes', label: isVi ? 'Tập phim' : 'Episodes' },
                                            { id: 'gallery', label: 'Gallery' },
                                            { id: 'cast', label: isVi ? 'Diễn viên' : 'Cast' },
                                            { id: 'recommended', label: isVi ? 'Đề xuất' : 'Related' },
                                        ] as const).map((tabItem) => {
                                            const active = activeTab === tabItem.id;
                                            return (
                                                <button
                                                    key={tabItem.id}
                                                    type="button"
                                                    onClick={() => setActiveTab(tabItem.id)}
                                                    className={`min-h-[38px] px-4 py-1.5 rounded-xl text-xs sm:text-sm font-semibold transition-colors ${
                                                        active
                                                            ? 'bg-[var(--bg-secondary)] text-[var(--text-primary)] shadow-sm'
                                                            : 'text-[var(--text-muted)] hover:text-[var(--text-primary)]'
                                                    }`}
                                                >
                                                    {tabItem.label}
                                                </button>
                                            );
                                        })}
                                    </div>
                                </div>

                                {/* Tab 1: Episodes */}
                                {activeTab === 'episodes' && (
                                    <div className="space-y-5">
                                        <div className="flex flex-wrap items-center justify-between gap-3">
                                            <div className="flex flex-wrap items-center gap-2.5">
                                                <select
                                                    value={selectedSeason}
                                                    onChange={(e) => setSelectedSeason(e.target.value)}
                                                    aria-label="Season"
                                                    className="min-h-[40px] bg-[var(--bg-tertiary)] text-[var(--text-primary)] text-xs sm:text-sm font-semibold py-2 px-3.5 rounded-xl border border-[var(--border-subtle)] focus:outline-none focus:border-[var(--accent)]"
                                                >
                                                    <option value="Phần 1">Phần 1</option>
                                                </select>

                                                <div className="inline-flex items-center bg-[var(--bg-tertiary)] rounded-xl p-1 border border-[var(--border-subtle)] text-xs font-medium">
                                                    <button
                                                        type="button"
                                                        onClick={() => setAudioMode('vietsub')}
                                                        disabled={!hasVietsub}
                                                        className={`min-h-[34px] px-3 py-1 rounded-lg transition-colors ${
                                                            !hasVietsub
                                                                ? 'opacity-40 cursor-not-allowed text-[var(--text-dim)]'
                                                                : audioMode === 'vietsub'
                                                                    ? 'bg-[var(--bg-secondary)] text-[var(--accent)] font-semibold shadow-sm'
                                                                    : 'text-[var(--text-muted)] hover:text-[var(--text-primary)]'
                                                        }`}
                                                    >
                                                        Vietsub
                                                    </button>
                                                    <button
                                                        type="button"
                                                        onClick={() => hasDubbed && setAudioMode('longtieng')}
                                                        disabled={!hasDubbed}
                                                        className={`min-h-[34px] px-3 py-1 rounded-lg transition-colors ${
                                                            !hasDubbed
                                                                ? 'opacity-40 cursor-not-allowed text-[var(--text-dim)]'
                                                                : audioMode === 'longtieng'
                                                                    ? 'bg-[var(--bg-secondary)] text-[var(--accent)] font-semibold shadow-sm'
                                                                    : 'text-[var(--text-muted)] hover:text-[var(--text-primary)]'
                                                        }`}
                                                    >
                                                        Lồng Tiếng
                                                    </button>
                                                </div>
                                            </div>

                                            <label className="inline-flex items-center gap-2.5 text-xs font-medium text-[var(--text-secondary)] cursor-pointer min-h-[44px]">
                                                <span>{isVi ? 'Rút gọn' : 'Compact'}</span>
                                                <button
                                                    type="button"
                                                    role="switch"
                                                    aria-checked={isCompact}
                                                    onClick={() => setIsCompact(!isCompact)}
                                                    className={`w-11 h-6 rounded-full p-0.5 transition-colors ${isCompact ? 'bg-[var(--accent)]' : 'bg-[var(--bg-elevated)]'}`}
                                                    aria-label="Toggle compact episode list"
                                                >
                                                    <span className={`block w-5 h-5 rounded-full bg-white shadow transition-transform ${isCompact ? 'translate-x-5' : 'translate-x-0'}`} />
                                                </button>
                                            </label>
                                        </div>

                                        <div className={`grid ${isCompact ? 'grid-cols-4 sm:grid-cols-6 md:grid-cols-8 gap-2' : 'grid-cols-2 sm:grid-cols-4 md:grid-cols-6 gap-2.5'}`}>
                                            {isHydratingEpisodes && (
                                                [...Array(8)].map((_, idx) => (
                                                    <div key={idx} className="min-h-[44px] rounded-xl bg-[var(--bg-tertiary)] animate-pulse" />
                                                ))
                                            )}
                                            {!isHydratingEpisodes && displayedEpisodes.map((ep) => (
                                                <button
                                                    key={ep.number}
                                                    type="button"
                                                    onPointerEnter={() => prefetchWatchMovie(displayMovie.slug, displayMovie, ep.number)}
                                                    onPointerDown={() => prefetchWatchMovie(displayMovie.slug, displayMovie, ep.number)}
                                                    onClick={() => navigate(`/watch/${displayMovie.slug}/${ep.number}`, { state: { movie: displayMovie } })}
                                                    className="min-h-[44px] bg-[var(--bg-tertiary)] hover:bg-[var(--accent)] hover:text-[var(--accent-contrast)] text-[var(--text-primary)] font-semibold py-2 px-3 rounded-xl border border-[var(--border-subtle)] flex items-center justify-center gap-1.5 text-xs sm:text-sm transition-colors tabular-nums"
                                                >
                                                    <Play className="w-3.5 h-3.5 fill-current opacity-70" />
                                                    <span>{isVi ? 'Tập' : 'Ep'} {ep.number}</span>
                                                </button>
                                            ))}
                                            {!isHydratingEpisodes && displayedEpisodes.length === 0 && rawEpisodes.length > 0 && (
                                                <div className="col-span-full text-center py-6 text-sm text-[var(--text-muted)]">
                                                    {isVi ? 'Chưa có tập phim cho tùy chọn này.' : 'No episodes available for this audio option.'}
                                                </div>
                                            )}
                                            {!isHydratingEpisodes && displayedEpisodes.length === 0 && rawEpisodes.length === 0 && (
                                                <button
                                                    type="button"
                                                    onPointerEnter={() => prefetchWatchMovie(displayMovie.slug, displayMovie, 1)}
                                                    onPointerDown={() => prefetchWatchMovie(displayMovie.slug, displayMovie, 1)}
                                                    onClick={() => navigate(`/watch/${displayMovie.slug}/1`, { state: { movie: displayMovie } })}
                                                    className="min-h-[44px] bg-[var(--bg-tertiary)] hover:bg-[var(--accent)] hover:text-[var(--accent-contrast)] text-[var(--text-primary)] font-semibold py-3 px-4 rounded-xl border border-[var(--border-subtle)] flex items-center justify-center gap-2 text-sm transition-colors col-span-2"
                                                >
                                                    <Play className="w-4 h-4 fill-current" />
                                                    <span>{isVi ? 'Xem Full Phim' : 'Watch Full Movie'}</span>
                                                </button>
                                            )}
                                        </div>
                                    </div>
                                )}

                                {/* Tab 2: Gallery */}
                                {activeTab === 'gallery' && (
                                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                                        {[backdropUrl, posterUrl].filter(Boolean).map((img, idx) => (
                                            <div key={idx} className="aspect-video rounded-2xl overflow-hidden border border-[var(--border-subtle)] bg-[var(--bg-tertiary)]">
                                                <img src={img} alt="" className="w-full h-full object-cover" />
                                            </div>
                                        ))}
                                    </div>
                                )}

                                {/* Tab 3: Cast */}
                                {activeTab === 'cast' && (
                                    <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 gap-3">
                                        {(displayMovie.castDetails && displayMovie.castDetails.length > 0) ? (
                                            displayMovie.castDetails.map((actor, idx) => {
                                                const actorSlug = actor.slug || actor.name.toLowerCase().replace(/\s+/g, '-');
                                                return (
                                                    <Link
                                                        key={idx}
                                                        to={`/dien-vien/${encodeURIComponent(actorSlug)}`}
                                                        className="min-h-[60px] p-3 rounded-2xl bg-[var(--bg-tertiary)] hover:bg-[var(--bg-elevated)] border border-[var(--border-subtle)] flex items-center gap-3 transition-colors group"
                                                    >
                                                        <div className="w-11 h-11 rounded-full bg-[var(--bg-secondary)] flex items-center justify-center font-bold text-[var(--text-secondary)] overflow-hidden border border-[var(--border-subtle)] relative shrink-0">
                                                            {actor.avatar ? (
                                                                <img
                                                                    src={`/api/images/proxy?url=${encodeURIComponent(actor.avatar)}&width=120`}
                                                                    alt={actor.name}
                                                                    className="w-full h-full object-cover"
                                                                    onError={(e) => { e.currentTarget.style.display = 'none'; }}
                                                                />
                                                            ) : null}
                                                            <span className="text-xs font-bold absolute -z-0">
                                                                {actor.name.slice(0, 2).toUpperCase()}
                                                            </span>
                                                        </div>
                                                        <div className="min-w-0">
                                                            <div className="text-xs font-semibold text-[var(--text-primary)] group-hover:text-[var(--accent)] truncate">{actor.name}</div>
                                                            <div className="text-xs text-[var(--text-muted)] truncate">{actor.character || (isVi ? 'Diễn viên' : 'Actor')}</div>
                                                        </div>
                                                    </Link>
                                                );
                                            })
                                        ) : displayMovie.cast && displayMovie.cast.length > 0 ? (
                                            displayMovie.cast.map((actor, idx) => (
                                                <Link
                                                    key={idx}
                                                    to={`/dien-vien/${encodeURIComponent(actor.toLowerCase().replace(/\s+/g, '-'))}`}
                                                    className="min-h-[60px] p-3 rounded-2xl bg-[var(--bg-tertiary)] hover:bg-[var(--bg-elevated)] border border-[var(--border-subtle)] flex items-center gap-3 transition-colors group"
                                                >
                                                    <div className="w-11 h-11 rounded-full bg-[var(--bg-secondary)] flex items-center justify-center font-bold text-xs text-[var(--text-secondary)] shrink-0">
                                                        {actor.slice(0, 2).toUpperCase()}
                                                    </div>
                                                    <div className="min-w-0">
                                                        <div className="text-xs font-semibold text-[var(--text-primary)] group-hover:text-[var(--accent)] truncate">{actor}</div>
                                                        <div className="text-xs text-[var(--text-muted)]">{isVi ? 'Diễn viên' : 'Actor'}</div>
                                                    </div>
                                                </Link>
                                            ))
                                        ) : (
                                            <p className="text-sm text-[var(--text-muted)] col-span-full">
                                                {isVi ? 'Thông tin diễn viên đang được cập nhật.' : 'Cast information is being updated.'}
                                            </p>
                                        )}
                                    </div>
                                )}

                                {/* Tab 4: Recommended */}
                                {activeTab === 'recommended' && (
                                    <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 sm:gap-4">
                                        {recommended.map(rec => (
                                            <MovieCard key={rec.id} movie={rec} linkTo="detail" />
                                        ))}
                                    </div>
                                )}
                            </div>

                            {/* Comments Section */}
                            <div id="comments" className="pt-6 border-t border-[var(--separator)] space-y-4">
                                <div className="flex items-center gap-2">
                                    <MessageSquare className="w-5 h-5 text-[var(--accent)]" />
                                    <h3 className="text-base font-bold text-[var(--text-primary)]">
                                        {isVi ? 'Bình luận' : 'Comments'} ({comments.length})
                                    </h3>
                                </div>

                                <div className="bg-[var(--bg-tertiary)] rounded-2xl p-4 border border-[var(--border-subtle)] space-y-3">
                                    <textarea
                                        value={commentText}
                                        onChange={(e) => setCommentText(e.target.value.slice(0, 1000))}
                                        placeholder={isVi ? 'Viết cảm nhận của bạn...' : 'Write a comment...'}
                                        rows={3}
                                        className="w-full bg-transparent text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none resize-none"
                                    />
                                    <div className="flex items-center justify-between pt-2 border-t border-[var(--separator)] text-xs">
                                        <div className="flex items-center gap-3">
                                            <label className="flex items-center gap-1.5 text-[var(--text-secondary)] cursor-pointer">
                                                <input
                                                    type="checkbox"
                                                    checked={isSpoiler}
                                                    onChange={(e) => setIsSpoiler(e.target.checked)}
                                                    className="rounded border-[var(--border-primary)] bg-transparent text-[var(--accent)] focus:ring-0"
                                                />
                                                <span>{isVi ? 'Tiết lộ nội dung?' : 'Spoiler?'}</span>
                                            </label>
                                            <span className="text-[var(--text-dim)] tabular-nums">{commentText.length} / 1000</span>
                                        </div>

                                        <button
                                            type="button"
                                            onClick={() => {
                                                if (commentText.trim()) {
                                                    setComments(prev => [{ id: String(Date.now()), text: commentText.trim(), spoiler: isSpoiler }, ...prev]);
                                                    setCommentText('');
                                                    setIsSpoiler(false);
                                                }
                                            }}
                                            disabled={!commentText.trim()}
                                            className="min-h-[38px] px-4 py-1.5 rounded-full bg-[var(--accent)] hover:bg-[var(--accent-hover)] disabled:opacity-50 text-[var(--accent-contrast)] font-semibold text-xs transition-colors"
                                        >
                                            {isVi ? 'Gửi' : 'Post'}
                                        </button>
                                    </div>
                                </div>

                                {comments.length > 0 && (
                                    <div className="space-y-2.5">
                                        {comments.map((c) => (
                                            <div key={c.id} className="p-3.5 rounded-2xl bg-[var(--bg-tertiary)] border border-[var(--border-subtle)] text-sm text-[var(--text-primary)]">
                                                {c.spoiler && (
                                                    <span className="inline-block mb-1 px-2 py-0.5 rounded bg-amber-500/15 text-amber-500 text-[11px] font-semibold">
                                                        Spoiler
                                                    </span>
                                                )}
                                                <p>{c.text}</p>
                                            </div>
                                        ))}
                                    </div>
                                )}
                            </div>
                        </div>
                    </div>
                </div>
            </div>
        </Layout>
    );
};

export default MovieDetailPage;
