import React, { useRef, useEffect } from 'react';
import { Link, useSearchParams, useLocation } from 'react-router-dom';
import { Sparkles } from 'lucide-react';
import { GENRES } from '../constants';
import { useLang } from '../context/LanguageContext';

export const MobileGenreBar: React.FC = () => {
    const [searchParams] = useSearchParams();
    const location = useLocation();
    const currentCategory = searchParams.get('category');
    const { lang } = useLang();
    const activeRef = useRef<HTMLAnchorElement | null>(null);

    useEffect(() => {
        if (activeRef.current) {
            activeRef.current.scrollIntoView({
                behavior: 'smooth',
                block: 'nearest',
                inline: 'center',
            });
        }
    }, [currentCategory, location.pathname]);

    const isAllActive = !currentCategory && location.pathname === '/' && !location.search;

    return (
        <div className="xl:hidden w-full overflow-x-auto scrollbar-hide py-2.5 px-4 sm:px-6 flex items-center gap-2 border-b border-[var(--separator)] bg-[var(--bg-primary)]">
            <Link
                to="/"
                ref={isAllActive ? activeRef : null}
                className={`flex-shrink-0 min-h-[38px] inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-full text-xs font-semibold whitespace-nowrap transition-colors ${
                    isAllActive
                        ? 'bg-[var(--accent)] text-[var(--accent-contrast)]'
                        : 'bg-[var(--bg-secondary)] border border-[var(--border-subtle)] text-[var(--text-secondary)] hover:text-[var(--text-primary)]'
                }`}
            >
                <Sparkles size={13} />
                <span>{lang === 'vi' ? 'Tất cả' : 'All'}</span>
            </Link>

            {GENRES.map((g) => {
                const isActive =
                    currentCategory === g.id ||
                    location.pathname === `/the-loai/${g.id}`;
                const Icon = g.icon;

                return (
                    <Link
                        key={g.id}
                        to={`/?category=${g.id}`}
                        ref={isActive ? activeRef : null}
                        className={`flex-shrink-0 min-h-[38px] inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-full text-xs font-semibold whitespace-nowrap transition-colors ${
                            isActive
                                ? 'bg-[var(--accent)] text-[var(--accent-contrast)]'
                                : 'bg-[var(--bg-secondary)] border border-[var(--border-subtle)] text-[var(--text-secondary)] hover:text-[var(--text-primary)]'
                        }`}
                    >
                        <Icon size={13} className={isActive ? '' : 'text-[var(--accent)]'} />
                        <span>{lang === 'vi' ? g.vi : g.en}</span>
                    </Link>
                );
            })}
        </div>
    );
};

export default MobileGenreBar;
