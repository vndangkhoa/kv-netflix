import React, { useState, useEffect } from 'react';
import { useLocation, useParams } from 'react-router-dom';
import { ChevronRight, ChevronLeft, SlidersHorizontal, RotateCcw } from 'lucide-react';
import { Layout } from '../components/Layout';
import { MovieCard } from '../components/MovieCard';
import { useLang } from '../context/LanguageContext';
import type { Movie } from '../types';
import { fetchCatalog, getCachedCatalog } from '../services/cache';

const SORT_OPTIONS = [
    { id: 'update', label: 'Mới cập nhật' },
    { id: 'created', label: 'Thời gian đăng' },
    { id: 'year', label: 'Năm sản xuất' },
    { id: 'views', label: 'Lượt xem' },
    { id: 'rating', label: 'Điểm đánh giá' },
];

const FORMAT_OPTIONS = [
    { id: 'all', label: 'Tất cả' },
    { id: 'phim-le', label: 'Phim Lẻ' },
    { id: 'phim-bo', label: 'Phim Bộ' },
    { id: 'hoat-hinh', label: 'Hoạt Hình' },
    { id: 'tv-shows', label: 'TV Shows' },
];

const GENRE_OPTIONS = [
    { id: 'all', label: 'Tất cả' },
    { id: 'hanh-dong', label: 'Hành Động' },
    { id: 'co-trang', label: 'Cổ Trang' },
    { id: 'chien-tranh', label: 'Chiến Tranh' },
    { id: 'vien-tuong', label: 'Viễn Tưởng' },
    { id: 'kinh-di', label: 'Kinh Dị' },
    { id: 'tai-lieu', label: 'Tài Liệu' },
    { id: 'bi-an', label: 'Bí Ẩn' },
    { id: 'tinh-cam', label: 'Tình Cảm' },
    { id: 'tam-ly', label: 'Tâm Lý' },
    { id: 'the-thao', label: 'Thể Thao' },
    { id: 'phi-luu', label: 'Phiêu Lưu' },
    { id: 'am-nhac', label: 'Âm Nhạc' },
    { id: 'gia-dinh', label: 'Gia Đình' },
    { id: 'hai-huoc', label: 'Hài Hước' },
    { id: 'hinh-su', label: 'Hình Sự' },
    { id: 'vo-thuat', label: 'Võ Thuật' },
    { id: 'khoa-hoc', label: 'Khoa Học' },
    { id: 'than-thoai', label: 'Thần Thoại' },
    { id: 'chinh-kich', label: 'Chính Kịch' },
];

const COUNTRY_OPTIONS = [
    { id: 'all', label: 'Tất cả' },
    { id: 'trung-quoc', label: 'Trung Quốc' },
    { id: 'han-quoc', label: 'Hàn Quốc' },
    { id: 'nhat-ban', label: 'Nhật Bản' },
    { id: 'au-my', label: 'Âu Mỹ' },
    { id: 'thai-lan', label: 'Thái Lan' },
    { id: 'dai-loan', label: 'Đài Loan' },
    { id: 'an-do', label: 'Ấn Độ' },
    { id: 'viet-nam', label: 'Việt Nam' },
    { id: 'hong-kong', label: 'Hồng Kông' },
];

const YEAR_OPTIONS = [
    { id: 'all', label: 'Tất cả' },
    { id: '2026', label: '2026' },
    { id: '2025', label: '2025' },
    { id: '2024', label: '2024' },
    { id: '2023', label: '2023' },
    { id: '2022', label: '2022' },
    { id: '2021', label: '2021' },
    { id: '2020', label: '2020' },
    { id: '2019', label: '2019' },
    { id: '2018', label: '2018' },
    { id: '2017', label: '2017' },
    { id: '2016', label: '2016' },
    { id: '2015', label: '2015' },
    { id: 'truoc-2015', label: 'Trước 2015' },
];

export const CatalogPage: React.FC = () => {
    const location = useLocation();
    const params = useParams<{ slug?: string }>();
    const { lang } = useLang();
    const isVi = lang === 'vi';

    const isMoviesRoute = location.pathname.includes('/phim-le');
    const isSeriesRoute = location.pathname.includes('/phim-bo');
    const isAnimeRoute = location.pathname.includes('/hoat-hinh');
    const isTVRoute = location.pathname.includes('/tv-shows');
    const isGenreRoute = location.pathname.includes('/the-loai');
    const isCountryRoute = location.pathname.includes('/quoc-gia');

    const [selectedSort, setSelectedSort] = useState('update');
    const [selectedFormat, setSelectedFormat] = useState(
        isMoviesRoute ? 'phim-le' : isSeriesRoute ? 'phim-bo' : isAnimeRoute ? 'hoat-hinh' : isTVRoute ? 'tv-shows' : 'all'
    );
    const [selectedGenre, setSelectedGenre] = useState(isGenreRoute && params.slug ? params.slug : 'all');
    const [selectedCountry, setSelectedCountry] = useState(isCountryRoute && params.slug ? params.slug : 'all');
    const [selectedYear, setSelectedYear] = useState('all');

    const [page, setPage] = useState(1);
    const [pageInput, setPageInput] = useState('1');
    const [filterOpen, setFilterOpen] = useState(false);
    const [movies, setMovies] = useState<Movie[]>([]);
    const [loading, setLoading] = useState(true);

    useEffect(() => {
        if (isMoviesRoute) setSelectedFormat('phim-le');
        else if (isSeriesRoute) setSelectedFormat('phim-bo');
        else if (isAnimeRoute) setSelectedFormat('hoat-hinh');
        else if (isTVRoute) setSelectedFormat('tv-shows');

        if (isGenreRoute && params.slug) setSelectedGenre(params.slug);
        if (isCountryRoute && params.slug) setSelectedCountry(params.slug);
        setPage(1);
        setPageInput('1');
    }, [location.pathname, params.slug, isMoviesRoute, isSeriesRoute, isAnimeRoute, isTVRoute, isGenreRoute, isCountryRoute]);

    useEffect(() => {
        let isMounted = true;
        window.scrollTo({ top: 0, behavior: 'smooth' });

        let categoryParam = '';
        if (selectedGenre !== 'all') categoryParam = selectedGenre;
        else if (selectedFormat !== 'all') categoryParam = selectedFormat;
        else if (selectedCountry !== 'all') categoryParam = selectedCountry;

        const endpoint = categoryParam
            ? `/api/videos/home?category=${categoryParam}&page=${page}`
            : `/api/videos/home?page=${page}`;

        const applyCatalogData = (data: Movie[]) => {
            if (!isMounted) return;
            if (Array.isArray(data)) {
                let result = [...data];
                if (selectedYear !== 'all') {
                    if (selectedYear === 'truoc-2015') {
                        result = result.filter(m => (m.year || 0) < 2015);
                    } else {
                        const y = parseInt(selectedYear);
                        result = result.filter(m => m.year === y);
                    }
                }
                if (selectedSort === 'year') {
                    result.sort((a, b) => (b.year || 0) - (a.year || 0));
                } else if (selectedSort === 'rating') {
                    result.sort((a, b) => parseFloat(b.rating || '0') - parseFloat(a.rating || '0'));
                }
                setMovies(result);
            } else {
                setMovies([]);
            }
        };

        const cached = getCachedCatalog(endpoint);
        if (cached) {
            applyCatalogData(cached);
            setLoading(false);
        } else {
            setLoading(true);
        }

        const loadCatalog = async () => {
            try {
                const data = await fetchCatalog(endpoint, {
                    onRevalidate: (fresh) => applyCatalogData(fresh),
                });
                applyCatalogData(data);
            } catch (err) {
                console.error('Failed to load catalog movies:', err);
                if (isMounted && !cached) setMovies([]);
            } finally {
                if (isMounted) setLoading(false);
            }
        };

        loadCatalog();
        return () => { isMounted = false; };
    }, [selectedFormat, selectedGenre, selectedCountry, selectedYear, selectedSort, page]);

    const getPageTitle = () => {
        if (selectedGenre !== 'all') {
            const found = GENRE_OPTIONS.find(g => g.id === selectedGenre);
            return found ? `Phim ${found.label}` : (isVi ? 'Danh sách phim' : 'Catalog');
        }
        if (selectedCountry !== 'all') {
            const found = COUNTRY_OPTIONS.find(c => c.id === selectedCountry);
            return found ? `Phim ${found.label}` : (isVi ? 'Danh sách phim' : 'Catalog');
        }
        if (selectedFormat === 'phim-le') return isVi ? 'Phim Lẻ Mới Cập Nhật' : 'Feature Movies';
        if (selectedFormat === 'phim-bo') return isVi ? 'Phim Bộ Mới Cập Nhật' : 'TV Series';
        if (selectedFormat === 'hoat-hinh') return isVi ? 'Phim Hoạt Hình' : 'Animation';
        if (selectedFormat === 'tv-shows') return 'TV Shows';
        return isVi ? 'Khám Phá Thư Viện' : 'Browse Catalog';
    };

    const activeFilterCount =
        (selectedFormat !== 'all' ? 1 : 0) +
        (selectedGenre !== 'all' ? 1 : 0) +
        (selectedCountry !== 'all' ? 1 : 0) +
        (selectedYear !== 'all' ? 1 : 0) +
        (selectedSort !== 'update' ? 1 : 0);

    const resetFilters = () => {
        setSelectedGenre('all');
        setSelectedCountry('all');
        setSelectedYear('all');
        setSelectedFormat('all');
        setSelectedSort('update');
        setPage(1);
        setPageInput('1');
    };

    const handlePageJump = (e: React.FormEvent) => {
        e.preventDefault();
        const p = parseInt(pageInput);
        if (!isNaN(p) && p > 0) setPage(p);
    };

    return (
        <Layout>
            <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-10 py-6 space-y-6">
                {/* Header */}
                <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-b border-[var(--separator)] pb-5">
                    <div className="space-y-1">
                        <h1 className="text-2xl sm:text-3xl font-bold tracking-tight text-[var(--text-primary)]">
                            {getPageTitle()}
                        </h1>
                        <p className="text-sm text-[var(--text-muted)]">
                            {isVi
                                ? 'Kho phim tuyển chọn chất lượng cao, lọc nhanh theo thể loại, quốc gia và năm.'
                                : 'Curated high-definition cinema & series catalog across connected sources.'}
                        </p>
                    </div>

                    <div className="flex items-center gap-2 self-start sm:self-auto">
                        {activeFilterCount > 0 && (
                            <button
                                type="button"
                                onClick={resetFilters}
                                className="min-h-[44px] inline-flex items-center gap-1.5 px-3.5 py-2 rounded-full bg-[var(--bg-secondary)] hover:bg-[var(--bg-tertiary)] border border-[var(--border-subtle)] text-xs font-semibold text-[var(--text-secondary)] transition-colors"
                            >
                                <RotateCcw size={14} />
                                <span>{isVi ? 'Đặt lại' : 'Reset'}</span>
                            </button>
                        )}
                        <button
                            type="button"
                            onClick={() => setFilterOpen(v => !v)}
                            aria-expanded={filterOpen}
                            className="min-h-[44px] inline-flex items-center gap-2 px-4 py-2 bg-[var(--bg-secondary)] hover:bg-[var(--bg-tertiary)] text-xs sm:text-sm font-semibold text-[var(--text-primary)] rounded-full border border-[var(--border-subtle)] transition-colors"
                        >
                            <SlidersHorizontal className="w-4 h-4 text-[var(--accent)]" />
                            <span>{filterOpen ? (isVi ? 'Ẩn bộ lọc' : 'Hide Filters') : (isVi ? 'Bộ lọc' : 'Filters')}</span>
                            {activeFilterCount > 0 && (
                                <span className="px-1.5 py-0.5 rounded-full bg-[var(--accent)] text-[var(--accent-contrast)] text-[11px] font-bold tabular-nums">
                                    {activeFilterCount}
                                </span>
                            )}
                        </button>
                    </div>
                </div>

                {/* Format Segmented Quick Bar */}
                <div className="overflow-x-auto scrollbar-hide">
                    <div className="inline-flex items-center gap-1.5 p-1 rounded-2xl bg-[var(--bg-secondary)] border border-[var(--border-subtle)] min-w-max">
                        {FORMAT_OPTIONS.map((opt) => {
                            const active = selectedFormat === opt.id;
                            return (
                                <button
                                    key={opt.id}
                                    type="button"
                                    onClick={() => { setSelectedFormat(opt.id); setPage(1); }}
                                    className={`min-h-[38px] px-4 py-1.5 rounded-xl text-xs font-semibold transition-colors ${
                                        active
                                            ? 'bg-[var(--accent)] text-[var(--accent-contrast)]'
                                            : 'text-[var(--text-secondary)] hover:text-[var(--text-primary)]'
                                    }`}
                                >
                                    {opt.label}
                                </button>
                            );
                        })}
                    </div>
                </div>

                {/* Collapsible Apple Grouped Filter Matrix */}
                {filterOpen && (
                    <div className="bg-[var(--bg-secondary)] rounded-2xl p-4 sm:p-6 border border-[var(--border-subtle)] divide-y divide-[var(--separator)] animate-fade-in text-xs">
                        {[
                            { label: isVi ? 'Sắp xếp' : 'Sort', options: SORT_OPTIONS, value: selectedSort, onChange: setSelectedSort },
                            { label: isVi ? 'Thể loại' : 'Genre', options: GENRE_OPTIONS, value: selectedGenre, onChange: setSelectedGenre },
                            { label: isVi ? 'Quốc gia' : 'Country', options: COUNTRY_OPTIONS, value: selectedCountry, onChange: setSelectedCountry },
                            { label: isVi ? 'Năm' : 'Year', options: YEAR_OPTIONS, value: selectedYear, onChange: setSelectedYear },
                        ].map((row, idx) => (
                            <div key={row.label} className={`flex flex-col sm:flex-row sm:items-start gap-2.5 ${idx === 0 ? 'pb-4' : 'py-4 last:pb-0'}`}>
                                <span className="text-[var(--text-muted)] font-semibold uppercase tracking-wider sm:w-24 shrink-0 sm:pt-2">
                                    {row.label}
                                </span>
                                <div className="flex items-center gap-1.5 flex-wrap flex-1">
                                    {row.options.map(opt => (
                                        <button
                                            key={opt.id}
                                            type="button"
                                            onClick={() => { row.onChange(opt.id); setPage(1); }}
                                            className={`min-h-[36px] px-3 py-1.5 rounded-full font-medium transition-colors ${
                                                row.value === opt.id
                                                    ? 'bg-[var(--accent)] text-[var(--accent-contrast)] font-semibold'
                                                    : 'bg-[var(--bg-tertiary)]/70 text-[var(--text-secondary)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-elevated)]'
                                            }`}
                                        >
                                            {opt.label}
                                        </button>
                                    ))}
                                </div>
                            </div>
                        ))}
                    </div>
                )}

                {/* Movies Grid — Even columns for foldable hinge symmetry */}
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
                ) : movies.length > 0 ? (
                    <div className="grid grid-cols-2 sm:grid-cols-4 xl:grid-cols-6 gap-3 sm:gap-4">
                        {movies.map(movie => (
                            <MovieCard key={movie.id || movie.slug} movie={movie} linkTo="detail" />
                        ))}
                    </div>
                ) : (
                    <div className="bg-[var(--bg-secondary)] rounded-2xl p-12 text-center border border-[var(--border-subtle)] my-8">
                        <p className="text-[var(--text-muted)] text-sm">
                            {isVi ? 'Không tìm thấy phim phù hợp với bộ lọc hiện tại.' : 'No titles match the current filters.'}
                        </p>
                        <button
                            type="button"
                            onClick={resetFilters}
                            className="mt-4 min-h-[44px] px-5 py-2 bg-[var(--accent)] text-[var(--accent-contrast)] font-semibold text-xs rounded-full"
                        >
                            {isVi ? 'Đặt lại bộ lọc' : 'Reset Filters'}
                        </button>
                    </div>
                )}

                {/* Pagination */}
                {!loading && movies.length > 0 && (
                    <div className="flex flex-col sm:flex-row items-center justify-center gap-4 pt-6 border-t border-[var(--separator)] text-xs tabular-nums">
                        <div className="flex items-center gap-1.5">
                            <button
                                type="button"
                                onClick={() => setPage(p => Math.max(1, p - 1))}
                                disabled={page === 1}
                                className="min-w-[44px] min-h-[44px] flex items-center justify-center rounded-full bg-[var(--bg-secondary)] text-[var(--text-primary)] hover:bg-[var(--bg-tertiary)] border border-[var(--border-subtle)] disabled:opacity-35 disabled:cursor-not-allowed transition-colors"
                                aria-label="Previous page"
                            >
                                <ChevronLeft className="w-4 h-4" />
                            </button>

                            {[Math.max(1, page - 2), Math.max(1, page - 1), page, page + 1, page + 2]
                                .filter((p, idx, arr) => arr.indexOf(p) === idx && p > 0)
                                .map(p => (
                                    <button
                                        key={p}
                                        type="button"
                                        onClick={() => setPage(p)}
                                        className={`min-w-[40px] min-h-[40px] rounded-full font-semibold transition-colors ${
                                            p === page
                                                ? 'bg-[var(--accent)] text-[var(--accent-contrast)]'
                                                : 'bg-[var(--bg-secondary)] text-[var(--text-secondary)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-tertiary)] border border-[var(--border-subtle)]'
                                        }`}
                                    >
                                        {p}
                                    </button>
                                ))}

                            <button
                                type="button"
                                onClick={() => setPage(p => p + 1)}
                                className="min-w-[44px] min-h-[44px] flex items-center justify-center rounded-full bg-[var(--bg-secondary)] text-[var(--text-primary)] hover:bg-[var(--bg-tertiary)] border border-[var(--border-subtle)] transition-colors"
                                aria-label="Next page"
                            >
                                <ChevronRight className="w-4 h-4" />
                            </button>
                        </div>

                        <form onSubmit={handlePageJump} className="flex items-center gap-2">
                            <span className="text-[var(--text-muted)]">{isVi ? 'Đến trang:' : 'Go to:'}</span>
                            <input
                                type="number"
                                min="1"
                                value={pageInput}
                                onChange={(e) => setPageInput(e.target.value)}
                                className="w-16 min-h-[38px] bg-[var(--bg-secondary)] border border-[var(--border-primary)] rounded-xl px-2 py-1 text-center text-[var(--text-primary)] focus:outline-none focus:border-[var(--accent)]"
                            />
                            <button
                                type="submit"
                                className="min-h-[38px] px-4 py-1 bg-[var(--bg-secondary)] hover:bg-[var(--accent)] hover:text-[var(--accent-contrast)] text-[var(--text-primary)] rounded-full border border-[var(--border-subtle)] font-semibold transition-colors"
                            >
                                {isVi ? 'Đi' : 'Go'}
                            </button>
                        </form>
                    </div>
                )}
            </div>
        </Layout>
    );
};

export default CatalogPage;
