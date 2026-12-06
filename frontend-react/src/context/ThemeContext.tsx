import { createContext, useContext, useEffect, useState, useCallback, type ReactNode } from 'react';

export type ThemePreference = 'dark' | 'light' | 'system';
export type ResolvedTheme = 'dark' | 'light';
export type AccentTheme = 'golden' | 'crimson' | 'cyan';
export type LayoutTheme = 'new' | 'classic';

interface ThemeContextType {
    theme: ResolvedTheme;
    themePreference: ThemePreference;
    accentTheme: AccentTheme;
    layoutTheme: LayoutTheme;
    toggleTheme: () => void;
    setTheme: (theme: ThemePreference) => void;
    toggleAccentTheme: () => void;
    setAccentTheme: (accent: AccentTheme) => void;
    toggleLayoutTheme: () => void;
    setLayoutTheme: (layout: LayoutTheme) => void;
}

const ThemeContext = createContext<ThemeContextType | undefined>(undefined);

const STORAGE_KEY = 'streamflow_theme';
const ACCENT_STORAGE_KEY = 'streamflow_accent_theme';
const LAYOUT_STORAGE_KEY = 'streamflow_layout_theme';

function isTVUserAgent(): boolean {
    if (typeof window === 'undefined' || typeof navigator === 'undefined') return false;
    const ua = (navigator.userAgent || '').toLowerCase();
    return ua.includes('web0s') || ua.includes('webos') || ua.includes('smarttv') || ua.includes('tizen') || ua.includes('googletv') || ua.includes('androidtv') || ua.includes('hbbtv');
}

function getSystemTheme(): ResolvedTheme {
    if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') return 'dark';
    return window.matchMedia('(prefers-color-scheme: light)').matches ? 'light' : 'dark';
}

function getInitialPreference(): ThemePreference {
    if (isTVUserAgent()) return 'dark';
    try {
        const stored = localStorage.getItem(STORAGE_KEY);
        if (stored === 'light' || stored === 'dark' || stored === 'system') return stored;
    } catch { /* ignore */ }
    return 'dark';
}

function getInitialAccentTheme(): AccentTheme {
    try {
        const stored = localStorage.getItem(ACCENT_STORAGE_KEY);
        if (stored === 'golden' || stored === 'crimson' || stored === 'cyan') return stored as AccentTheme;
    } catch { /* ignore */ }
    return 'golden';
}

function getInitialLayoutTheme(): LayoutTheme {
    try {
        const stored = localStorage.getItem(LAYOUT_STORAGE_KEY);
        if (stored === 'new' || stored === 'classic') return stored;
    } catch { /* ignore */ }
    return 'new';
}

export function ThemeProvider({ children }: { children: ReactNode }) {
    const [themePreference, setThemePreference] = useState<ThemePreference>(getInitialPreference);
    const [systemTheme, setSystemTheme] = useState<ResolvedTheme>(getSystemTheme);
    const [accentTheme, setAccentThemeState] = useState<AccentTheme>(getInitialAccentTheme);
    const [layoutTheme, setLayoutThemeState] = useState<LayoutTheme>(getInitialLayoutTheme);

    const theme: ResolvedTheme = isTVUserAgent()
        ? 'dark'
        : themePreference === 'system'
            ? systemTheme
            : themePreference;

    const setTheme = useCallback((newTheme: ThemePreference) => {
        const target = isTVUserAgent() ? 'dark' : newTheme;
        setThemePreference(target);
        try {
            localStorage.setItem(STORAGE_KEY, target);
        } catch { /* ignore */ }
    }, []);

    const toggleTheme = useCallback(() => {
        setTheme(theme === 'dark' ? 'light' : 'dark');
    }, [theme, setTheme]);

    const setAccentTheme = useCallback((newAccent: AccentTheme) => {
        setAccentThemeState(newAccent);
        try {
            localStorage.setItem(ACCENT_STORAGE_KEY, newAccent);
        } catch { /* ignore */ }
    }, []);

    const toggleAccentTheme = useCallback(() => {
        const cycle: AccentTheme[] = ['golden', 'crimson', 'cyan'];
        const idx = cycle.indexOf(accentTheme);
        setAccentTheme(cycle[(idx + 1) % cycle.length]);
    }, [accentTheme, setAccentTheme]);

    const setLayoutTheme = useCallback((newLayout: LayoutTheme) => {
        setLayoutThemeState(newLayout);
        try {
            localStorage.setItem(LAYOUT_STORAGE_KEY, newLayout);
        } catch { /* ignore */ }
    }, []);

    const toggleLayoutTheme = useCallback(() => {
        setLayoutTheme(layoutTheme === 'new' ? 'classic' : 'new');
    }, [layoutTheme, setLayoutTheme]);

    // Listen for system theme changes
    useEffect(() => {
        if (isTVUserAgent() || typeof window.matchMedia !== 'function') return;
        const mq = window.matchMedia('(prefers-color-scheme: light)');
        const handler = (e: MediaQueryListEvent) => {
            setSystemTheme(e.matches ? 'light' : 'dark');
        };
        mq.addEventListener('change', handler);
        return () => mq.removeEventListener('change', handler);
    }, []);

    // Apply theme class and PWA theme-color meta tag
    useEffect(() => {
        const root = document.documentElement;
        root.classList.remove('light', 'dark');
        root.classList.add(theme);

        const bg = theme === 'light' ? '#F5F5F7' : '#0B0C10';
        document.querySelectorAll('meta[name="theme-color"]').forEach((meta) => {
            meta.setAttribute('content', bg);
        });
    }, [theme]);

    // Apply accent theme class
    useEffect(() => {
        const root = document.documentElement;
        root.classList.remove('accent-golden', 'accent-crimson', 'accent-cyan');
        root.classList.add(`accent-${accentTheme}`);
    }, [accentTheme]);

    // Apply layout theme class
    useEffect(() => {
        const root = document.documentElement;
        root.classList.remove('layout-new', 'layout-classic');
        root.classList.add(`layout-${layoutTheme}`);
    }, [layoutTheme]);

    return (
        <ThemeContext.Provider value={{
            theme,
            themePreference,
            accentTheme,
            layoutTheme,
            toggleTheme,
            setTheme,
            toggleAccentTheme,
            setAccentTheme,
            toggleLayoutTheme,
            setLayoutTheme,
        }}>
            {children}
        </ThemeContext.Provider>
    );
}

// eslint-disable-next-line react-refresh/only-export-components
export function useTheme() {
    const context = useContext(ThemeContext);
    if (!context) {
        throw new Error('useTheme must be used within a ThemeProvider');
    }
    return context;
}
