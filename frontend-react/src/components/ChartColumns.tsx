import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Clapperboard, HeartHandshake, FolderPlus, ChevronRight } from 'lucide-react';
import type { Movie } from '../types';
import { GENRES } from '../constants';
import { useLang } from '../context/LanguageContext';
import {
    fetchCatalog,
    getCachedCatalog,
    getProxiedImageUrl,
    prefetchMovieDetail,
    seedMoviePreview,
} from '../services/cache';

interface ChartColumn {
    id: string;
    titleKey: 'chartTrending' | 'chartFavorite' | 'chartHotGenre';
    icon: typeof Clapperboard;
    link: string;
}

const COLUMNS: ChartColumn[] = [
    { id: 'trending', titleKey: 'chartTrending', icon: Clapperboard, link: '/?category=phim-le' },
    { id: 'favorite', titleKey: 'chartFavorite', icon: HeartHandshake, link: '/?category=phim-bo' },
    { id: 'hot-genre', titleKey: 'chartHotGenre', icon: FolderPlus, link: '/danh-sach' },
];

export const ChartColumns = () => {
    const { t, lang } = useLang();
    const [movies, setMovies] = useState<Record<string, Movie[]>>(() => {
        const init: Record<string, Movie[]> = {};
        const le = getCachedCatalog('/api/videos/home?category=phim-le&limit=10');
        const bo = getCachedCatalog('/api/videos/home?category=phim-bo&limit=10');
        if (le) init.trending = [...le].sort((a, b) => (b.year || 0) - (a.year || 0)).slice(0, 10);
        if (bo) init.favorite = [...bo].sort((a, b) => (b.year || 0) - (a.year || 0)).slice(0, 10);
        return init;
    });
    const [genreSamples, setGenreSamples] = useState<Record<string, string>>(() => {
        const init: Record<string, string> = {};
        GENRES.slice(0, 10).forEach((g) => {
            const cached = getCachedCatalog(`/api/videos/home?category=${g.id}&limit=1`);
            if (cached && cached.length > 0) init[g.id] = cached[0].title;
        });
        return init;
    });

    useEffect(() => {
        let cancelled = false;

        const fetchColumn = async (key: string, category: string) => {
            try {
                const endpoint = `/api/videos/home?category=${category}&limit=10`;
                const data = await fetchCatalog(endpoint, {
                    onRevalidate: (fresh) => {
                        if (!cancelled) {
                            const sorted = [...fresh].sort((a, b) => (b.year || 0) - (a.year || 0));
                            setMovies(prev => ({ ...prev, [key]: sorted.slice(0, 10) }));
                        }
                    },
                });
                if (!cancelled && Array.isArray(data)) {
                    const sorted = [...data].sort((a, b) => (b.year || 0) - (a.year || 0));
                    setMovies(prev => ({ ...prev, [key]: sorted.slice(0, 10) }));
                }
            } catch { /* ignore */ }
        };

        const fetchGenreSamples = async () => {
            const results = await Promise.allSettled(
                GENRES.slice(0, 10).map(async (g) => {
                    const data = await fetchCatalog(`/api/videos/home?category=${g.id}&limit=1`);
                    return Array.isArray(data) && data.length > 0 ? { id: g.id, title: data[0].title } : null;
                })
            );
            if (cancelled) return;
            const samples: Record<string, string> = {};
            results.forEach((r) => {
                if (r.status === 'fulfilled' && r.value) samples[r.value.id] = r.value.title;
            });
            setGenreSamples(samples);
        };

        fetchColumn('trending', 'phim-le');
        fetchColumn('favorite', 'phim-bo');
        // Defer non-critical genre sample lookups so Hero + above-the-fold rows saturate first
        const genreTimer = setTimeout(() => {
            if (!cancelled) fetchGenreSamples();
        }, 350);
        return () => {
            cancelled = true;
            clearTimeout(genreTimer);
        };
    }, []);

    const renderChartItems = (list: Movie[] | undefined) => {
        if (!list) {
            return (
                <div className="text-xs text-[var(--text-muted)] py-6 text-center">{t.loading}</div>
            );
        }
        if (list.length === 0) {
            return (
                <div className="text-xs text-[var(--text-muted)] py-6 text-center">No active media source configured</div>
            );
        }
        return list.map((m, i) => (
            <Link
                key={`${m.id}-${i}`}
                to={`/phim/${m.slug}`}
                state={{ movie: m }}
                tabIndex={0}
                onPointerEnter={() => prefetchMovieDetail(m.slug, m)}
                onPointerDown={() => { seedMoviePreview(m); prefetchMovieDetail(m.slug, m); }}
                className="flex items-center gap-3 min-h-[48px] py-1.5 group/item rounded-xl hover:bg-[var(--bg-tertiary)]/80 px-2 -mx-2 transition-colors"
            >
                <span className="text-[var(--text-dim)] font-semibold text-sm w-5 text-center shrink-0 tabular-nums">
                    {i + 1}
                </span>
                {m.thumbnail && (
                    <img
                        src={getProxiedImageUrl(m.thumbnail, 80)}
                        alt=""
                        loading="lazy"
                        className="w-7 h-10 object-cover rounded-md shrink-0 bg-[var(--bg-tertiary)] border border-[var(--border-subtle)]"
                    />
                )}
                <span className="text-[var(--text-primary)] flex-1 truncate text-sm font-medium group-hover/item:text-[var(--accent)] transition-colors">
                    {m.title}
                </span>
                {m.quality && (
                    <span className="text-[11px] font-medium px-2 py-0.5 rounded-md bg-[var(--bg-tertiary)] text-[var(--text-secondary)] shrink-0">
                        {m.quality}
                    </span>
                )}
            </Link>
        ));
    };

    const renderGenreItems = () => (
        GENRES.slice(0, 10).map((g, i) => (
            <Link
                key={g.id}
                to={`/?category=${g.id}`}
                tabIndex={0}
                className="flex items-center gap-3 min-h-[48px] py-1.5 group/item rounded-xl hover:bg-[var(--bg-tertiary)]/80 px-2 -mx-2 transition-colors"
            >
                <span className="text-[var(--text-dim)] font-semibold text-sm w-5 text-center shrink-0 tabular-nums">
                    {i + 1}
                </span>
                <span className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full bg-[var(--accent-bg)] text-[var(--accent)] text-xs font-semibold shrink-0">
                    <g.icon size={12} />
                    <span>{lang === 'vi' ? g.vi : g.en}</span>
                </span>
                {genreSamples[g.id] && (
                    <span className="text-[var(--text-secondary)] truncate text-xs flex-1 min-w-0 group-hover/item:text-[var(--text-primary)] transition-colors">
                        {genreSamples[g.id]}
                    </span>
                )}
            </Link>
        ))
    );

    return (
        <section className="px-4 sm:px-6 lg:px-10">
            <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4 sm:gap-5">
                {COLUMNS.map(col => (
                    <div
                        key={col.id}
                        className="rounded-2xl p-4 sm:p-5 border border-[var(--border-subtle)] bg-[var(--bg-secondary)]"
                    >
                        <div className="flex items-center gap-2.5 mb-3 pb-2.5 border-b border-[var(--separator)]">
                            <col.icon size={17} className="text-[var(--accent)] shrink-0" />
                            <h3 className="text-[var(--text-primary)] font-semibold text-sm flex-1">
                                {t[col.titleKey]}
                            </h3>
                            <Link
                                to={col.link}
                                tabIndex={0}
                                className="inline-flex items-center gap-0.5 text-xs font-medium text-[var(--text-muted)] hover:text-[var(--accent)] transition-colors shrink-0"
                            >
                                <span>{t.viewMore}</span>
                                <ChevronRight size={13} />
                            </Link>
                        </div>
                        <div className="flex flex-col">
                            {col.id === 'hot-genre' ? renderGenreItems() : renderChartItems(movies[col.id])}
                        </div>
                    </div>
                ))}
            </div>
        </section>
    );
};
