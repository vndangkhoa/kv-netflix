import { useState, useEffect, useCallback } from 'react';

interface BeforeInstallPromptEvent extends Event {
    prompt: () => Promise<void>;
    userChoice: Promise<{ outcome: 'accepted' | 'dismissed'; platform: string }>;
}

function detectStandalone(): boolean {
    if (typeof window === 'undefined') return false;
    const nav = window.navigator as Navigator & { standalone?: boolean };
    return (
        window.matchMedia('(display-mode: standalone)').matches ||
        window.matchMedia('(display-mode: window-controls-overlay)').matches ||
        nav.standalone === true
    );
}

function detectIOS(): boolean {
    if (typeof navigator === 'undefined') return false;
    const ua = navigator.userAgent || '';
    const isAppleTouch = /iPhone|iPad|iPod/i.test(ua);
    const isIPadOSDesktop = navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1;
    return isAppleTouch || isIPadOSDesktop;
}

export function usePWAInstall() {
    const [deferredPrompt, setDeferredPrompt] = useState<BeforeInstallPromptEvent | null>(null);
    const [isInstalled, setIsInstalled] = useState<boolean>(detectStandalone);
    const [isIOS] = useState<boolean>(detectIOS);

    useEffect(() => {
        const handleBeforeInstallPrompt = (e: Event) => {
            e.preventDefault();
            setDeferredPrompt(e as BeforeInstallPromptEvent);
        };

        const handleAppInstalled = () => {
            setIsInstalled(true);
            setDeferredPrompt(null);
        };

        const mq = window.matchMedia('(display-mode: standalone)');
        const handleDisplayMode = () => setIsInstalled(detectStandalone());

        window.addEventListener('beforeinstallprompt', handleBeforeInstallPrompt);
        window.addEventListener('appinstalled', handleAppInstalled);
        mq.addEventListener('change', handleDisplayMode);

        return () => {
            window.removeEventListener('beforeinstallprompt', handleBeforeInstallPrompt);
            window.removeEventListener('appinstalled', handleAppInstalled);
            mq.removeEventListener('change', handleDisplayMode);
        };
    }, []);

    const promptInstall = useCallback(async () => {
        if (!deferredPrompt) return false;
        try {
            await deferredPrompt.prompt();
            const choice = await deferredPrompt.userChoice;
            if (choice.outcome === 'accepted') {
                setIsInstalled(true);
            }
            setDeferredPrompt(null);
            return choice.outcome === 'accepted';
        } catch {
            return false;
        }
    }, [deferredPrompt]);

    return {
        canInstall: Boolean(deferredPrompt) && !isInstalled,
        isInstalled,
        isIOS,
        promptInstall,
    };
}
