import React, { useState, useEffect, useRef, useCallback } from 'react';
import { useNavigate } from 'react-router-dom';
import { Search, X, ArrowUpRight, Film } from 'lucide-react';
import { GENRES } from '../constants';
import { useLang } from '../context/LanguageContext';
import { registerWebOSBackHandler } from '../hooks/useWebOS';
import type { Movie } from '../types';

interface SearchSheetProps {
    isOpen: boolean;
    onClose: () => void;
}

const getRawImageUrl = (url?: string) => {
    if (!url) return '';
    let clean = url;
    if (clean.includes('{') && clean.includes('}')) {
        try {
            const parsed = JSON.parse(clean.substring(clean.indexOf('{'), clean.lastIndexOf('}') + 1));
            clean = parsed.original || parsed.poster || parsed.resize || clean;
        } catch { /* ignore */ }
    }
    if (clean.startsWith('//')) return `https:${clean}`;
    if (!clean.startsWith('http')) return `https://${clean}`;
    return clean;
};

export const SearchSheet: React.FC<SearchSheetProps> = ({ isOpen, onClose }) => {
    const [query, setQuery] = useState('');
    const [suggestions, setSuggestions] = useState<Movie[]>([]);
    const [loading, setLoading] = useState(false);
    const [highlightIdx, setHighlightIdx] = useState(-1);
    const inputRef = useRef<HTMLInputElement>(null);
    const debounceRef = useRef<ReturnType<typeof setTimeout> | null>(null);
    const navigate = useNavigate();
    const { lang } = useLang();
    const isVi = lang === 'vi';

    const fetchSuggestions = useCallback(async (q: string) => {
        if (!q.trim()) {
            setSuggestions([]);
            setLoading(false);
            return;
        }
        setLoading(true);
        try {
            const res = await fetch(`/api/videos/search?q=${encodeURIComponent(q.trim())}`);
            if (res.ok) {
                const data: Movie[] = (await res.json()) || [];
                data.sort((a, b) => (b.year || 0) - (a.year || 0));
                setSuggestions(data.slice(0, 8));
            }
        } catch {
            setSuggestions([]);
        } finally {
            setLoading(false);
        }
    }, []);

    useEffect(() => {
        if (!isOpen) return;
        document.body.style.overflow = 'hidden';
        const timer = setTimeout(() => inputRef.current?.focus(), 60);
        const onKey = (e: KeyboardEvent) => {
            if (e.key === 'Escape') onClose();
        };
        document.addEventListener('keydown', onKey);
        const unregister = registerWebOSBackHandler(() => {
            onClose();
            return true;
        });
        return () => {
            clearTimeout(timer);
            document.body.style.overflow = '';
            document.removeEventListener('keydown', onKey);
            unregister();
        };
    }, [isOpen, onClose]);

    const handleInputChange = (val: string) => {
        setQuery(val);
        setHighlightIdx(-1);
        if (debounceRef.current) clearTimeout(debounceRef.current);
        if (!val.trim()) {
            setSuggestions([]);
            setLoading(false);
            return;
        }
        debounceRef.current = setTimeout(() => fetchSuggestions(val), 240);
    };

    const submitSearch = (targetQuery: string) => {
        const trimmed = targetQuery.trim();
        if (!trimmed) return;
        navigate(`/?q=${encodeURIComponent(trimmed)}`);
        onClose();
        setQuery('');
        setSuggestions([]);
    };

    const handleSelectMovie = (movie: Movie) => {
        navigate(`/phim/${movie.slug}`);
        onClose();
        setQuery('');
        setSuggestions([]);
    };

    const handleKeyDown = (e: React.KeyboardEvent) => {
        if (suggestions.length === 0) return;
        if (e.key === 'ArrowDown') {
            e.preventDefault();
            setHighlightIdx(prev => (prev < suggestions.length - 1 ? prev + 1 : 0));
        } else if (e.key === 'ArrowUp') {
            e.preventDefault();
            setHighlightIdx(prev => (prev > 0 ? prev - 1 : suggestions.length - 1));
        } else if (e.key === 'Enter' && highlightIdx >= 0) {
            e.preventDefault();
            handleSelectMovie(suggestions[highlightIdx]);
        }
    };

    if (!isOpen) return null;

    return (
        <div
            className="fixed inset-0 z-[100] flex items-start justify-center pt-4 sm:pt-16 px-3 sm:px-6 safe-area-top"
            role="dialog"
            aria-modal="true"
            aria-label={isVi ? 'Tìm kiếm phim' : 'Search movies'}
        >
            <div
                className="fixed inset-0 bg-[var(--bg-overlay)] animate-fade-in-backdrop"
                onClick={onClose}
            />

            <div className="relative w-full max-w-2xl liquid-glass rounded-3xl overflow-hidden animate-sheet-up z-10">
                {/* Search input header */}
                <form
                    onSubmit={(e) => { e.preventDefault(); submitSearch(query); }}
                    className="flex items-center gap-3 px-4 py-3 border-b border-[var(--separator)]"
                >
                    <Search className="w-5 h-5 text-[var(--accent)] shrink-0" />
                    <input
                        ref={inputRef}
                        type="text"
                        value={query}
                        onChange={(e) => handleInputChange(e.target.value)}
                        onKeyDown={handleKeyDown}
                        placeholder={isVi ? 'Tìm kiếm phim, bộ, diễn viên...' : 'Search movies, series, cast...'}
                        className="flex-1 min-w-0 bg-transparent text-[15px] text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none py-1.5"
                    />
                    {query && (
                        <button
                            type="button"
                            onClick={() => handleInputChange('')}
                            className="min-w-[36px] min-h-[36px] flex items-center justify-center rounded-full text-[var(--text-muted)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-tertiary)] transition-colors"
                            aria-label="Clear search"
                        >
                            <X className="w-4 h-4" />
                        </button>
                    )}
                    <button
                        type="button"
                        onClick={onClose}
                        className="min-w-[44px] min-h-[44px] px-3 rounded-full text-xs font-semibold text-[var(--text-secondary)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-tertiary)] transition-colors"
                    >
                        {isVi ? 'Đóng' : 'Done'}
                    </button>
                </form>

                {/* Results or Quick Genre Discovery */}
                <div className="max-h-[65vh] overflow-y-auto p-3 sm:p-4">
                    {!query.trim() ? (
                        <div className="space-y-3">
                            <p className="text-xs font-semibold uppercase tracking-wider text-[var(--text-muted)] px-1">
                                {isVi ? 'Thể loại phổ biến' : 'Popular Genres'}
                            </p>
                            <div className="flex flex-wrap gap-2">
                                {GENRES.slice(0, 12).map((g) => {
                                    const Icon = g.icon;
                                    return (
                                        <button
                                            key={g.id}
                                            type="button"
                                            onClick={() => {
                                                navigate(`/?category=${g.id}`);
                                                onClose();
                                            }}
                                            className="min-h-[40px] inline-flex items-center gap-2 px-3.5 py-2 rounded-full bg-[var(--bg-secondary)] hover:bg-[var(--bg-elevated)] border border-[var(--border-subtle)] text-xs font-medium text-[var(--text-primary)] transition-colors"
                                        >
                                            <Icon size={14} className="text-[var(--accent)]" />
                                            <span>{isVi ? g.vi : g.en}</span>
                                        </button>
                                    );
                                })}
                            </div>
                        </div>
                    ) : loading ? (
                        <div className="py-10 flex items-center justify-center">
                            <div className="w-6 h-6 border-2 border-[var(--accent)] border-t-transparent rounded-full animate-spin" />
                        </div>
                    ) : suggestions.length > 0 ? (
                        <div className="space-y-1">
                            {suggestions.map((movie, idx) => {
                                const thumb = getRawImageUrl(movie.thumbnail || movie.backdrop);
                                return (
                                    <button
                                        key={`${movie.id}-${idx}`}
                                        type="button"
                                        onClick={() => handleSelectMovie(movie)}
                                        onMouseEnter={() => setHighlightIdx(idx)}
                                        className={`w-full flex items-center gap-3 p-2 rounded-2xl text-left transition-colors ${
                                            idx === highlightIdx
                                                ? 'bg-[var(--bg-elevated)]'
                                                : 'hover:bg-[var(--bg-secondary)]'
                                        }`}
                                    >
                                        <div className="w-10 h-14 rounded-lg overflow-hidden bg-[var(--bg-tertiary)] shrink-0 flex items-center justify-center border border-[var(--border-subtle)]">
                                            {thumb ? (
                                                <img
                                                    src={`/api/images/proxy?url=${encodeURIComponent(thumb)}&width=120`}
                                                    alt=""
                                                    className="w-full h-full object-cover"
                                                    loading="lazy"
                                                />
                                            ) : (
                                                <Film className="w-4 h-4 text-[var(--text-dim)]" />
                                            )}
                                        </div>
                                        <div className="flex-1 min-w-0">
                                            <p className="text-sm font-semibold text-[var(--text-primary)] truncate">
                                                {movie.title}
                                            </p>
                                            <div className="flex items-center gap-2 text-xs text-[var(--text-muted)] mt-0.5 tabular-nums">
                                                {movie.year && <span>{movie.year}</span>}
                                                {movie.quality && (
                                                    <span className="px-1.5 py-0.5 rounded bg-[var(--bg-tertiary)] text-[11px] font-medium text-[var(--text-secondary)]">
                                                        {movie.quality}
                                                    </span>
                                                )}
                                            </div>
                                        </div>
                                        <ArrowUpRight className="w-4 h-4 text-[var(--text-dim)] shrink-0" />
                                    </button>
                                );
                            })}
                            <button
                                type="button"
                                onClick={() => submitSearch(query)}
                                className="w-full mt-2 min-h-[44px] flex items-center justify-center gap-2 rounded-2xl bg-[var(--accent)] text-[var(--accent-contrast)] text-sm font-semibold hover:bg-[var(--accent-hover)] transition-colors"
                            >
                                <Search className="w-4 h-4" />
                                <span>{isVi ? `Xem tất cả kết quả cho "${query}"` : `See all results for "${query}"`}</span>
                            </button>
                        </div>
                    ) : (
                        <div className="py-10 text-center space-y-3">
                            <p className="text-sm text-[var(--text-muted)]">
                                {isVi ? `Không tìm thấy gợi ý nhanh cho "${query}"` : `No quick matches for "${query}"`}
                            </p>
                            <button
                                type="button"
                                onClick={() => submitSearch(query)}
                                className="min-h-[44px] px-5 rounded-full bg-[var(--accent)] text-[var(--accent-contrast)] text-xs font-semibold hover:bg-[var(--accent-hover)] transition-colors"
                            >
                                {isVi ? 'Tìm toàn bộ thư viện' : 'Search Full Catalog'}
                            </button>
                        </div>
                    )}
                </div>
            </div>
        </div>
    );
};
