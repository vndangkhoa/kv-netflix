import React, { useState, useEffect } from 'react';
import { Link, useLocation } from 'react-router-dom';
import {
    Home, Film, Tv, CalendarDays, Bookmark, Puzzle, Search, User,
    PanelLeft, ChevronDown, ChevronRight, Users, Globe, Sun, Moon, Monitor,
    Download, Sparkles, X, SlidersHorizontal, Command
} from 'lucide-react';
import { GENRES, COUNTRIES } from '../constants';
import { useAuth } from '../context/AuthContext';
import { useLang } from '../context/LanguageContext';
import { useTheme } from '../context/ThemeContext';
import { useSidebarState } from '../hooks/useSidebarState';
import { registerWebOSBackHandler } from '../hooks/useWebOS';
import { SearchSheet } from './SearchSheet';
import { AppDownloadModal } from './AppDownloadModal';
import LoginPage from '../pages/LoginPage';
import RegisterPage from '../pages/RegisterPage';
import DevicePairPage from '../pages/DevicePairPage';
import ResetPasswordPage from '../pages/ResetPasswordPage';
import { prefetchRoute, type PrefetchRouteName } from '../services/cache';

const routeForNavPath = (path: string): PrefetchRouteName | null => {
    if (path === '/danh-sach' || path === '/phim-le' || path === '/phim-bo' || path === '/hoat-hinh' || path === '/tv-shows') return 'catalog';
    if (path === '/lich-chieu') return 'schedule';
    if (path === '/my-list') return 'mylist';
    if (path === '/extensions') return 'extensions';
    if (path === '/dien-vien') return 'actor';
    return null;
};

const Navbar = () => {
    const [searchOpen, setSearchOpen] = useState(false);
    const [drawerOpen, setDrawerOpen] = useState(false);
    const [genresExpanded, setGenresExpanded] = useState(false);
    const [countriesExpanded, setCountriesExpanded] = useState(false);
    const [authModal, setAuthModal] = useState<'login' | 'register' | 'reset' | null>(null);
    const [showPairModal, setShowPairModal] = useState(false);
    const [showDownloadModal, setShowDownloadModal] = useState(false);
    const [scrolled, setScrolled] = useState(false);

    const location = useLocation();
    const { user, isAuthenticated } = useAuth();
    const { lang, t, toggleLang } = useLang();
    const { themePreference, setTheme } = useTheme();
    const { collapsed, toggleCollapsed } = useSidebarState();

    const isVi = lang === 'vi';
    const langKey = lang === 'vi' ? 'vi' : 'en';

    useEffect(() => {
        const handleScroll = () => setScrolled(window.scrollY > 18);
        window.addEventListener('scroll', handleScroll, { passive: true });
        return () => window.removeEventListener('scroll', handleScroll);
    }, []);

    // Keyboard shortcuts: Cmd/Ctrl+K or '/' for Search, '[' to toggle sidebar
    useEffect(() => {
        const onKeyDown = (e: KeyboardEvent) => {
            const target = e.target as HTMLElement | null;
            const inInput = target && (target.tagName === 'INPUT' || target.tagName === 'TEXTAREA' || target.tagName === 'SELECT' || target.isContentEditable);
            if ((e.metaKey || e.ctrlKey) && e.key.toLowerCase() === 'k') {
                e.preventDefault();
                setSearchOpen(prev => !prev);
            } else if (!inInput && e.key === '/') {
                e.preventDefault();
                setSearchOpen(true);
            } else if (!inInput && e.key === '[' && window.innerWidth >= 1200) {
                e.preventDefault();
                toggleCollapsed();
            } else if (e.key === 'Escape' && drawerOpen) {
                setDrawerOpen(false);
            }
        };
        window.addEventListener('keydown', onKeyDown);
        return () => window.removeEventListener('keydown', onKeyDown);
    }, [drawerOpen, toggleCollapsed]);

    useEffect(() => {
        return registerWebOSBackHandler(() => {
            if (authModal) { setAuthModal(null); return true; }
            if (showPairModal) { setShowPairModal(false); return true; }
            if (showDownloadModal) { setShowDownloadModal(false); return true; }
            if (searchOpen) { setSearchOpen(false); return true; }
            if (drawerOpen) { setDrawerOpen(false); return true; }
            return false;
        });
    }, [authModal, showPairModal, showDownloadModal, searchOpen, drawerOpen]);

    // Close tablet/mobile overlay drawer on route change
    /* eslint-disable react-hooks/set-state-in-effect */
    useEffect(() => {
        setDrawerOpen(false);
    }, [location.pathname, location.search]);
    /* eslint-enable react-hooks/set-state-in-effect */

    const isActive = (path: string) => {
        if (path === '/') return location.pathname === '/' && !location.search;
        if (path === '/danh-sach') {
            return ['/danh-sach', '/phim-le', '/phim-bo', '/hoat-hinh', '/tv-shows'].includes(location.pathname) ||
                location.pathname.startsWith('/the-loai/') ||
                location.pathname.startsWith('/quoc-gia/');
        }
        return location.pathname + location.search === path || location.pathname === path;
    };

    const primaryTabs = [
        { label: isVi ? 'Trang chủ' : 'Home', path: '/', icon: Home },
        { label: isVi ? 'Khám phá' : 'Browse', path: '/danh-sach', icon: SlidersHorizontal },
        { label: isVi ? 'Lịch chiếu' : 'Schedule', path: '/lich-chieu', icon: CalendarDays },
        { label: isVi ? 'Của tôi' : 'My List', path: '/my-list', icon: Bookmark },
        { label: isVi ? 'Nguồn' : 'Sources', path: '/extensions', icon: Puzzle },
    ];

    const cycleTheme = () => {
        const next = themePreference === 'dark' ? 'light' : themePreference === 'light' ? 'system' : 'dark';
        setTheme(next);
    };

    const ThemeIcon = themePreference === 'light' ? Sun : themePreference === 'dark' ? Moon : Monitor;
    const themeLabel = themePreference === 'light'
        ? (isVi ? 'Sáng' : 'Light')
        : themePreference === 'dark'
            ? (isVi ? 'Tối' : 'Dark')
            : (isVi ? 'Hệ thống' : 'Auto');

    const renderSidebarBody = (isCollapsedRail: boolean, closeDrawer?: () => void) => (
        <div className="flex flex-col h-full overflow-y-auto py-3 px-2.5 space-y-5">
            {/* Primary Navigation */}
            <div className="space-y-1">
                {!isCollapsedRail && (
                    <p className="px-2.5 pb-1 text-[11px] font-semibold uppercase tracking-wider text-[var(--text-dim)]">
                        {isVi ? 'Thư viện' : 'Library'}
                    </p>
                )}
                {[
                    { label: t.home as string, path: '/', icon: Home },
                    { label: isVi ? 'Khám phá & Lọc' : 'Browse & Filter', path: '/danh-sach', icon: SlidersHorizontal },
                    { label: t.movies as string, path: '/phim-le', icon: Film },
                    { label: t.series as string, path: '/phim-bo', icon: Tv },
                    { label: isVi ? 'Hoạt hình' : 'Anime', path: '/hoat-hinh', icon: Sparkles },
                    { label: isVi ? 'Lịch chiếu' : 'Schedule', path: '/lich-chieu', icon: CalendarDays },
                    { label: isVi ? 'Diễn viên' : 'Actors', path: '/dien-vien', icon: Users },
                    { label: t.myList as string, path: '/my-list', icon: Bookmark },
                ].map((item) => {
                    const active = location.pathname === item.path && (!location.search || item.path !== '/');
                    const Icon = item.icon;
                    const prefetchKey = routeForNavPath(item.path);
                    return (
                        <Link
                            key={item.path}
                            to={item.path}
                            onClick={closeDrawer}
                            onPointerEnter={() => prefetchKey && prefetchRoute(prefetchKey)}
                            onTouchStart={() => prefetchKey && prefetchRoute(prefetchKey)}
                            title={isCollapsedRail ? item.label : undefined}
                            className={`min-h-[40px] flex items-center gap-3 px-2.5 py-2 rounded-xl text-[13px] font-medium transition-colors ${
                                active
                                    ? 'bg-[var(--accent-bg)] text-[var(--accent)] font-semibold'
                                    : 'text-[var(--text-secondary)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-tertiary)]/70'
                            } ${isCollapsedRail ? 'justify-center px-0' : ''}`}
                        >
                            <Icon size={18} strokeWidth={active ? 2.4 : 1.9} className="shrink-0" />
                            {!isCollapsedRail && <span className="truncate">{item.label}</span>}
                        </Link>
                    );
                })}
            </div>

            {/* Disclosure Groups (Genres & Countries) - expanded mode only */}
            {!isCollapsedRail && (
                <div className="space-y-1 pt-2 border-t border-[var(--separator)]">
                    <button
                        type="button"
                        onClick={() => setGenresExpanded(v => !v)}
                        aria-expanded={genresExpanded}
                        className="w-full min-h-[40px] flex items-center justify-between px-2.5 py-2 rounded-xl text-xs font-semibold uppercase tracking-wider text-[var(--text-muted)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-tertiary)]/50 transition-colors"
                    >
                        <span>{isVi ? 'Thể loại' : 'Genres'}</span>
                        {genresExpanded ? <ChevronDown size={14} /> : <ChevronRight size={14} />}
                    </button>
                    {genresExpanded && (
                        <div className="pl-2 space-y-0.5 max-h-60 overflow-y-auto">
                            {GENRES.map((g) => {
                                const active = location.search.includes(`category=${g.id}`) || location.pathname === `/the-loai/${g.id}`;
                                return (
                                    <Link
                                        key={g.id}
                                        to={`/?category=${g.id}`}
                                        onClick={closeDrawer}
                                        className={`flex items-center gap-2 px-2.5 py-1.5 rounded-lg text-xs transition-colors ${
                                            active
                                                ? 'text-[var(--accent)] bg-[var(--accent-bg)] font-semibold'
                                                : 'text-[var(--text-secondary)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-tertiary)]/50'
                                        }`}
                                    >
                                        <g.icon size={13} className="shrink-0 opacity-80" />
                                        <span className="truncate">{g[langKey]}</span>
                                    </Link>
                                );
                            })}
                        </div>
                    )}

                    <button
                        type="button"
                        onClick={() => setCountriesExpanded(v => !v)}
                        aria-expanded={countriesExpanded}
                        className="w-full min-h-[40px] flex items-center justify-between px-2.5 py-2 rounded-xl text-xs font-semibold uppercase tracking-wider text-[var(--text-muted)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-tertiary)]/50 transition-colors"
                    >
                        <span>{isVi ? 'Quốc gia' : 'Countries'}</span>
                        {countriesExpanded ? <ChevronDown size={14} /> : <ChevronRight size={14} />}
                    </button>
                    {countriesExpanded && (
                        <div className="pl-2 space-y-0.5 max-h-52 overflow-y-auto">
                            {COUNTRIES.map((c) => {
                                const active = location.search.includes(`category=${c.id}`) || location.pathname === `/quoc-gia/${c.id}`;
                                return (
                                    <Link
                                        key={c.id}
                                        to={`/?category=${c.id}`}
                                        onClick={closeDrawer}
                                        className={`block px-2.5 py-1.5 rounded-lg text-xs transition-colors ${
                                            active
                                                ? 'text-[var(--accent)] bg-[var(--accent-bg)] font-semibold'
                                                : 'text-[var(--text-secondary)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-tertiary)]/50'
                                        }`}
                                    >
                                        {c[langKey]}
                                    </Link>
                                );
                            })}
                        </div>
                    )}
                </div>
            )}

            {/* Utilities (inline, never pinned to bottom edge) */}
            <div className="space-y-1 pt-2 border-t border-[var(--separator)]">
                {!isCollapsedRail && (
                    <p className="px-2.5 pb-1 text-[11px] font-semibold uppercase tracking-wider text-[var(--text-dim)]">
                        {isVi ? 'Tiện ích' : 'Utilities'}
                    </p>
                )}
                <Link
                    to="/extensions"
                    onClick={closeDrawer}
                    title={isCollapsedRail ? 'Sources' : undefined}
                    className={`min-h-[40px] flex items-center gap-3 px-2.5 py-2 rounded-xl text-[13px] font-medium transition-colors ${
                        location.pathname === '/extensions'
                            ? 'bg-[var(--accent-bg)] text-[var(--accent)] font-semibold'
                            : 'text-[var(--text-secondary)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-tertiary)]/70'
                    } ${isCollapsedRail ? 'justify-center px-0' : ''}`}
                >
                    <Puzzle size={18} className="shrink-0" />
                    {!isCollapsedRail && <span>{isVi ? 'Nguồn phim (Sources)' : 'Scraper Sources'}</span>}
                </Link>

                <button
                    type="button"
                    onClick={() => { closeDrawer?.(); setShowDownloadModal(true); }}
                    title={isCollapsedRail ? (isVi ? 'Tải ứng dụng & PWA' : 'Apps & PWA') : undefined}
                    className={`w-full min-h-[40px] flex items-center gap-3 px-2.5 py-2 rounded-xl text-[13px] font-medium text-[var(--text-secondary)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-tertiary)]/70 transition-colors ${isCollapsedRail ? 'justify-center px-0' : ''}`}
                >
                    <Download size={18} className="shrink-0" />
                    {!isCollapsedRail && <span>{isVi ? 'Tải ứng dụng & PWA' : 'Apps & PWA'}</span>}
                </button>

                {isAuthenticated && (
                    <button
                        type="button"
                        onClick={() => { closeDrawer?.(); setShowPairModal(true); }}
                        title={isCollapsedRail ? (t.pairDevice as string) : undefined}
                        className={`w-full min-h-[40px] flex items-center gap-3 px-2.5 py-2 rounded-xl text-[13px] font-medium text-[var(--text-secondary)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-tertiary)]/70 transition-colors ${isCollapsedRail ? 'justify-center px-0' : ''}`}
                    >
                        <Tv size={18} className="shrink-0" />
                        {!isCollapsedRail && <span>{t.pairDevice as string}</span>}
                    </button>
                )}

                {!isCollapsedRail && (
                    <div className="pt-2 flex items-center gap-2 px-1">
                        <button
                            type="button"
                            onClick={toggleLang}
                            className="flex-1 min-h-[38px] inline-flex items-center justify-center gap-1.5 rounded-xl bg-[var(--bg-tertiary)]/80 hover:bg-[var(--bg-elevated)] text-xs font-medium text-[var(--text-primary)] transition-colors"
                        >
                            <Globe size={13} className="text-[var(--accent)]" />
                            <span>{lang.toUpperCase()}</span>
                        </button>
                        <button
                            type="button"
                            onClick={cycleTheme}
                            className="flex-1 min-h-[38px] inline-flex items-center justify-center gap-1.5 rounded-xl bg-[var(--bg-tertiary)]/80 hover:bg-[var(--bg-elevated)] text-xs font-medium text-[var(--text-primary)] transition-colors"
                        >
                            <ThemeIcon size={13} className="text-[var(--accent)]" />
                            <span>{themeLabel}</span>
                        </button>
                    </div>
                )}
            </div>
        </div>
    );

    return (
        <>
            {/* 1. DESKTOP COLLAPSIBLE LIQUID GLASS SIDEBAR (>= 1200px) */}
            <aside
                aria-label="Primary Sidebar"
                className={`hidden xl:flex fixed top-0 left-0 bottom-0 z-40 flex-col liquid-glass border-y-0 border-l-0 transition-[width] duration-300 ease-out safe-area-top ${
                    collapsed ? 'w-[76px]' : 'w-[240px]'
                }`}
            >
                {/* Brand + Collapse Header */}
                <div className={`h-16 flex items-center border-b border-[var(--separator)] px-3 shrink-0 ${collapsed ? 'justify-center' : 'justify-between'}`}>
                    {!collapsed && (
                        <Link to="/" className="flex items-center gap-2.5 min-w-0">
                            <img src="/favicon.svg" alt="" className="w-8 h-8 rounded-lg shrink-0" />
                            <span className="text-[15px] font-bold tracking-tight text-[var(--text-primary)] truncate">
                                KV Netflix
                            </span>
                        </Link>
                    )}
                    <button
                        type="button"
                        onClick={toggleCollapsed}
                        aria-label={collapsed ? 'Expand sidebar' : 'Collapse sidebar'}
                        title={collapsed ? 'Expand sidebar ([)' : 'Collapse sidebar ([)'}
                        className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-xl text-[var(--text-secondary)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-tertiary)]/70 transition-colors"
                    >
                        <PanelLeft size={18} />
                    </button>
                </div>

                <div className="flex-1 min-h-0">
                    {renderSidebarBody(collapsed)}
                </div>
            </aside>

            {/* 2. TOP FLOATING LIQUID GLASS TOOLBAR (All screen widths) */}
            <header
                className={`fixed top-0 right-0 z-50 transition-all duration-300 safe-area-top left-0 ${
                    collapsed ? 'xl:left-[76px]' : 'xl:left-[240px]'
                } ${
                    scrolled
                        ? 'liquid-glass-bar'
                        : 'bg-gradient-to-b from-[var(--bg-primary)]/80 via-[var(--bg-primary)]/35 to-transparent'
                }`}
            >
                <div className="h-14 sm:h-16 px-3 sm:px-6 flex items-center justify-between gap-3">
                    {/* Leading: Sidebar Drawer Toggle (< xl) + Brand (< xl) */}
                    <div className="flex items-center gap-2 min-w-0">
                        <button
                            type="button"
                            onClick={() => setDrawerOpen(true)}
                            aria-label="Open navigation menu"
                            className="xl:hidden min-w-[44px] min-h-[44px] flex items-center justify-center rounded-full text-[var(--text-primary)] hover:bg-[var(--bg-tertiary)]/70 transition-colors"
                        >
                            <PanelLeft size={20} />
                        </button>

                        <Link
                            to="/"
                            className="xl:hidden flex items-center gap-2 min-w-0 active:scale-95 transition-transform"
                        >
                            <img src="/favicon.svg" alt="" className="w-7 h-7 sm:w-8 sm:h-8 rounded-lg shrink-0" />
                            <span className="md:hidden lg:inline text-[15px] sm:text-base font-bold tracking-tight text-[var(--text-primary)] truncate">
                                KV Netflix
                            </span>
                        </Link>

                        {/* Desktop Search Pill */}
                        <button
                            type="button"
                            onClick={() => setSearchOpen(true)}
                            className="hidden xl:flex items-center gap-2.5 w-72 px-3.5 min-h-[40px] rounded-full liquid-glass-clear text-xs text-[var(--text-secondary)] hover:text-[var(--text-primary)] transition-colors"
                        >
                            <Search size={15} className="text-[var(--text-muted)] shrink-0" />
                            <span className="flex-1 text-left truncate">
                                {isVi ? 'Tìm phim, diễn viên...' : 'Search movies, cast...'}
                            </span>
                            <kbd className="inline-flex items-center gap-0.5 px-1.5 py-0.5 rounded bg-[var(--bg-tertiary)]/80 text-[11px] font-medium text-[var(--text-muted)]">
                                <Command size={10} />K
                            </kbd>
                        </button>
                    </div>

                    {/* Center: iPadOS / Tablet Floating Pill Tab Bar (md to xl) */}
                    <nav
                        aria-label="Primary Tabs"
                        className="nav-tablet-pill hidden md:flex xl:hidden items-center gap-1 p-1 rounded-full liquid-glass"
                    >
                        {primaryTabs.map((tab) => {
                            const active = isActive(tab.path);
                            const Icon = tab.icon;
                            const prefetchKey = routeForNavPath(tab.path);
                            return (
                                <Link
                                    key={tab.path}
                                    to={tab.path}
                                    onPointerEnter={() => prefetchKey && prefetchRoute(prefetchKey)}
                                    onTouchStart={() => prefetchKey && prefetchRoute(prefetchKey)}
                                    className={`min-h-[36px] px-3 py-1.5 rounded-full flex items-center gap-1.5 text-xs font-semibold transition-colors whitespace-nowrap ${
                                        active
                                            ? 'bg-[var(--accent)] text-[var(--accent-contrast)] shadow-sm'
                                            : 'text-[var(--text-secondary)] hover:text-[var(--text-primary)]'
                                    }`}
                                >
                                    <Icon size={14} strokeWidth={active ? 2.4 : 1.9} />
                                    <span>{tab.label}</span>
                                </Link>
                            );
                        })}
                    </nav>

                    {/* Trailing Actions */}
                    <div className="flex items-center gap-1.5 sm:gap-2 shrink-0">
                        {/* Search button (< xl) */}
                        <button
                            type="button"
                            onClick={() => setSearchOpen(true)}
                            aria-label="Search"
                            className="xl:hidden min-w-[44px] min-h-[44px] flex items-center justify-center rounded-full text-[var(--text-primary)] hover:bg-[var(--bg-tertiary)]/70 transition-colors"
                        >
                            <Search size={19} />
                        </button>

                        {/* Theme cycle button (md+) */}
                        <button
                            type="button"
                            onClick={cycleTheme}
                            aria-label={`Appearance: ${themeLabel}`}
                            title={`${isVi ? 'Giao diện' : 'Appearance'}: ${themeLabel}`}
                            className="hidden sm:flex min-w-[40px] min-h-[40px] items-center justify-center rounded-full text-[var(--text-secondary)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-tertiary)]/70 transition-colors"
                        >
                            <ThemeIcon size={17} />
                        </button>

                        {/* Language toggle (md+) */}
                        <button
                            type="button"
                            onClick={toggleLang}
                            aria-label="Switch language"
                            className="hidden md:inline-flex min-h-[36px] px-2.5 items-center gap-1 rounded-full text-xs font-semibold text-[var(--text-secondary)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-tertiary)]/70 transition-colors"
                        >
                            <Globe size={14} />
                            <span>{lang.toUpperCase()}</span>
                        </button>

                        {/* Account Pill */}
                        {isAuthenticated ? (
                            <Link
                                to="/my-list"
                                className="min-h-[40px] px-3 sm:px-3.5 rounded-full liquid-glass text-xs font-semibold text-[var(--text-primary)] flex items-center gap-2 hover:border-[var(--accent)]/50 transition-colors"
                                title={user?.name || user?.email}
                            >
                                <span className="w-6 h-6 rounded-full bg-[var(--accent)] text-[var(--accent-contrast)] flex items-center justify-center text-xs font-bold shrink-0">
                                    {(user?.name || 'U').charAt(0).toUpperCase()}
                                </span>
                                <span className="hidden sm:inline truncate max-w-[90px]">
                                    {user?.name || (isVi ? 'Tài khoản' : 'Account')}
                                </span>
                            </Link>
                        ) : (
                            <button
                                type="button"
                                onClick={() => setAuthModal('login')}
                                className="min-h-[40px] px-3.5 sm:px-4 rounded-full bg-[var(--accent)] hover:bg-[var(--accent-hover)] text-[var(--accent-contrast)] text-xs font-semibold flex items-center gap-1.5 shadow-sm transition-colors"
                            >
                                <User size={15} />
                                <span className="hidden sm:inline">{t.login as string}</span>
                            </button>
                        )}
                    </div>
                </div>
            </header>

            {/* 3. FOLDABLE LANDSCAPE / COMPACT-HEIGHT VERTICAL SIDE RAIL */}
            <nav
                aria-label="Compact Side Rail"
                className="nav-vertical-rail fixed top-14 left-2 bottom-2 z-40 w-[62px] rounded-3xl liquid-glass flex-col items-center justify-between py-2.5 safe-area-left"
            >
                <div className="flex flex-col items-center gap-1 w-full px-1">
                    {primaryTabs.map((tab) => {
                        const active = isActive(tab.path);
                        const Icon = tab.icon;
                        const prefetchKey = routeForNavPath(tab.path);
                        return (
                            <Link
                                key={tab.path}
                                to={tab.path}
                                onPointerEnter={() => prefetchKey && prefetchRoute(prefetchKey)}
                                onTouchStart={() => prefetchKey && prefetchRoute(prefetchKey)}
                                aria-label={tab.label}
                                title={tab.label}
                                className={`w-full min-h-[44px] rounded-2xl flex items-center justify-center transition-colors ${
                                    active
                                        ? 'bg-[var(--accent)] text-[var(--accent-contrast)]'
                                        : 'text-[var(--text-secondary)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-tertiary)]/60'
                                }`}
                            >
                                <Icon size={19} strokeWidth={active ? 2.4 : 1.9} />
                            </Link>
                        );
                    })}
                </div>
                <button
                    type="button"
                    onClick={() => setSearchOpen(true)}
                    aria-label="Search"
                    className="w-11 h-11 rounded-2xl flex items-center justify-center text-[var(--text-secondary)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-tertiary)]/60 transition-colors"
                >
                    <Search size={18} />
                </button>
            </nav>

            {/* 4. MOBILE FLOATING LIQUID GLASS BOTTOM TAB BAR (< 768px portrait) */}
            <nav
                aria-label="Mobile Navigation"
                className="nav-bottom-pill fixed bottom-0 left-0 right-0 z-50 justify-center px-3 pb-[max(0.65rem,env(safe-area-inset-bottom,0px))] pointer-events-none"
            >
                <div className="pointer-events-auto w-full max-w-[440px] liquid-glass rounded-full px-1.5 py-1 flex items-center justify-around">
                    {primaryTabs.map((tab) => {
                        const active = isActive(tab.path);
                        const Icon = tab.icon;
                        const prefetchKey = routeForNavPath(tab.path);
                        return (
                            <Link
                                key={tab.path}
                                to={tab.path}
                                onPointerEnter={() => prefetchKey && prefetchRoute(prefetchKey)}
                                onTouchStart={() => prefetchKey && prefetchRoute(prefetchKey)}
                                className={`flex-1 min-h-[46px] py-1 px-1 rounded-full flex flex-col items-center justify-center gap-0.5 transition-colors ${
                                    active
                                        ? 'bg-[var(--accent-bg)] text-[var(--accent)]'
                                        : 'text-[var(--text-muted)] hover:text-[var(--text-primary)]'
                                }`}
                            >
                                <Icon size={19} strokeWidth={active ? 2.4 : 1.9} />
                                <span className="text-[11px] font-medium leading-none truncate max-w-full">
                                    {tab.label}
                                </span>
                            </Link>
                        );
                    })}
                </div>
            </nav>

            {/* 5. MOBILE & TABLET LIQUID GLASS SIDEBAR DRAWER */}
            {drawerOpen && (
                <div className="xl:hidden fixed inset-0 z-[80] flex">
                    <div
                        className="fixed inset-0 bg-[var(--bg-overlay)] animate-fade-in-backdrop"
                        onClick={() => setDrawerOpen(false)}
                    />
                    <aside className="relative w-[84vw] max-w-[320px] h-full liquid-glass border-y-0 border-l-0 z-10 flex flex-col animate-slide-in-left safe-area-top safe-area-bottom">
                        <div className="h-14 px-4 flex items-center justify-between border-b border-[var(--separator)] shrink-0">
                            <Link to="/" onClick={() => setDrawerOpen(false)} className="flex items-center gap-2.5">
                                <img src="/favicon.svg" alt="" className="w-8 h-8 rounded-lg" />
                                <span className="text-base font-bold text-[var(--text-primary)]">KV Netflix</span>
                            </Link>
                            <button
                                type="button"
                                onClick={() => setDrawerOpen(false)}
                                aria-label="Close navigation menu"
                                className="min-w-[44px] min-h-[44px] flex items-center justify-center rounded-full text-[var(--text-muted)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-tertiary)] transition-colors"
                            >
                                <X size={18} />
                            </button>
                        </div>
                        <div className="flex-1 min-h-0">
                            {renderSidebarBody(false, () => setDrawerOpen(false))}
                        </div>
                    </aside>
                </div>
            )}

            {/* Modals & Sheets */}
            <SearchSheet isOpen={searchOpen} onClose={() => setSearchOpen(false)} />
            <AppDownloadModal isOpen={showDownloadModal} onClose={() => setShowDownloadModal(false)} />

            {authModal === 'login' && (
                <LoginPage
                    onClose={() => setAuthModal(null)}
                    onSwitchToRegister={() => setAuthModal('register')}
                    onSwitchToReset={() => setAuthModal('reset')}
                />
            )}
            {authModal === 'register' && (
                <RegisterPage
                    onClose={() => setAuthModal(null)}
                    onSwitchToLogin={() => setAuthModal('login')}
                />
            )}
            {authModal === 'reset' && (
                <ResetPasswordPage
                    onClose={() => setAuthModal(null)}
                    onSwitchToLogin={() => setAuthModal('login')}
                />
            )}
            {showPairModal && <DevicePairPage onClose={() => setShowPairModal(false)} />}
        </>
    );
};

export default Navbar;
