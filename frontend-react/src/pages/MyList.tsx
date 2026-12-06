import { useState, useEffect } from 'react';
import { useMyList } from '../hooks/useMyList';
import { useAuth } from '../context/AuthContext';
import { useTheme } from '../context/ThemeContext';
import { Layout } from '../components/Layout';
import { MovieCard } from '../components/MovieCard';
import DevicePairPage from './DevicePairPage';
import { accountAPI, exploreAPI } from '../api/client';
import type { Device, ExploreMovie } from '../api/client';
import type { Movie } from '../types';
import {
    User, Monitor, LogOut, Trash2, Shield, Copy, Check,
    RefreshCw, Eye, EyeOff, AlertTriangle, Compass, Clock, Bookmark,
    Settings, Lock, X, Sun, Moon, Globe
} from 'lucide-react';
import { useLang } from '../context/LanguageContext';

type TabId = 'explore' | 'history' | 'saved' | 'account';

const TABS: { id: TabId; labelKey: 'explore' | 'history' | 'savedMovies' | 'account'; icon: typeof User; authRequired: boolean }[] = [
    { id: 'explore', labelKey: 'explore', icon: Compass, authRequired: true },
    { id: 'history', labelKey: 'history', icon: Clock, authRequired: false },
    { id: 'saved', labelKey: 'savedMovies', icon: Bookmark, authRequired: false },
    { id: 'account', labelKey: 'account', icon: Settings, authRequired: true },
];

export default function MyList() {
    const { savedMovies, watchHistory, setWatchHistory } = useMyList();
    const { user, isAuthenticated, logout } = useAuth();
    const { t, lang } = useLang();
    const [tab, setTab] = useState<TabId>('history');
    const [showPairModal, setShowPairModal] = useState(false);

    const visibleTabs = TABS.filter(tItem => !tItem.authRequired || isAuthenticated);
    const currentTab = visibleTabs.find(tItem => tItem.id === tab) ? tab : visibleTabs[0]?.id || 'history';
    const isVi = lang === 'vi';

    return (
        <Layout>
            <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-10 py-6 space-y-6">
                {/* Header + Segmented Tab Bar */}
                <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 border-b border-[var(--separator)] pb-5">
                    <div className="space-y-1">
                        <h1 className="text-2xl sm:text-3xl font-bold tracking-tight text-[var(--text-primary)]">
                            {isVi ? 'Thư Viện Của Tôi' : 'My Library'}
                        </h1>
                        <p className="text-sm text-[var(--text-muted)]">
                            {isVi ? 'Lịch sử xem, phim đã lưu và cài đặt tài khoản.' : 'Watch history, saved titles, and account preferences.'}
                        </p>
                    </div>

                    <div className="overflow-x-auto scrollbar-hide">
                        <div className="inline-flex items-center p-1 rounded-2xl bg-[var(--bg-secondary)] border border-[var(--border-subtle)] gap-1 min-w-max">
                            {visibleTabs.map(({ id, labelKey, icon: Icon }) => {
                                const active = currentTab === id;
                                return (
                                    <button
                                        key={id}
                                        type="button"
                                        onClick={() => setTab(id)}
                                        tabIndex={0}
                                        className={`min-h-[40px] flex items-center gap-2 px-4 py-1.5 text-xs sm:text-sm font-semibold rounded-xl transition-colors whitespace-nowrap ${
                                            active
                                                ? 'bg-[var(--accent)] text-[var(--accent-contrast)] shadow-sm'
                                                : 'text-[var(--text-secondary)] hover:text-[var(--text-primary)]'
                                        }`}
                                    >
                                        <Icon size={15} />
                                        <span>{t[labelKey] as string}</span>
                                    </button>
                                );
                            })}
                        </div>
                    </div>
                </div>

                {/* Tab Content */}
                <div className="pb-8">
                    {currentTab === 'explore' && isAuthenticated && <ExploreTab />}
                    {currentTab === 'history' && (
                        <HistoryTab
                            items={watchHistory}
                            emptyKey="noWatchHistoryYet"
                            hintKey="startWatchingHint"
                            onRemove={(movieId: string) => {
                                setWatchHistory(watchHistory.filter(m => m.id !== movieId));
                            }}
                        />
                    )}
                    {currentTab === 'saved' && (
                        <HistoryTab
                            items={savedMovies}
                            emptyKey="noSavedMovies"
                            hintKey="savedMoviesHint"
                        />
                    )}
                    {currentTab === 'account' && isAuthenticated && (
                        <AccountSettings user={user!} logout={logout} onShowPair={() => setShowPairModal(true)} />
                    )}

                    {!isAuthenticated && (currentTab === 'explore' || currentTab === 'account') && (
                        <div className="flex flex-col items-center justify-center py-20 text-[var(--text-muted)]">
                            <User size={44} className="mb-3 opacity-30" />
                            <p className="text-base font-medium text-[var(--text-primary)]">{t.signInToExplore}</p>
                            <p className="text-sm mt-1">{t.signInToSync}</p>
                        </div>
                    )}
                </div>
            </div>

            {showPairModal && <DevicePairPage onClose={() => setShowPairModal(false)} />}
        </Layout>
    );
}

function ExploreTab() {
    const [movies, setMovies] = useState<ExploreMovie[]>([]);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');
    const { t } = useLang();

    async function loadExplore(showSpinner = false) {
        if (showSpinner) {
            setLoading(true);
            setError('');
        }
        try {
            const res = await exploreAPI.getRelated();
            setMovies(Array.isArray(res) ? [...res].sort((a, b) => (b.year || 0) - (a.year || 0)) : []);
        } catch {
            setError(t.loadingError as string);
        }
        setLoading(false);
    }

    /* eslint-disable react-hooks/set-state-in-effect */
    useEffect(() => { loadExplore(); }, []);
    /* eslint-enable react-hooks/set-state-in-effect */

    return (
        <div>
            <div className="flex items-center gap-3 mb-6">
                <div className="w-10 h-10 rounded-xl bg-[var(--accent-bg)] text-[var(--accent)] flex items-center justify-center">
                    <Compass size={18} />
                </div>
                <h2 className="text-lg sm:text-xl font-bold text-[var(--text-primary)]">{t.exploreTitle as string}</h2>
                <button
                    type="button"
                    onClick={() => loadExplore(true)}
                    aria-label="Refresh recommendations"
                    className="ml-auto min-w-[44px] min-h-[44px] flex items-center justify-center text-[var(--text-muted)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-secondary)] rounded-full transition-colors"
                >
                    <RefreshCw size={17} className={loading ? 'animate-spin' : ''} />
                </button>
            </div>

            {loading ? (
                <div className="flex items-center justify-center py-20">
                    <div className="w-8 h-8 border-2 border-[var(--accent)] border-t-transparent rounded-full animate-spin" />
                </div>
            ) : error ? (
                <div className="flex flex-col items-center justify-center py-20 text-[var(--text-muted)]">
                    <p className="text-sm mb-3">{error}</p>
                    <button
                        type="button"
                        onClick={() => loadExplore(true)}
                        className="min-h-[44px] px-5 py-2 text-sm font-semibold text-[var(--accent-contrast)] bg-[var(--accent)] hover:bg-[var(--accent-hover)] rounded-full transition-colors"
                    >
                        {t.retry as string}
                    </button>
                </div>
            ) : movies.length > 0 ? (
                <div className="grid grid-cols-2 sm:grid-cols-4 xl:grid-cols-6 gap-3 sm:gap-4">
                    {movies.map((movie, index) => (
                        <MovieCard key={`${movie.id}-${index}`} movie={movie} />
                    ))}
                </div>
            ) : (
                <div className="flex flex-col items-center justify-center py-20 text-[var(--text-muted)] bg-[var(--bg-secondary)] rounded-2xl border border-[var(--border-subtle)]">
                    <Compass size={44} className="mb-3 opacity-40" />
                    <p className="text-base font-medium text-[var(--text-primary)]">{t.exploreEmpty as string}</p>
                    <p className="text-sm mt-1">{t.exploreEmptyHint as string}</p>
                </div>
            )}
        </div>
    );
}

function HistoryTab({ items, emptyKey, hintKey, onRemove }: { items: Movie[]; emptyKey: string; hintKey: string; onRemove?: (id: string) => void }) {
    const { t } = useLang();
    return (
        <div>
            {items.length > 0 ? (
                <div className="grid grid-cols-2 sm:grid-cols-4 xl:grid-cols-6 gap-3 sm:gap-4">
                    {items.map((movie, index: number) => (
                        <div key={`${movie.id}-${index}`} className="relative group">
                            <MovieCard movie={movie} />
                            {onRemove && (
                                <button
                                    type="button"
                                    onClick={(e) => { e.preventDefault(); onRemove(movie.id); }}
                                    className="absolute top-2 right-2 z-20 min-w-[36px] min-h-[36px] flex items-center justify-center rounded-full bg-black/75 text-white hover:bg-red-600 transition-colors shadow"
                                    aria-label={`Remove ${movie.title}`}
                                >
                                    <X size={15} />
                                </button>
                            )}
                        </div>
                    ))}
                </div>
            ) : (
                <div className="flex flex-col items-center justify-center py-20 text-[var(--text-muted)] bg-[var(--bg-secondary)] rounded-2xl border border-[var(--border-subtle)] px-4 text-center">
                    <p className="text-base font-semibold text-[var(--text-primary)]">{t[emptyKey as keyof typeof t] as string}</p>
                    <p className="text-sm mt-1">{t[hintKey as keyof typeof t] as string}</p>
                </div>
            )}
        </div>
    );
}

function AccountSettings({ user, logout, onShowPair }: { user: { id: number; name: string; email: string }; logout: () => void; onShowPair: () => void }) {
    const [devices, setDevices] = useState<Device[]>([]);
    const [loadingDevices, setLoadingDevices] = useState(true);
    const [removingId, setRemovingId] = useState<number | null>(null);
    const { t, lang, toggleLang } = useLang();
    const { themePreference, setTheme } = useTheme();
    const isVi = lang === 'vi';

    const [currentPw, setCurrentPw] = useState('');
    const [newPw, setNewPw] = useState('');
    const [confirmPw, setConfirmPw] = useState('');
    const [showCurrentPw, setShowCurrentPw] = useState(false);
    const [showNewPw, setShowNewPw] = useState(false);
    const [pwError, setPwError] = useState('');
    const [pwSuccess, setPwSuccess] = useState('');
    const [changingPw, setChangingPw] = useState(false);

    const [recoveryKey, setRecoveryKey] = useState('');
    const [keyCopied, setKeyCopied] = useState(false);
    const [generatingKey, setGeneratingKey] = useState(false);
    const [keyShown, setKeyShown] = useState(false);
    const [keyError, setKeyError] = useState('');

    async function loadDevices(showSpinner = false) {
        if (showSpinner) setLoadingDevices(true);
        try { setDevices(await accountAPI.getDevices()); } catch { /* ignore */ }
        setLoadingDevices(false);
    }

    /* eslint-disable react-hooks/set-state-in-effect */
    useEffect(() => { loadDevices(); }, []);
    /* eslint-enable react-hooks/set-state-in-effect */

    async function handleRemoveDevice(deviceId: number) {
        setRemovingId(deviceId);
        try {
            await accountAPI.removeDevice(deviceId);
            setDevices(devices.filter(d => d.id !== deviceId));
        } catch { /* ignore */ }
        setRemovingId(null);
    }

    async function handleChangePassword() {
        setPwError(''); setPwSuccess('');
        if (!currentPw || !newPw) { setPwError(t.fillAllFields as string); return; }
        if (newPw.length < 6) { setPwError(t.passwordMinLength as string); return; }
        if (newPw !== confirmPw) { setPwError(t.passwordMismatch as string); return; }
        setChangingPw(true);
        try {
            await accountAPI.changePassword(currentPw, newPw);
            setPwSuccess(t.passwordChanged as string);
            setCurrentPw(''); setNewPw(''); setConfirmPw('');
        } catch (e) { setPwError(e instanceof Error ? e.message : (t.passwordChangeFailed as string)); }
        setChangingPw(false);
    }

    async function handleGenerateKey() {
        setGeneratingKey(true);
        setKeyError('');
        try {
            const data = await accountAPI.generateRecoveryKey();
            setRecoveryKey(data.key);
            setKeyShown(true);
            setKeyCopied(false);
        } catch (e) {
            setKeyError(e instanceof Error ? e.message : (t.keyGeneratedError as string));
        }
        setGeneratingKey(false);
    }

    function copyKey() {
        navigator.clipboard?.writeText(recoveryKey);
        setKeyCopied(true);
        setTimeout(() => setKeyCopied(false), 2000);
    }

    return (
        <div className="max-w-4xl mx-auto space-y-6">
            {/* Profile Summary Card */}
            <div className="bg-[var(--bg-secondary)] border border-[var(--border-subtle)] rounded-3xl p-5 sm:p-6">
                <div className="flex flex-col sm:flex-row items-start sm:items-center gap-4 sm:gap-5">
                    <div className="w-16 h-16 rounded-full bg-[var(--accent)] text-[var(--accent-contrast)] flex items-center justify-center shrink-0 text-2xl font-bold shadow">
                        {user.name.charAt(0).toUpperCase()}
                    </div>
                    <div className="flex-1 min-w-0">
                        <h2 className="text-xl font-bold text-[var(--text-primary)] truncate">{user.name}</h2>
                        <p className="text-sm text-[var(--text-muted)] truncate">{user.email}</p>
                    </div>
                    <div className="flex items-center gap-2 flex-wrap">
                        <button
                            type="button"
                            onClick={onShowPair}
                            className="min-h-[42px] inline-flex items-center gap-1.5 px-4 py-2 text-xs font-semibold text-[var(--accent)] bg-[var(--accent-bg)] hover:bg-[var(--accent-bg-hover)] rounded-full transition-colors"
                        >
                            <Monitor size={14} />
                            <span>{t.pairDevice as string}</span>
                        </button>
                        <button
                            type="button"
                            onClick={logout}
                            className="min-h-[42px] inline-flex items-center gap-1.5 px-4 py-2 text-xs font-semibold text-red-500 bg-red-500/10 hover:bg-red-500/20 rounded-full transition-colors"
                        >
                            <LogOut size={14} />
                            <span>{t.logout as string}</span>
                        </button>
                    </div>
                </div>
            </div>

            {/* Preferences Card (Appearance & Language) */}
            <div className="bg-[var(--bg-secondary)] border border-[var(--border-subtle)] rounded-3xl p-5 sm:p-6 divide-y divide-[var(--separator)]">
                <div className="pb-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
                    <div>
                        <h3 className="text-sm font-semibold text-[var(--text-primary)]">{isVi ? 'Giao diện' : 'Appearance'}</h3>
                        <p className="text-xs text-[var(--text-muted)]">{isVi ? 'Tùy chỉnh chế độ sáng/tối theo hệ thống.' : 'Match system appearance or pick Dark/Light.'}</p>
                    </div>
                    <div className="inline-flex items-center p-1 rounded-full bg-[var(--bg-tertiary)] border border-[var(--border-subtle)] self-start sm:self-auto">
                        {([
                            { id: 'dark', icon: Moon, label: isVi ? 'Tối' : 'Dark' },
                            { id: 'light', icon: Sun, label: isVi ? 'Sáng' : 'Light' },
                            { id: 'system', icon: Monitor, label: isVi ? 'Tự động' : 'System' },
                        ] as const).map((opt) => {
                            const Icon = opt.icon;
                            const active = themePreference === opt.id;
                            return (
                                <button
                                    key={opt.id}
                                    type="button"
                                    onClick={() => setTheme(opt.id)}
                                    className={`min-h-[34px] px-3 py-1 rounded-full inline-flex items-center gap-1.5 text-xs font-semibold transition-colors ${
                                        active
                                            ? 'bg-[var(--accent)] text-[var(--accent-contrast)]'
                                            : 'text-[var(--text-muted)] hover:text-[var(--text-primary)]'
                                    }`}
                                >
                                    <Icon size={13} />
                                    <span>{opt.label}</span>
                                </button>
                            );
                        })}
                    </div>
                </div>

                <div className="pt-4 flex items-center justify-between gap-3">
                    <div>
                        <h3 className="text-sm font-semibold text-[var(--text-primary)]">{isVi ? 'Ngôn ngữ' : 'Language'}</h3>
                        <p className="text-xs text-[var(--text-muted)]">{isVi ? 'Chuyển đổi giữa Tiếng Việt và English.' : 'Switch interface language.'}</p>
                    </div>
                    <button
                        type="button"
                        onClick={toggleLang}
                        className="min-h-[40px] inline-flex items-center gap-2 px-4 py-2 rounded-full bg-[var(--bg-tertiary)] hover:bg-[var(--bg-elevated)] text-xs font-semibold text-[var(--text-primary)] transition-colors"
                    >
                        <Globe size={14} className="text-[var(--accent)]" />
                        <span>{isVi ? 'Tiếng Việt' : 'English'}</span>
                    </button>
                </div>
            </div>

            <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
                <div className="space-y-6">
                    {/* Change Password */}
                    <div className="bg-[var(--bg-secondary)] border border-[var(--border-subtle)] rounded-3xl p-5 sm:p-6">
                        <div className="flex items-center gap-3 mb-5">
                            <div className="w-9 h-9 rounded-xl bg-[var(--accent-bg)] text-[var(--accent)] flex items-center justify-center">
                                <Lock size={16} />
                            </div>
                            <h3 className="font-semibold text-[var(--text-primary)]">{t.changePassword as string}</h3>
                        </div>
                        <div className="space-y-3">
                            <div className="relative">
                                <input
                                    type={showCurrentPw ? 'text' : 'password'}
                                    value={currentPw}
                                    onChange={e => setCurrentPw(e.target.value)}
                                    placeholder={t.currentPassword as string}
                                    className="w-full min-h-[44px] px-3.5 py-2.5 pr-11 text-sm bg-[var(--bg-tertiary)] border border-[var(--border-subtle)] rounded-xl text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none focus:border-[var(--accent)] transition-colors"
                                />
                                <button type="button" onClick={() => setShowCurrentPw(!showCurrentPw)} aria-label="Toggle password visibility" className="absolute right-1.5 top-1/2 -translate-y-1/2 min-w-[38px] min-h-[38px] flex items-center justify-center text-[var(--text-muted)] hover:text-[var(--text-primary)]">
                                    {showCurrentPw ? <EyeOff size={16} /> : <Eye size={16} />}
                                </button>
                            </div>
                            <div className="relative">
                                <input
                                    type={showNewPw ? 'text' : 'password'}
                                    value={newPw}
                                    onChange={e => setNewPw(e.target.value)}
                                    placeholder={`${t.newPassword as string} ${t.passwordMinHint as string}`}
                                    className="w-full min-h-[44px] px-3.5 py-2.5 pr-11 text-sm bg-[var(--bg-tertiary)] border border-[var(--border-subtle)] rounded-xl text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none focus:border-[var(--accent)] transition-colors"
                                />
                                <button type="button" onClick={() => setShowNewPw(!showNewPw)} aria-label="Toggle new password visibility" className="absolute right-1.5 top-1/2 -translate-y-1/2 min-w-[38px] min-h-[38px] flex items-center justify-center text-[var(--text-muted)] hover:text-[var(--text-primary)]">
                                    {showNewPw ? <EyeOff size={16} /> : <Eye size={16} />}
                                </button>
                            </div>
                            <input
                                type="password"
                                value={confirmPw}
                                onChange={e => setConfirmPw(e.target.value)}
                                placeholder={t.confirmPassword as string}
                                className="w-full min-h-[44px] px-3.5 py-2.5 text-sm bg-[var(--bg-tertiary)] border border-[var(--border-subtle)] rounded-xl text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none focus:border-[var(--accent)] transition-colors"
                            />
                            {pwError && <p className="text-xs text-red-500 flex items-center gap-1"><AlertTriangle size={12} />{pwError}</p>}
                            {pwSuccess && <p className="text-xs text-emerald-500">{pwSuccess}</p>}
                            <button
                                type="button"
                                onClick={handleChangePassword}
                                disabled={changingPw}
                                className="w-full min-h-[44px] py-2.5 text-sm font-semibold text-[var(--accent-contrast)] bg-[var(--accent)] hover:bg-[var(--accent-hover)] rounded-full transition-colors disabled:opacity-50"
                            >
                                {changingPw ? (t.changing as string) : (t.changePasswordBtn as string)}
                            </button>
                        </div>
                    </div>

                    {/* Recovery Key */}
                    <div className="bg-[var(--bg-secondary)] border border-[var(--border-subtle)] rounded-3xl p-5 sm:p-6">
                        <div className="flex items-center gap-3 mb-3">
                            <div className="w-9 h-9 rounded-xl bg-amber-500/15 text-amber-500 flex items-center justify-center">
                                <Shield size={16} />
                            </div>
                            <h3 className="font-semibold text-[var(--text-primary)]">{t.recoverAccount as string}</h3>
                        </div>
                        <p className="text-sm text-[var(--text-muted)] mb-4 leading-relaxed">{t.recoverDescription as string}</p>
                        {keyError && <p className="text-xs text-red-500 mb-2 flex items-center gap-1"><AlertTriangle size={12} />{keyError}</p>}
                        {keyShown && recoveryKey ? (
                            <div className="space-y-3">
                                <div className="flex items-start gap-2 p-3 bg-amber-500/10 rounded-xl border border-amber-500/25">
                                    <AlertTriangle size={16} className="text-amber-500 shrink-0 mt-0.5" />
                                    <p className="text-xs text-amber-600 dark:text-amber-300">{t.saveKeySafely as string}</p>
                                </div>
                                <div className="flex items-center gap-2">
                                    <code className="flex-1 px-3 py-2.5 text-sm font-mono bg-[var(--bg-tertiary)] border border-[var(--border-subtle)] rounded-xl text-[var(--accent)] select-all break-all">{recoveryKey}</code>
                                    <button type="button" onClick={copyKey} aria-label="Copy recovery key" className="min-w-[44px] min-h-[44px] flex items-center justify-center text-[var(--text-muted)] hover:text-[var(--text-primary)] bg-[var(--bg-tertiary)] hover:bg-[var(--bg-elevated)] rounded-xl transition-colors shrink-0 border border-[var(--border-subtle)]">
                                        {keyCopied ? <Check size={16} className="text-emerald-500" /> : <Copy size={16} />}
                                    </button>
                                </div>
                                <button type="button" onClick={handleGenerateKey} disabled={generatingKey} className="w-full min-h-[44px] py-2 text-sm font-semibold text-[var(--text-primary)] bg-[var(--bg-tertiary)] hover:bg-[var(--bg-elevated)] rounded-full transition-colors disabled:opacity-50 border border-[var(--border-subtle)]">
                                    {generatingKey ? (t.generating as string) : (t.generateNewKey as string)}
                                </button>
                            </div>
                        ) : (
                            <button type="button" onClick={handleGenerateKey} disabled={generatingKey} className="w-full min-h-[44px] py-2.5 text-sm font-semibold text-[var(--accent-contrast)] bg-[var(--accent)] hover:bg-[var(--accent-hover)] rounded-full transition-colors disabled:opacity-50">
                                {generatingKey ? (t.generating as string) : (t.createRecoveryKey as string)}
                            </button>
                        )}
                    </div>
                </div>

                {/* Connected Devices */}
                <div className="bg-[var(--bg-secondary)] border border-[var(--border-subtle)] rounded-3xl p-5 sm:p-6 h-fit">
                    <div className="flex items-center justify-between mb-5">
                        <div className="flex items-center gap-3">
                            <div className="w-9 h-9 rounded-xl bg-[var(--accent-bg)] text-[var(--accent)] flex items-center justify-center">
                                <Monitor size={16} />
                            </div>
                            <h3 className="font-semibold text-[var(--text-primary)]">{t.connectedDevices as string}</h3>
                            <span className="text-xs px-2 py-0.5 rounded-full bg-[var(--bg-tertiary)] text-[var(--text-muted)] tabular-nums">{devices.length}</span>
                        </div>
                        <button type="button" onClick={() => loadDevices(true)} aria-label="Refresh devices" className="min-w-[40px] min-h-[40px] flex items-center justify-center text-[var(--text-muted)] hover:text-[var(--text-primary)] hover:bg-[var(--bg-tertiary)] rounded-full transition-colors">
                            <RefreshCw size={15} className={loadingDevices ? 'animate-spin' : ''} />
                        </button>
                    </div>
                    {loadingDevices ? (
                        <div className="flex items-center justify-center py-8">
                            <div className="w-6 h-6 border-2 border-[var(--accent)] border-t-transparent rounded-full animate-spin" />
                        </div>
                    ) : devices.length === 0 ? (
                        <div className="text-center py-8">
                            <Monitor size={32} className="mx-auto mb-2 opacity-30 text-[var(--text-muted)]" />
                            <p className="text-sm text-[var(--text-muted)]">{t.noDevices as string}</p>
                        </div>
                    ) : (
                        <div className="space-y-2">
                            {devices.map(device => (
                                <div key={device.id} className="flex items-center justify-between py-2.5 px-3.5 bg-[var(--bg-tertiary)] rounded-2xl">
                                    <div className="flex items-center gap-3 min-w-0">
                                        <Monitor size={16} className="text-[var(--text-muted)] shrink-0" />
                                        <div className="min-w-0">
                                            <p className="text-sm font-medium text-[var(--text-primary)] truncate">{device.name}</p>
                                            <p className="text-xs text-[var(--text-muted)] tabular-nums">{new Date(device.created_at).toLocaleDateString(lang === 'vi' ? 'vi-VN' : 'en-US')}</p>
                                        </div>
                                    </div>
                                    <button
                                        type="button"
                                        onClick={() => handleRemoveDevice(device.id)}
                                        disabled={removingId === device.id}
                                        aria-label={`Remove ${device.name}`}
                                        className="min-w-[40px] min-h-[40px] flex items-center justify-center text-red-500 hover:bg-red-500/15 rounded-full transition-colors disabled:opacity-50 shrink-0"
                                    >
                                        <Trash2 size={15} />
                                    </button>
                                </div>
                            ))}
                        </div>
                    )}
                </div>
            </div>
        </div>
    );
}
