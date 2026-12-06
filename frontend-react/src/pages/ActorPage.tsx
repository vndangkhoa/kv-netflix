import React, { useState, useEffect, useMemo } from 'react';
import { useParams, Link } from 'react-router-dom';
import { Heart, Share2, Film, User, ChevronRight, Search } from 'lucide-react';
import { Layout } from '../components/Layout';
import { MovieCard } from '../components/MovieCard';
import { useLang } from '../context/LanguageContext';
import type { Movie } from '../types';

interface ActorItem {
    slug: string;
    name: string;
    avatar: string;
    region: string;
    role?: string;
    filmCount?: number;
}

interface ActorDetailResponse {
    actor: ActorItem;
    otherNames: string;
    bio: string;
    gender: string;
    birthday: string;
    movies: Movie[];
}

const REGIONS = ['Tất cả', 'Trung Quốc', 'Hàn Quốc', 'Âu Mỹ', 'Việt Nam', 'Nhật Bản'];

export const ActorPage: React.FC = () => {
    const { name } = useParams<{ name?: string }>();
    const isDirectoryMode = !name;
    const actorParam = name ? decodeURIComponent(name) : '';
    const { lang } = useLang();
    const isVi = lang === 'vi';

    const [actors, setActors] = useState<ActorItem[]>([]);
    const [searchTerm, setSearchTerm] = useState('');
    const [selectedRegion, setSelectedRegion] = useState('Tất cả');

    const [actorDetail, setActorDetail] = useState<ActorDetailResponse | null>(null);
    const [movies, setMovies] = useState<Movie[]>([]);
    const [loading, setLoading] = useState(true);
    const [isFollowed, setIsFollowed] = useState(false);
    const [activeTab, setActiveTab] = useState<'all' | 'time'>('all');
    const [toast, setToast] = useState('');

    const showToast = (msg: string) => {
        setToast(msg);
        setTimeout(() => setToast(''), 3000);
    };

    useEffect(() => {
        let isMounted = true;
        setLoading(true);
        window.scrollTo({ top: 0, behavior: 'smooth' });

        if (isDirectoryMode) {
            fetch('/api/actors?limit=100')
                .then(res => res.json())
                .then(data => {
                    if (isMounted) {
                        const items = Array.isArray(data) ? data : (data?.items || []);
                        setActors(items);
                    }
                })
                .catch(err => console.error('Failed to load actors list:', err))
                .finally(() => { if (isMounted) setLoading(false); });
        } else {
            fetch(`/api/actors/${encodeURIComponent(actorParam)}`)
                .then(res => {
                    if (!res.ok) throw new Error('Actor not found');
                    return res.json();
                })
                .then((data: ActorDetailResponse) => {
                    if (isMounted) {
                        setActorDetail(data);
                        setMovies(data.movies || []);
                    }
                })
                .catch(() => {
                    fetch(`/api/videos/search?q=${encodeURIComponent(actorParam)}`)
                        .then(r => r.json())
                        .then(searchData => {
                            if (isMounted && Array.isArray(searchData)) {
                                setMovies(searchData);
                            }
                        })
                        .catch(() => {});
                })
                .finally(() => { if (isMounted) setLoading(false); });
        }

        return () => { isMounted = false; };
    }, [isDirectoryMode, actorParam]);

    const filteredActors = useMemo(() => {
        return actors.filter(actor => {
            const matchesRegion =
                selectedRegion === 'Tất cả' ||
                actor.region?.toLowerCase().includes(selectedRegion.toLowerCase());
            const matchesSearch =
                !searchTerm ||
                actor.name.toLowerCase().includes(searchTerm.toLowerCase()) ||
                actor.slug.toLowerCase().includes(searchTerm.toLowerCase());
            return matchesRegion && matchesSearch;
        });
    }, [actors, selectedRegion, searchTerm]);

    const handleShare = () => {
        if (navigator.clipboard) {
            navigator.clipboard.writeText(window.location.href);
            showToast(isVi ? 'Đã sao chép liên kết trang diễn viên' : 'Actor link copied');
        }
    };

    const handleFollow = () => {
        setIsFollowed(prev => !prev);
        const displayName = actorDetail?.actor?.name || actorParam;
        showToast(!isFollowed
            ? (isVi ? `Đã thêm ${displayName} vào yêu thích` : `Favorited ${displayName}`)
            : (isVi ? `Đã bỏ yêu thích ${displayName}` : `Removed ${displayName}`));
    };

    const displayedMovies = useMemo(() => {
        const list = [...movies];
        if (activeTab === 'time') {
            return list.sort((a, b) => (b.year || 0) - (a.year || 0));
        }
        return list;
    }, [movies, activeTab]);

    const actorDisplayName = actorDetail?.actor?.name || actorParam;
    const actorAvatar = actorDetail?.actor?.avatar || '';

    if (isDirectoryMode) {
        return (
            <Layout>
                <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-10 py-6 space-y-6">
                    <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-b border-[var(--separator)] pb-5">
                        <div className="space-y-1">
                            <h1 className="text-2xl sm:text-3xl font-bold tracking-tight text-[var(--text-primary)]">
                                {isVi ? 'Diễn Viên & Nghệ Sĩ' : 'Cast & Artists'}
                            </h1>
                            <p className="text-sm text-[var(--text-muted)]">
                                {isVi ? 'Khám phá các gương mặt điện ảnh và truyền hình nổi bật.' : 'Explore featured cinema and television talent.'}
                            </p>
                        </div>

                        <div className="relative w-full sm:w-72">
                            <Search className="w-4 h-4 text-[var(--text-muted)] absolute left-3.5 top-1/2 -translate-y-1/2 pointer-events-none" />
                            <input
                                type="text"
                                value={searchTerm}
                                onChange={(e) => setSearchTerm(e.target.value)}
                                placeholder={isVi ? 'Tìm diễn viên theo tên...' : 'Search actors...'}
                                className="w-full min-h-[44px] bg-[var(--bg-secondary)] text-sm text-[var(--text-primary)] pl-10 pr-4 py-2 rounded-full border border-[var(--border-subtle)] focus:border-[var(--accent)] focus:outline-none placeholder:text-[var(--text-muted)]"
                            />
                        </div>
                    </div>

                    <div className="flex items-center gap-2 overflow-x-auto scrollbar-hide pb-1 text-xs">
                        {REGIONS.map(reg => (
                            <button
                                key={reg}
                                type="button"
                                onClick={() => setSelectedRegion(reg)}
                                className={`min-h-[38px] px-4 py-1.5 rounded-full font-semibold transition-colors whitespace-nowrap border ${
                                    selectedRegion === reg
                                        ? 'bg-[var(--accent)] text-[var(--accent-contrast)] border-[var(--accent)]'
                                        : 'bg-[var(--bg-secondary)] text-[var(--text-secondary)] border-[var(--border-subtle)] hover:text-[var(--text-primary)]'
                                }`}
                            >
                                {reg}
                            </button>
                        ))}
                    </div>

                    {loading ? (
                        <div className="grid grid-cols-2 sm:grid-cols-4 xl:grid-cols-6 gap-3 sm:gap-4">
                            {Array.from({ length: 12 }).map((_, i) => (
                                <div key={i} className="bg-[var(--bg-secondary)] rounded-2xl p-4 animate-pulse flex flex-col items-center space-y-3 border border-[var(--border-subtle)]">
                                    <div className="w-24 h-24 rounded-full bg-[var(--bg-tertiary)]" />
                                    <div className="h-3.5 bg-[var(--bg-tertiary)] rounded w-20" />
                                    <div className="h-3 bg-[var(--bg-tertiary)] rounded w-14" />
                                </div>
                            ))}
                        </div>
                    ) : filteredActors.length > 0 ? (
                        <div className="grid grid-cols-2 sm:grid-cols-4 xl:grid-cols-6 gap-3 sm:gap-4">
                            {filteredActors.map((actor, idx) => (
                                <Link
                                    key={actor.slug || idx}
                                    to={`/dien-vien/${actor.slug}`}
                                    className="group flex flex-col items-center text-center bg-[var(--bg-secondary)] hover:bg-[var(--bg-tertiary)] rounded-2xl p-4 border border-[var(--border-subtle)] hover:border-[var(--accent)]/40 transition-colors"
                                >
                                    <div className="w-24 h-24 sm:w-28 sm:h-28 rounded-full overflow-hidden border border-[var(--border-subtle)] group-hover:border-[var(--accent)] transition-colors mb-3 bg-[var(--bg-tertiary)]">
                                        {actor.avatar ? (
                                            <img
                                                src={`/api/images/proxy?url=${encodeURIComponent(actor.avatar)}&width=250`}
                                                alt={actor.name}
                                                className="w-full h-full object-cover group-hover:scale-105 transition-transform duration-300"
                                                loading="lazy"
                                                onError={(e) => { (e.currentTarget as HTMLImageElement).src = actor.avatar; }}
                                            />
                                        ) : (
                                            <div className="w-full h-full flex items-center justify-center text-[var(--text-muted)] font-bold text-xl">
                                                {actor.name.charAt(0)}
                                            </div>
                                        )}
                                    </div>
                                    <h3 className="font-semibold text-sm text-[var(--text-primary)] group-hover:text-[var(--accent)] transition-colors line-clamp-1">
                                        {actor.name}
                                    </h3>
                                    <span className="text-xs text-[var(--text-muted)] mt-0.5">
                                        {actor.region || (isVi ? 'Diễn viên' : 'Actor')}
                                    </span>
                                </Link>
                            ))}
                        </div>
                    ) : (
                        <div className="bg-[var(--bg-secondary)] rounded-2xl p-12 text-center border border-[var(--border-subtle)] my-8">
                            <User className="w-11 h-11 text-[var(--text-dim)] mx-auto mb-3" />
                            <p className="text-[var(--text-muted)] text-sm">
                                {isVi ? `Không tìm thấy diễn viên phù hợp với "${searchTerm}".` : `No actors matching "${searchTerm}".`}
                            </p>
                        </div>
                    )}
                </div>
            </Layout>
        );
    }

    return (
        <Layout>
            <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-10 py-6 space-y-6">
                <div className="flex items-center gap-2 text-xs text-[var(--text-muted)]">
                    <Link to="/" className="hover:text-[var(--text-primary)] transition-colors">{isVi ? 'Trang chủ' : 'Home'}</Link>
                    <ChevronRight className="w-3.5 h-3.5" />
                    <Link to="/dien-vien" className="hover:text-[var(--text-primary)] transition-colors">{isVi ? 'Diễn viên' : 'Actors'}</Link>
                    <ChevronRight className="w-3.5 h-3.5" />
                    <span className="text-[var(--accent)] font-semibold truncate">{actorDisplayName}</span>
                </div>

                <div className="fold-split-grid">
                    <aside className="bg-[var(--bg-secondary)] rounded-3xl p-6 border border-[var(--border-subtle)] space-y-5 lg:sticky lg:top-20">
                        <div className="aspect-square w-44 sm:w-52 mx-auto rounded-2xl overflow-hidden bg-[var(--bg-tertiary)] border border-[var(--border-subtle)]">
                            {actorAvatar ? (
                                <img
                                    src={`/api/images/proxy?url=${encodeURIComponent(actorAvatar)}&width=400`}
                                    alt={actorDisplayName}
                                    className="w-full h-full object-cover object-top"
                                    onError={(e) => { (e.currentTarget as HTMLImageElement).src = actorAvatar; }}
                                />
                            ) : (
                                <div className="w-full h-full flex flex-col items-center justify-center text-[var(--text-muted)]">
                                    <User className="w-14 h-14 stroke-1 mb-2" />
                                    <span className="text-xs">{isVi ? 'Chưa có ảnh' : 'No Photo'}</span>
                                </div>
                            )}
                        </div>

                        <div className="text-center space-y-1">
                            <h1 className="text-2xl font-bold text-[var(--text-primary)] tracking-tight">{actorDisplayName}</h1>
                            <p className="text-xs text-[var(--text-muted)]">{isVi ? 'Diễn viên điện ảnh & truyền hình' : 'Film & Television Artist'}</p>
                        </div>

                        <div className="flex items-center gap-2.5 justify-center">
                            <button
                                type="button"
                                onClick={handleFollow}
                                className={`min-h-[44px] flex items-center gap-2 px-5 py-2 rounded-full font-semibold text-xs transition-colors ${
                                    isFollowed
                                        ? 'bg-[var(--accent)] text-[var(--accent-contrast)]'
                                        : 'bg-[var(--bg-tertiary)] hover:bg-[var(--bg-elevated)] text-[var(--text-primary)] border border-[var(--border-subtle)]'
                                }`}
                            >
                                <Heart className={`w-4 h-4 ${isFollowed ? 'fill-current' : ''}`} />
                                <span>{isFollowed ? (isVi ? 'Đã thích' : 'Favorited') : (isVi ? 'Yêu thích' : 'Favorite')}</span>
                            </button>

                            <button
                                type="button"
                                onClick={handleShare}
                                className="min-h-[44px] flex items-center gap-2 px-4 py-2 bg-[var(--bg-tertiary)] hover:bg-[var(--bg-elevated)] text-[var(--text-primary)] border border-[var(--border-subtle)] rounded-full font-semibold text-xs transition-colors"
                            >
                                <Share2 className="w-4 h-4" />
                                <span>{isVi ? 'Chia sẻ' : 'Share'}</span>
                            </button>
                        </div>

                        <div className="border-t border-[var(--separator)] pt-4 divide-y divide-[var(--separator)] text-xs">
                            <div className="py-2.5 space-y-1">
                                <span className="text-[var(--text-muted)] block">{isVi ? 'Tên gọi khác' : 'Also known as'}</span>
                                <span className="text-[var(--text-primary)] font-medium block">{actorDetail?.otherNames || actorDisplayName}</span>
                            </div>
                            <div className="py-2.5 space-y-1">
                                <span className="text-[var(--text-muted)] block">{isVi ? 'Giới thiệu' : 'Biography'}</span>
                                <p className="text-[var(--text-secondary)] leading-relaxed">
                                    {actorDetail?.bio && actorDetail.bio !== 'Đang cập nhật'
                                        ? actorDetail.bio
                                        : `${actorDisplayName} — ${isVi ? 'gương mặt diễn viên nổi bật trên KV Netflix.' : 'featured talent on KV Netflix.'}`}
                                </p>
                            </div>
                            <div className="flex justify-between items-center py-2.5">
                                <span className="text-[var(--text-muted)]">{isVi ? 'Giới tính' : 'Gender'}</span>
                                <span className="text-[var(--text-primary)] font-semibold">{actorDetail?.gender || 'N/A'}</span>
                            </div>
                            <div className="flex justify-between items-center py-2.5">
                                <span className="text-[var(--text-muted)]">{isVi ? 'Ngày sinh' : 'Birthday'}</span>
                                <span className="text-[var(--text-primary)] font-medium tabular-nums">{actorDetail?.birthday || 'N/A'}</span>
                            </div>
                            <div className="flex justify-between items-center py-2.5">
                                <span className="text-[var(--text-muted)]">{isVi ? 'Tổng số phim' : 'Credits'}</span>
                                <span className="text-[var(--accent)] font-bold tabular-nums">{movies.length}</span>
                            </div>
                        </div>
                    </aside>

                    <div className="space-y-6">
                        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 bg-[var(--bg-secondary)] rounded-2xl p-4 sm:p-5 border border-[var(--border-subtle)]">
                            <div className="flex items-center gap-2.5">
                                <Film className="w-5 h-5 text-[var(--accent)]" />
                                <h2 className="text-base sm:text-lg font-bold text-[var(--text-primary)] tabular-nums">
                                    {isVi ? 'Các phim đã tham gia' : 'Filmography'}{' '}
                                    <span className="text-[var(--accent)]">({displayedMovies.length})</span>
                                </h2>
                            </div>

                            <div className="inline-flex items-center gap-1 bg-[var(--bg-tertiary)] p-1 rounded-xl border border-[var(--border-subtle)] text-xs">
                                <button
                                    type="button"
                                    onClick={() => setActiveTab('all')}
                                    className={`min-h-[34px] px-3.5 py-1 rounded-lg font-semibold transition-colors ${
                                        activeTab === 'all'
                                            ? 'bg-[var(--accent)] text-[var(--accent-contrast)]'
                                            : 'text-[var(--text-muted)] hover:text-[var(--text-primary)]'
                                    }`}
                                >
                                    {isVi ? 'Tất cả' : 'All'}
                                </button>
                                <button
                                    type="button"
                                    onClick={() => setActiveTab('time')}
                                    className={`min-h-[34px] px-3.5 py-1 rounded-lg font-semibold transition-colors ${
                                        activeTab === 'time'
                                            ? 'bg-[var(--accent)] text-[var(--accent-contrast)]'
                                            : 'text-[var(--text-muted)] hover:text-[var(--text-primary)]'
                                    }`}
                                >
                                    {isVi ? 'Mới nhất' : 'By Year'}
                                </button>
                            </div>
                        </div>

                        {loading ? (
                            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 sm:gap-4">
                                {Array.from({ length: 8 }).map((_, i) => (
                                    <div key={i} className="animate-pulse space-y-2">
                                        <div className="aspect-[2/3] bg-[var(--bg-tertiary)] rounded-2xl" />
                                        <div className="h-3.5 bg-[var(--bg-tertiary)] rounded w-3/4" />
                                    </div>
                                ))}
                            </div>
                        ) : displayedMovies.length > 0 ? (
                            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 sm:gap-4">
                                {displayedMovies.map(movie => (
                                    <MovieCard key={movie.id || movie.slug} movie={movie} linkTo="detail" />
                                ))}
                            </div>
                        ) : (
                            <div className="bg-[var(--bg-secondary)] rounded-2xl p-12 text-center border border-[var(--border-subtle)]">
                                <p className="text-[var(--text-muted)] text-sm">
                                    {isVi ? 'Chưa có danh sách phim nào của diễn viên này.' : 'No filmography credits found.'}
                                </p>
                            </div>
                        )}
                    </div>
                </div>

                {toast && (
                    <div className="fixed bottom-24 md:bottom-8 left-1/2 -translate-x-1/2 z-50 animate-slide-up">
                        <div className="px-5 py-2.5 liquid-glass text-[var(--text-primary)] text-xs font-semibold rounded-full">
                            {toast}
                        </div>
                    </div>
                )}
            </div>
        </Layout>
    );
};

export default ActorPage;
