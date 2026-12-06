import { useEffect, type ReactNode } from 'react';
import { X } from 'lucide-react';
import { registerWebOSBackHandler } from '../hooks/useWebOS';

interface ModalProps {
    children: ReactNode;
    onClose: () => void;
    maxWidthClass?: string;
}

export function Modal({ children, onClose, maxWidthClass = 'sm:max-w-md' }: ModalProps) {
    useEffect(() => {
        const onKey = (e: KeyboardEvent) => { if (e.key === 'Escape') onClose(); };
        document.addEventListener('keydown', onKey);
        document.body.style.overflow = 'hidden';
        const unregister = registerWebOSBackHandler(() => {
            onClose();
            return true;
        });
        return () => {
            document.removeEventListener('keydown', onKey);
            document.body.style.overflow = '';
            unregister();
        };
    }, [onClose]);

    return (
        <div
            className="fixed inset-0 z-[100] flex items-end sm:items-center justify-center sm:p-4"
            role="dialog"
            aria-modal="true"
        >
            {/* Scrim Backdrop */}
            <div
                className="fixed inset-0 bg-[var(--bg-overlay)] animate-fade-in-backdrop"
                onClick={onClose}
            />

            {/* Liquid Glass Sheet (Bottom Sheet on Mobile, Centered Sheet on Tablet/Desktop) */}
            <div
                className={`relative w-full ${maxWidthClass} liquid-glass rounded-t-3xl sm:rounded-3xl p-5 sm:p-6 pb-[calc(1.5rem+env(safe-area-inset-bottom,0px))] sm:pb-6 animate-sheet-up max-h-[90vh] overflow-y-auto z-10`}
            >
                {/* Mobile Sheet Grabber */}
                <div className="sm:hidden flex justify-center mb-3" aria-hidden="true">
                    <div className="w-9 h-1 rounded-full bg-[var(--text-dim)]/50" />
                </div>

                <button
                    onClick={onClose}
                    tabIndex={0}
                    aria-label="Close"
                    className="absolute top-3.5 right-3.5 min-w-[44px] min-h-[44px] flex items-center justify-center rounded-full hover:bg-[var(--bg-tertiary)] text-[var(--text-muted)] hover:text-[var(--text-primary)] transition-colors"
                >
                    <X size={18} />
                </button>
                {children}
            </div>
        </div>
    );
}
