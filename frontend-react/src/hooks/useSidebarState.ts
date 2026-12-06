import { useState, useEffect, useCallback } from 'react';

const SIDEBAR_STORAGE_KEY = 'kv_sidebar_collapsed';
const SIDEBAR_EVENT = 'kv-sidebar-change';

export function useSidebarState() {
    const [collapsed, setCollapsedState] = useState<boolean>(() => {
        try {
            return localStorage.getItem(SIDEBAR_STORAGE_KEY) === 'true';
        } catch {
            return false;
        }
    });

    const setCollapsed = useCallback((next: boolean | ((prev: boolean) => boolean)) => {
        setCollapsedState(prev => {
            const val = typeof next === 'function' ? next(prev) : next;
            try {
                localStorage.setItem(SIDEBAR_STORAGE_KEY, String(val));
            } catch { /* ignore */ }
            window.dispatchEvent(new CustomEvent(SIDEBAR_EVENT, { detail: val }));
            return val;
        });
    }, []);

    useEffect(() => {
        const onSync = (e: Event) => {
            const detail = (e as CustomEvent<boolean>).detail;
            setCollapsedState(detail);
        };
        window.addEventListener(SIDEBAR_EVENT, onSync);
        return () => window.removeEventListener(SIDEBAR_EVENT, onSync);
    }, []);

    return { collapsed, setCollapsed, toggleCollapsed: () => setCollapsed(c => !c) };
}
