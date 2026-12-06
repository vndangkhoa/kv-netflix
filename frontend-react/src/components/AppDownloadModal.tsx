import React from 'react';
import { Tv, Smartphone, Download, ExternalLink, Github, AppWindow, CheckCircle2, Share } from 'lucide-react';
import { useLatestRelease } from '../hooks/useLatestRelease';
import { usePWAInstall } from '../hooks/usePWAInstall';
import { useLang } from '../context/LanguageContext';
import { Modal } from './Modal';

interface AppDownloadModalProps {
    isOpen: boolean;
    onClose: () => void;
}

export const AppDownloadModal: React.FC<AppDownloadModalProps> = ({ isOpen, onClose }) => {
    const { downloads } = useLatestRelease();
    const { canInstall, isInstalled, isIOS, promptInstall } = usePWAInstall();
    const { lang } = useLang();
    const isVi = lang === 'vi';

    if (!isOpen) return null;

    return (
        <Modal onClose={onClose} maxWidthClass="sm:max-w-2xl">
            <div className="text-[var(--text-primary)]">
                {/* Header */}
                <div className="flex items-center gap-3.5 mb-6 pr-10">
                    <div className="w-11 h-11 rounded-2xl bg-[var(--accent-bg)] text-[var(--accent)] border border-[var(--accent)]/25 flex items-center justify-center shrink-0">
                        <Download size={22} />
                    </div>
                    <div>
                        <h2 className="text-lg sm:text-xl font-bold tracking-tight text-[var(--text-primary)]">
                            {isVi ? 'Cài đặt ứng dụng KV Netflix' : 'Install KV Netflix Apps'}
                        </h2>
                        <div className="flex items-center gap-2 mt-0.5 text-xs text-[var(--text-muted)]">
                            <span className="font-semibold px-2 py-0.5 bg-[var(--accent-bg)] text-[var(--accent)] rounded-full tabular-nums">
                                v{downloads.version}
                            </span>
                            <span>{isVi ? 'PWA, Android TV & Điện thoại' : 'PWA, Android TV & Mobile'}</span>
                        </div>
                    </div>
                </div>

                {/* PWA Install Banner Card */}
                <div className="mb-4 p-4 rounded-2xl bg-[var(--bg-secondary)] border border-[var(--border-subtle)] flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                    <div className="flex items-start gap-3">
                        <div className="w-10 h-10 rounded-xl bg-[var(--bg-tertiary)] text-[var(--accent)] flex items-center justify-center shrink-0">
                            <AppWindow size={20} />
                        </div>
                        <div className="space-y-0.5">
                            <h3 className="text-sm font-semibold text-[var(--text-primary)]">
                                {isVi ? 'Ứng dụng Web (PWA)' : 'Progressive Web App (PWA)'}
                            </h3>
                            <p className="text-xs text-[var(--text-muted)]">
                                {isInstalled
                                    ? (isVi ? 'Đang chạy ở chế độ ứng dụng độc lập.' : 'Running as an installed standalone app.')
                                    : isIOS
                                        ? (isVi ? 'Nhấn Chia sẻ trên Safari rồi chọn "Thêm vào MH chính".' : 'Tap Share in Safari, then choose "Add to Home Screen".')
                                        : (isVi ? 'Cài đặt trực tiếp lên điện thoại, máy tính bảng hoặc máy tính.' : 'Install directly to Home Screen or Desktop with full-screen cinema UI.')}
                            </p>
                        </div>
                    </div>

                    {isInstalled ? (
                        <span className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-full bg-emerald-500/15 text-emerald-400 text-xs font-semibold shrink-0">
                            <CheckCircle2 size={14} />
                            {isVi ? 'Đã cài đặt' : 'Installed'}
                        </span>
                    ) : canInstall ? (
                        <button
                            type="button"
                            onClick={promptInstall}
                            className="min-h-[44px] inline-flex items-center justify-center gap-2 px-4 py-2 rounded-full bg-[var(--accent)] hover:bg-[var(--accent-hover)] text-[var(--accent-contrast)] text-xs font-semibold shrink-0 transition-colors"
                        >
                            <Download size={14} />
                            <span>{isVi ? 'Cài đặt PWA' : 'Install PWA'}</span>
                        </button>
                    ) : isIOS ? (
                        <span className="inline-flex items-center gap-1.5 px-3 py-2 rounded-full bg-[var(--bg-tertiary)] text-[var(--text-secondary)] text-xs font-medium shrink-0">
                            <Share size={13} className="text-[var(--accent)]" />
                            <span>Share → Add</span>
                        </span>
                    ) : null}
                </div>

                {/* Native APK Cards */}
                <div className="grid grid-cols-1 md:grid-cols-2 gap-4 mb-5">
                    {/* Android TV Card */}
                    <div className="flex flex-col justify-between p-4 bg-[var(--bg-secondary)] border border-[var(--border-subtle)] rounded-2xl">
                        <div className="flex items-center gap-3 mb-4">
                            <div className="w-10 h-10 rounded-xl bg-[var(--bg-tertiary)] text-[var(--accent)] flex items-center justify-center shrink-0">
                                <Tv size={20} />
                            </div>
                            <div>
                                <h3 className="font-semibold text-[var(--text-primary)] text-sm">Android TV</h3>
                                <span className="text-xs text-[var(--text-muted)]">
                                    {isVi ? 'Giao diện TV Remote (Leanback)' : 'Leanback TV Remote UI'}
                                </span>
                            </div>
                        </div>

                        <div className="space-y-2">
                            <a
                                href={downloads.tv.github}
                                target="_blank"
                                rel="noreferrer"
                                className="min-h-[44px] flex items-center justify-between w-full px-4 py-2.5 bg-[var(--accent)] hover:bg-[var(--accent-hover)] text-[var(--accent-contrast)] rounded-xl font-semibold text-xs transition-colors"
                            >
                                <span className="flex items-center gap-2">
                                    <Github size={15} /> {isVi ? 'Tải từ GitHub APK' : 'GitHub APK'}
                                </span>
                                <Download size={14} />
                            </a>
                            <a
                                href={downloads.tv.forgejo}
                                target="_blank"
                                rel="noreferrer"
                                className="min-h-[44px] flex items-center justify-between w-full px-4 py-2.5 bg-[var(--bg-tertiary)] hover:bg-[var(--bg-elevated)] text-[var(--text-primary)] rounded-xl font-semibold text-xs transition-colors border border-[var(--border-subtle)]"
                            >
                                <span>{isVi ? 'Tải từ Forgejo APK' : 'Forgejo Mirror APK'}</span>
                                <Download size={14} />
                            </a>
                        </div>
                    </div>

                    {/* Android Mobile Card */}
                    <div className="flex flex-col justify-between p-4 bg-[var(--bg-secondary)] border border-[var(--border-subtle)] rounded-2xl">
                        <div className="flex items-center gap-3 mb-4">
                            <div className="w-10 h-10 rounded-xl bg-[var(--bg-tertiary)] text-[var(--accent)] flex items-center justify-center shrink-0">
                                <Smartphone size={20} />
                            </div>
                            <div>
                                <h3 className="font-semibold text-[var(--text-primary)] text-sm">Android Mobile</h3>
                                <span className="text-xs text-[var(--text-muted)]">
                                    {isVi ? 'Điện thoại & Máy tính bảng' : 'Phone & Tablet UI'}
                                </span>
                            </div>
                        </div>

                        <div className="space-y-2">
                            <a
                                href={downloads.mobile.github}
                                target="_blank"
                                rel="noreferrer"
                                className="min-h-[44px] flex items-center justify-between w-full px-4 py-2.5 bg-[var(--accent)] hover:bg-[var(--accent-hover)] text-[var(--accent-contrast)] rounded-xl font-semibold text-xs transition-colors"
                            >
                                <span className="flex items-center gap-2">
                                    <Github size={15} /> {isVi ? 'Tải từ GitHub APK' : 'GitHub APK'}
                                </span>
                                <Download size={14} />
                            </a>
                            <a
                                href={downloads.mobile.forgejo}
                                target="_blank"
                                rel="noreferrer"
                                className="min-h-[44px] flex items-center justify-between w-full px-4 py-2.5 bg-[var(--bg-tertiary)] hover:bg-[var(--bg-elevated)] text-[var(--text-primary)] rounded-xl font-semibold text-xs transition-colors border border-[var(--border-subtle)]"
                            >
                                <span>{isVi ? 'Tải từ Forgejo APK' : 'Forgejo Mirror APK'}</span>
                                <Download size={14} />
                            </a>
                        </div>
                    </div>
                </div>

                {/* Footer Repositories Links */}
                <div className="flex flex-wrap items-center justify-between gap-3 pt-4 border-t border-[var(--separator)] text-xs text-[var(--text-muted)]">
                    <span>{isVi ? 'Tất cả bản phát hành:' : 'All releases:'}</span>
                    <div className="flex items-center gap-4">
                        <a
                            href={downloads.releases.github}
                            target="_blank"
                            rel="noreferrer"
                            className="inline-flex items-center gap-1.5 hover:text-[var(--text-primary)] transition-colors"
                        >
                            <Github size={14} /> GitHub <ExternalLink size={12} />
                        </a>
                        <a
                            href={downloads.releases.forgejo}
                            target="_blank"
                            rel="noreferrer"
                            className="inline-flex items-center gap-1.5 hover:text-[var(--text-primary)] transition-colors"
                        >
                            Forgejo <ExternalLink size={12} />
                        </a>
                    </div>
                </div>
            </div>
        </Modal>
    );
};
