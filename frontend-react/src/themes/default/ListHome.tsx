import { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { LogIn, Heart, Clock, BookmarkCheck, Users, ChevronRight } from 'lucide-react';
import { Layout } from '../../components/Layout';
import { GENRES } from '../../constants';
import { useLang } from '../../context/LanguageContext';
import { useMyList } from '../../hooks/useMyList';
import { useWatchProgress } from '../../hooks/useWatchProgress';
import { useSmartRecommendations } from '../../hooks/useSmartRecommendations';
import { useAuth } from '../../context/AuthContext';
import type { Movie } from '../../types';

interface NumberedListProps {
    title: string;
    icon: React.ReactNode;
    movies: Movie[];
    maxItems?: number;
    onNavigate: (slug: string) => void;
}

const NumberedList = ({ title, icon, movies, maxItems = 10, onNavigate }: NumberedListProps) => (
    <div className="flex-1 min-w-0 bg-[var(--bg-secondary)] border border-[var(--border-subtle)] rounded-2xl p-4 sm:p-5">
        <div className="flex items-center justify-between mb-3 pb-2.5 border-b border-[var(--separator)]">
            <h3 className="text-sm font-bold text-[var(--text-primary)] flex items-center gap-1.5">
                {icon}
                {title}
            </h3>
            <span className="text-xs text-[var(--text-dim)] flex items-center gap-0.5">
                Xem thêm <ChevronRight size={12} />
            </span>
        </div>
        <div className="space-y-1">
            {movies.slice(0, maxItems).map((movie, idx) => (
                <button
                    key={`${movie.id}-${idx}`}
                    type="button"
                    onClick={() => onNavigate(movie.slug)}
                    className="w-full text-left flex items-center gap-2.5 min-h-[46px] py-1.5 hover:bg-[var(--bg-tertiary)] rounded-xl px-2 transition-colors group"
                >
                    <span className="text-xs font-bold text-[var(--text-dim)] w-4 text-center shrink-0 tabular-nums">{idx + 1}</span>
                    <img
                        src={movie.thumbnail || movie.backdrop || ''}
                        alt={movie.title}
                        className="w-8 h-10 object-cover rounded-md shrink-0 bg-[var(--bg-tertiary)]"
                        loading="lazy"
                        onError={(e) => { (e.target as HTMLImageElement).style.display = 'none'; }}
                    />
                    <div className="flex-1 min-w-0">
                        <p className="text-xs font-medium text-[var(--text-primary)] truncate group-hover:text-[var(--accent)] transition-colors">{movie.title}</p>
                    </div>
                    {movie.quality && (
                        <span className="text-[11px] font-medium text-[var(--accent)] shrink-0">{movie.quality}</span>
                    )}
                </button>
            ))}
        </div>
    </div>
);

const GenreList = ({ title, maxItems = 10 }: { title: string; maxItems?: number }) => {
    const navigate = useNavigate();
    return (
        <div className="flex-1 min-w-0 bg-[var(--bg-secondary)] border border-[var(--border-subtle)] rounded-2xl p-4 sm:p-5">
            <div className="flex items-center justify-between mb-3 pb-2.5 border-b border-[var(--separator)]">
                <h3 className="text-sm font-bold text-[var(--text-primary)]">{title}</h3>
                <span className="text-xs text-[var(--text-dim)] flex items-center gap-0.5">
                    Xem thêm <ChevronRight size={12} />
                </span>
            </div>
            <div className="space-y-1">
                {GENRES.slice(0, maxItems).map((genre, idx) => (
                    <button
                        key={genre.id}
                        type="button"
                        onClick={() => navigate(`/?category=${genre.id}`)}
                        className="w-full text-left flex items-center gap-2.5 min-h-[44px] py-1.5 hover:bg-[var(--bg-tertiary)] rounded-xl px-2 transition-colors group"
                    >
                        <span className="text-xs font-bold text-[var(--text-dim)] w-4 text-center shrink-0 tabular-nums">{idx + 1}</span>
                        <span className="text-xs font-semibold text-[var(--accent)] bg-[var(--accent-bg)] px-2.5 py-0.5 rounded-full shrink-0">
                            {genre.vi}
                        </span>
                        <p className="text-xs font-medium text-[var(--text-secondary)] truncate group-hover:text-[var(--text-primary)] transition-colors">
                            {genre.en}
                        </p>
                    </button>
                ))}
            </div>
        </div>
    );
};

export const ListHome = () => {
    const [trendingMovies, setTrendingMovies] = useState<Movie[]>([]);
    const [, setLoading] = useState(true);
    const navigate = useNavigate();
    const { t } = useLang();
    const { isAuthenticated } = useAuth();
    const { savedMovies } = useMyList();
    const { getContinueWatchingMovies } = useWatchProgress();
    const continueWatching = getContinueWatchingMovies();
    const recommendations = useSmartRecommendations([]);

    useEffect(() => {
        const fetchMovies = async () => {
            try {
                const res = await fetch('/api/videos/home');
                if (res.ok) {
                    const data = await res.json();
                    setTrendingMovies(data || []);
                }
            } catch {
                console.error('Failed to fetch movies');
            } finally {
                setLoading(false);
            }
        };
        fetchMovies();
    }, []);

    const handleNavigate = (slug: string) => {
        navigate(`/phim/${slug}`);
    };

    return (
        <Layout>
            <div className="px-4 sm:px-6 lg:px-10 pt-6 pb-12 space-y-8">
                {!isAuthenticated && (
                    <div className="bg-[var(--bg-secondary)] border border-[var(--border-subtle)] rounded-2xl p-5 sm:p-6">
                        <div className="flex flex-col sm:flex-row items-start sm:items-center gap-4">
                            <div className="flex-1">
                                <h2 className="text-lg font-bold text-[var(--text-primary)] mb-1">Đăng nhập để lưu phim xem tiếp</h2>
                                <p className="text-xs text-[var(--text-muted)] mb-3">Lưu phim đang xem, đồng bộ trên nhiều thiết bị, tạo danh sách riêng.</p>
                                <button
                                    type="button"
                                    onClick={() => navigate('/my-list')}
                                    className="min-h-[40px] flex items-center gap-2 text-xs font-semibold text-[var(--accent-contrast)] bg-[var(--accent)] hover:bg-[var(--accent-hover)] px-4 py-2 rounded-full transition-colors"
                                >
                                    <LogIn size={14} />
                                    Đăng nhập
                                </button>
                            </div>
                            <div className="hidden sm:grid grid-cols-2 gap-3 text-xs text-[var(--text-muted)]">
                                <div className="flex items-center gap-2"><Clock size={13} className="text-[var(--accent)]" /> Lưu tiến trình xem</div>
                                <div className="flex items-center gap-2"><Heart size={13} className="text-[var(--accent)]" /> Thêm phim yêu thích</div>
                                <div className="flex items-center gap-2"><BookmarkCheck size={13} className="text-[var(--accent)]" /> Đồng bộ đa thiết bị</div>
                                <div className="flex items-center gap-2"><Users size={13} className="text-[var(--accent)]" /> Tạo danh sách riêng</div>
                            </div>
                        </div>
                    </div>
                )}

                <div className="grid grid-cols-1 md:grid-cols-3 gap-6">
                    <NumberedList
                        title="Sôi nổi nhất"
                        icon={<span className="text-[var(--accent)]">🔥</span>}
                        movies={trendingMovies}
                        onNavigate={handleNavigate}
                    />
                    <NumberedList
                        title="Yêu thích nhất"
                        icon={<Heart size={14} className="text-[var(--accent)]" />}
                        movies={savedMovies.length > 0 ? savedMovies : trendingMovies.slice(10, 20)}
                        onNavigate={handleNavigate}
                    />
                    <GenreList title="Thể loại Hot" />
                </div>

                {continueWatching.length > 0 && (
                    <section>
                        <h2 className="text-lg font-bold text-[var(--text-primary)] mb-4">
                            {t.continueWatching}
                        </h2>
                        <div className="grid grid-cols-2 sm:grid-cols-4 xl:grid-cols-6 gap-3 sm:gap-4">
                            {continueWatching.map((movie, idx) => (
                                <div
                                    key={`${movie.id}-${idx}`}
                                    onClick={() => handleNavigate(movie.slug)}
                                    className="group cursor-pointer"
                                >
                                    <div className="relative aspect-[2/3] rounded-2xl overflow-hidden bg-[var(--bg-tertiary)]">
                                        <img
                                            src={movie.thumbnail || movie.backdrop || ''}
                                            alt={movie.title}
                                            className="w-full h-full object-cover group-hover:scale-[1.03] transition-transform duration-300"
                                            loading="lazy"
                                        />
                                        {movie.currentEpisode && (
                                            <div className="absolute top-2 left-2 bg-[var(--accent)] text-[var(--accent-contrast)] text-[11px] font-semibold px-2 py-0.5 rounded-md tabular-nums">
                                                Tập {movie.currentEpisode}
                                            </div>
                                        )}
                                        {movie.watchedTimestamp && movie.duration && movie.duration > 0 && (
                                            <div className="absolute bottom-0 left-0 right-0 h-1 bg-black/50">
                                                <div
                                                    className="h-full bg-[var(--accent)]"
                                                    style={{ width: `${Math.min(100, (movie.watchedTimestamp / movie.duration) * 100)}%` }}
                                                />
                                            </div>
                                        )}
                                    </div>
                                    <p className="text-xs font-semibold text-[var(--text-primary)] mt-2 truncate group-hover:text-[var(--accent)] transition-colors">{movie.title}</p>
                                    {movie.year && <p className="text-xs text-[var(--text-muted)] tabular-nums">{movie.year}</p>}
                                </div>
                            ))}
                        </div>
                    </section>
                )}

                {recommendations.length > 0 && (
                    <section>
                        {recommendations.map(rec => (
                            <div key={rec.id} className="mb-6">
                                <h2 className="text-lg font-bold text-[var(--text-primary)] mb-4">{rec.title}</h2>
                                <div className="grid grid-cols-2 sm:grid-cols-4 xl:grid-cols-6 gap-3 sm:gap-4">
                                    {trendingMovies.slice(0, 6).map((movie, idx) => (
                                        <div
                                            key={`${movie.id}-${idx}`}
                                            onClick={() => handleNavigate(movie.slug)}
                                            className="group cursor-pointer"
                                        >
                                            <div className="relative aspect-[2/3] rounded-2xl overflow-hidden bg-[var(--bg-tertiary)]">
                                                <img
                                                    src={movie.thumbnail || movie.backdrop || ''}
                                                    alt={movie.title}
                                                    className="w-full h-full object-cover group-hover:scale-[1.03] transition-transform duration-300"
                                                    loading="lazy"
                                                />
                                                {movie.quality && (
                                                    <div className="absolute top-2 right-2 bg-[var(--accent)] text-[var(--accent-contrast)] text-[11px] font-semibold px-2 py-0.5 rounded-md">
                                                        {movie.quality}
                                                    </div>
                                                )}
                                            </div>
                                            <p className="text-xs font-semibold text-[var(--text-primary)] mt-2 truncate group-hover:text-[var(--accent)] transition-colors">{movie.title}</p>
                                            {movie.year && <p className="text-xs text-[var(--text-muted)] tabular-nums">{movie.year}</p>}
                                        </div>
                                    ))}
                                </div>
                            </div>
                        ))}
                    </section>
                )}
            </div>
        </Layout>
    );
};
