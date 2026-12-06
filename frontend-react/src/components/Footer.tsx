import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { Tv, Smartphone, Globe, Github, Download, ExternalLink, HelpCircle, Film, Layers, Sun, Moon, Monitor, AppWindow } from 'lucide-react';
import { useLatestRelease } from '../hooks/useLatestRelease';
import { useLang } from '../context/LanguageContext';
import { useTheme } from '../context/ThemeContext';
import { usePWAInstall } from '../hooks/usePWAInstall';
import { AppDownloadModal } from './AppDownloadModal';

export const Footer: React.FC = () => {
    const { downloads } = useLatestRelease();
    const { lang, toggleLang } = useLang();
    const { themePreference, setTheme } = useTheme();
    const { canInstall, promptInstall } = usePWAInstall();
    const [showDownloadModal, setShowDownloadModal] = useState(false);

    const isVi = lang === 'vi';

    return (
        <footer className="w-full mt-16 border-t border-[var(--separator)] bg-[var(--footer-bg)] text-sm text-[var(--text-muted)]">
            <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-10 pt-10 pb-10">

                {/* 1. Brand & Quick Actions */}
                <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-6 pb-8 border-b border-[var(--separator)]">
                    <div className="space-y-1.5">
                        <div className="flex items-center gap-2.5">
                            <Link to="/" className="flex items-center gap-2.5 group">
                                <img src="/favicon.svg" alt="" className="w-8 h-8 rounded-lg" />
                                <span className="text-lg font-bold tracking-tight text-[var(--text-primary)] group-hover:text-[var(--accent)] transition-colors">
                                    KV Netflix
                                </span>
                            </Link>
                            <span className="text-xs px-2.5 py-0.5 rounded-full bg-[var(--accent-bg)] text-[var(--accent)] font-semibold tabular-nums">
                                v{downloads.version}
                            </span>
                        </div>
                        <div className="flex flex-wrap items-center gap-2.5 text-xs text-[var(--text-muted)]">
                            <span>{isVi ? 'Cần hỗ trợ hoặc báo lỗi?' : 'Need help or want to report an issue?'}</span>
                            <a
                                href="#faq"
                                className="inline-flex items-center gap-1 text-[var(--text-secondary)] hover:text-[var(--text-primary)] underline underline-offset-2 transition-colors"
                            >
                                <HelpCircle size={12} className="text-[var(--accent)]" />
                                {isVi ? 'Câu hỏi thường gặp' : 'FAQ'}
                            </a>
                            <span aria-hidden="true">·</span>
                            <a
                                href="https://github.com/vndangkhoa/kv-netflix/issues"
                                target="_blank"
                                rel="noreferrer"
                                className="text-[var(--text-secondary)] hover:text-[var(--text-primary)] underline underline-offset-2 transition-colors"
                            >
                                GitHub Issues
                            </a>
                        </div>
                    </div>

                    {/* App & PWA Actions */}
                    <div className="flex flex-wrap items-center gap-2">
                        {canInstall && (
                            <button
                                type="button"
                                onClick={promptInstall}
                                className="min-h-[40px] inline-flex items-center gap-2 px-3.5 py-2 rounded-full bg-[var(--accent)] hover:bg-[var(--accent-hover)] text-[var(--accent-contrast)] text-xs font-semibold transition-colors"
                            >
                                <AppWindow size={14} />
                                <span>{isVi ? 'Cài đặt PWA' : 'Install App'}</span>
                            </button>
                        )}
                        <a
                            href={downloads.tv.github}
                            target="_blank"
                            rel="noreferrer"
                            className="min-h-[40px] inline-flex items-center gap-2 px-3.5 py-2 rounded-full bg-[var(--bg-secondary)] hover:bg-[var(--bg-tertiary)] text-[var(--text-primary)] text-xs font-medium border border-[var(--border-subtle)] transition-colors"
                        >
                            <Tv size={14} className="text-[var(--accent)]" />
                            <span>Android TV</span>
                            <Download size={12} className="text-[var(--text-muted)]" />
                        </a>
                        <a
                            href={downloads.mobile.github}
                            target="_blank"
                            rel="noreferrer"
                            className="min-h-[40px] inline-flex items-center gap-2 px-3.5 py-2 rounded-full bg-[var(--bg-secondary)] hover:bg-[var(--bg-tertiary)] text-[var(--text-primary)] text-xs font-medium border border-[var(--border-subtle)] transition-colors"
                        >
                            <Smartphone size={14} className="text-[var(--accent)]" />
                            <span>Android Mobile</span>
                            <Download size={12} className="text-[var(--text-muted)]" />
                        </a>
                        <button
                            type="button"
                            onClick={() => setShowDownloadModal(true)}
                            className="min-h-[40px] inline-flex items-center gap-1.5 px-3.5 py-2 rounded-full bg-[var(--accent-bg)] hover:bg-[var(--accent-bg-hover)] text-[var(--accent)] text-xs font-semibold transition-colors"
                        >
                            <Layers size={13} />
                            <span>{isVi ? 'Tất cả bản cài' : 'All Downloads'}</span>
                        </button>
                    </div>
                </div>

                {/* 2. Navigation Columns */}
                <div className="grid grid-cols-2 md:grid-cols-4 gap-8 py-8 text-xs">
                    <div className="space-y-3">
                        <h4 className="font-semibold text-[var(--text-primary)] tracking-wider uppercase text-[11px] flex items-center gap-1.5">
                            <Film size={13} className="text-[var(--accent)]" />
                            {isVi ? 'Khám phá' : 'Browse'}
                        </h4>
                        <ul className="space-y-2.5">
                            <li><Link to="/phim-le" className="hover:text-[var(--text-primary)] transition-colors">{isVi ? 'Phim lẻ chiếu rạp' : 'Feature Movies'}</Link></li>
                            <li><Link to="/phim-bo" className="hover:text-[var(--text-primary)] transition-colors">{isVi ? 'Phim bộ dài tập' : 'TV Series'}</Link></li>
                            <li><Link to="/hoat-hinh" className="hover:text-[var(--text-primary)] transition-colors">{isVi ? 'Anime & Hoạt hình' : 'Anime & Animation'}</Link></li>
                            <li><Link to="/tv-shows" className="hover:text-[var(--text-primary)] transition-colors">TV Shows</Link></li>
                            <li><Link to="/lich-chieu" className="hover:text-[var(--text-primary)] transition-colors">{isVi ? 'Lịch chiếu phim' : 'Schedule'}</Link></li>
                        </ul>
                    </div>

                    <div className="space-y-3">
                        <h4 className="font-semibold text-[var(--text-primary)] tracking-wider uppercase text-[11px]">
                            {isVi ? 'Tính năng' : 'Features'}
                        </h4>
                        <ul className="space-y-2.5">
                            <li><Link to="/my-list" className="hover:text-[var(--text-primary)] transition-colors">{isVi ? 'Danh sách của tôi' : 'My Watchlist'}</Link></li>
                            <li><Link to="/device-login" className="hover:text-[var(--text-primary)] transition-colors">{isVi ? 'Ghép nối Smart TV' : 'Pair Smart TV'}</Link></li>
                            <li><Link to="/dien-vien" className="hover:text-[var(--text-primary)] transition-colors">{isVi ? 'Diễn viên & Đạo diễn' : 'Cast & Directors'}</Link></li>
                            <li><Link to="/extensions" className="hover:text-[var(--text-primary)] transition-colors">{isVi ? 'Quản lý nguồn (Sources)' : 'External Sources'}</Link></li>
                        </ul>
                    </div>

                    <div className="space-y-3">
                        <h4 className="font-semibold text-[var(--text-primary)] tracking-wider uppercase text-[11px]">
                            {isVi ? 'Nền tảng' : 'Platforms'}
                        </h4>
                        <ul className="space-y-2.5">
                            <li><span>Web &amp; Installable PWA</span></li>
                            <li><span>iOS, iPadOS &amp; Foldables</span></li>
                            <li><span>Android Mobile &amp; TV</span></li>
                            <li><span>Synology NAS (SPK)</span></li>
                        </ul>
                    </div>

                    <div className="space-y-3">
                        <h4 className="font-semibold text-[var(--text-primary)] tracking-wider uppercase text-[11px]">
                            {isVi ? 'Dự án' : 'Project'}
                        </h4>
                        <ul className="space-y-2.5">
                            <li>
                                <a
                                    href="https://github.com/vndangkhoa/kv-netflix"
                                    target="_blank"
                                    rel="noreferrer"
                                    className="inline-flex items-center gap-1.5 hover:text-[var(--text-primary)] transition-colors"
                                >
                                    <Github size={13} />
                                    <span>GitHub</span>
                                    <ExternalLink size={11} />
                                </a>
                            </li>
                            <li>
                                <a
                                    href={downloads.releases.github}
                                    target="_blank"
                                    rel="noreferrer"
                                    className="inline-flex items-center gap-1.5 hover:text-[var(--text-primary)] transition-colors"
                                >
                                    <span>GitHub Releases</span>
                                    <ExternalLink size={11} />
                                </a>
                            </li>
                            <li>
                                <a
                                    href={downloads.releases.forgejo}
                                    target="_blank"
                                    rel="noreferrer"
                                    className="inline-flex items-center gap-1.5 hover:text-[var(--text-primary)] transition-colors"
                                >
                                    <span>Forgejo Server</span>
                                    <ExternalLink size={11} />
                                </a>
                            </li>
                        </ul>
                    </div>
                </div>

                {/* 3. Preferences & Bottom Metadata */}
                <div className="pt-6 border-t border-[var(--separator)] flex flex-col sm:flex-row sm:items-center justify-between gap-4">
                    <div className="flex flex-wrap items-center gap-2.5">
                        <button
                            type="button"
                            onClick={toggleLang}
                            className="min-h-[38px] inline-flex items-center gap-2 px-3.5 py-1.5 rounded-full border border-[var(--border-subtle)] bg-[var(--bg-secondary)] hover:bg-[var(--bg-tertiary)] text-xs font-medium text-[var(--text-primary)] transition-colors"
                        >
                            <Globe size={13} className="text-[var(--accent)]" />
                            <span>{isVi ? 'Tiếng Việt' : 'English'}</span>
                        </button>

                        {/* Appearance Segmented Control */}
                        <div className="inline-flex items-center p-1 rounded-full bg-[var(--bg-secondary)] border border-[var(--border-subtle)]" role="group" aria-label="Appearance">
                            {([
                                { id: 'dark', icon: Moon, label: isVi ? 'Tối' : 'Dark' },
                                { id: 'light', icon: Sun, label: isVi ? 'Sáng' : 'Light' },
                                { id: 'system', icon: Monitor, label: isVi ? 'Tự động' : 'Auto' },
                            ] as const).map((opt) => {
                                const Icon = opt.icon;
                                const active = themePreference === opt.id;
                                return (
                                    <button
                                        key={opt.id}
                                        type="button"
                                        onClick={() => setTheme(opt.id)}
                                        className={`min-h-[30px] px-2.5 py-1 rounded-full inline-flex items-center gap-1.5 text-xs font-medium transition-colors ${
                                            active
                                                ? 'bg-[var(--accent)] text-[var(--accent-contrast)] font-semibold'
                                                : 'text-[var(--text-muted)] hover:text-[var(--text-primary)]'
                                        }`}
                                    >
                                        <Icon size={12} />
                                        <span>{opt.label}</span>
                                    </button>
                                );
                            })}
                        </div>
                    </div>

                    <div className="text-xs text-[var(--text-secondary)]">
                        Hoàng Sa &amp; Trường Sa là của Việt Nam
                    </div>
                </div>

                <div className="mt-6 flex flex-col sm:flex-row items-center justify-between gap-2 text-xs text-[var(--text-dim)] tabular-nums">
                    <div>
                        © {new Date().getFullYear()} KV Netflix · {isVi ? 'Nền tảng xem phim tự lưu trữ.' : 'Self-hosted media platform.'}
                    </div>
                    <div className="flex items-center gap-2.5">
                        <span className="font-mono">v{downloads.version}</span>
                        <span>·</span>
                        <span>Multi-source HLS</span>
                        <span>·</span>
                        <span>4K Ultra HD</span>
                    </div>
                </div>
            </div>

            <AppDownloadModal
                isOpen={showDownloadModal}
                onClose={() => setShowDownloadModal(false)}
            />
        </footer>
    );
};
