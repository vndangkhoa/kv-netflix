import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ArrowLeft, Puzzle, Plus, RefreshCw, Trash2, AlertTriangle, Film } from 'lucide-react';
import { addonsAPI, type ScraperAddon } from '../api/client';

export default function ExtensionsPage() {
    const [addons, setAddons] = useState<ScraperAddon[]>([]);
    const [loading, setLoading] = useState(true);
    const [addonUrl, setAddonUrl] = useState('');
    const [submitting, setSubmitting] = useState(false);
    const [error, setError] = useState<string | null>(null);
    const [success, setSuccess] = useState<string | null>(null);

    const loadAll = async () => {
        setLoading(true);
        setError(null);
        try {
            const res = await addonsAPI.list();
            setAddons(res.addons || []);
        } catch (err) {
            setError(err instanceof Error ? err.message : 'Failed to load external scraper sources');
        } finally {
            setLoading(false);
        }
    };

    useEffect(() => {
        loadAll();
    }, []);

    const handleAdd = async (e: React.FormEvent) => {
        e.preventDefault();
        if (!addonUrl.trim()) return;
        setSubmitting(true);
        setError(null);
        setSuccess(null);
        try {
            const created = await addonsAPI.add(addonUrl.trim());
            setAddonUrl('');
            setSuccess(`Connected "${created.name}" (${created.source_count} source(s)).`);
            await loadAll();
        } catch (err) {
            setError(err instanceof Error ? err.message : 'Failed to connect scraper URL');
        } finally {
            setSubmitting(false);
        }
    };

    const handleToggle = async (addon: ScraperAddon) => {
        setError(null);
        try {
            const updated = await addonsAPI.toggle(addon.id, !addon.enabled);
            setAddons(prev => prev.map(a => (a.id === addon.id ? updated : a)));
        } catch (err) {
            setError(err instanceof Error ? err.message : 'Failed to update source state');
        }
    };

    const handleRefresh = async (id: number) => {
        setError(null);
        try {
            await addonsAPI.refresh(id);
            setSuccess('Scraper manifest refreshed.');
            await loadAll();
        } catch (err) {
            setError(err instanceof Error ? err.message : 'Failed to refresh manifest');
        }
    };

    const handleRemove = async (id: number) => {
        setError(null);
        try {
            await addonsAPI.remove(id);
            setSuccess('Scraper source removed.');
            await loadAll();
        } catch (err) {
            setError(err instanceof Error ? err.message : 'Failed to remove scraper source');
        }
    };

    const enabledCount = addons.filter(a => a.enabled).length;
    const allDisabled = addons.length > 0 && enabledCount === 0;

    return (
        <div className="min-h-screen bg-[var(--bg-primary)] text-[var(--text-primary)] px-4 sm:px-8 py-6 sm:py-10 safe-area-top safe-area-bottom">
            <div className="max-w-4xl mx-auto space-y-6">
                {/* Header */}
                <div className="flex flex-wrap items-center justify-between gap-4 border-b border-[var(--separator)] pb-5">
                    <div className="flex items-center gap-3.5">
                        <Link
                            to="/"
                            className="min-w-[44px] min-h-[44px] flex items-center justify-center rounded-full bg-[var(--bg-secondary)] border border-[var(--border-subtle)] hover:border-[var(--accent)]/50 transition-colors"
                            aria-label="Back to home"
                        >
                            <ArrowLeft className="w-5 h-5" />
                        </Link>
                        <div>
                            <h1 className="text-xl sm:text-2xl font-bold flex items-center gap-2 tracking-tight">
                                <Puzzle className="w-5 h-5 text-[var(--accent)]" />
                                External Scraper Sources
                            </h1>
                            <p className="text-sm text-[var(--text-muted)]">
                                Connect one or more external scraper microservice URLs. Movies &amp; episode servers are deduplicated automatically.
                            </p>
                        </div>
                    </div>

                    {enabledCount > 0 && (
                        <Link
                            to="/"
                            className="min-h-[44px] inline-flex items-center gap-2 px-5 py-2 rounded-full bg-[var(--accent)] text-[var(--accent-contrast)] font-semibold text-sm hover:bg-[var(--accent-hover)] transition-colors"
                        >
                            <Film className="w-4 h-4" />
                            Browse Movies
                        </Link>
                    )}
                </div>

                {allDisabled && (
                    <div className="rounded-2xl border border-amber-500/35 bg-amber-500/10 px-4 py-3.5 text-sm text-amber-600 dark:text-amber-200 flex items-center gap-2.5">
                        <AlertTriangle className="w-4 h-4 text-amber-500 shrink-0" />
                        All connected scraper addons are toggled OFF. Turn ON at least one source below to load movies.
                    </div>
                )}

                {error && (
                    <div className="rounded-2xl border border-red-500/35 bg-red-500/10 px-4 py-3.5 text-sm text-red-500 dark:text-red-200">
                        {error}
                    </div>
                )}

                {success && (
                    <div className="rounded-2xl border border-emerald-500/35 bg-emerald-500/10 px-4 py-3.5 text-sm text-emerald-600 dark:text-emerald-200">
                        {success}
                    </div>
                )}

                {/* Add Scraper Form */}
                <form
                    onSubmit={handleAdd}
                    className="rounded-3xl bg-[var(--bg-secondary)] border border-[var(--border-subtle)] p-5 sm:p-6 space-y-3"
                >
                    <label htmlFor="addon-url-input" className="block text-sm font-medium text-[var(--text-secondary)]">
                        Scraper Addon URL (full URL or hostname, e.g. <code>scraper-test.khoavo.vndns.net</code>)
                    </label>
                    <div className="flex flex-col sm:flex-row gap-3">
                        <input
                            id="addon-url-input"
                            type="text"
                            value={addonUrl}
                            onChange={e => setAddonUrl(e.target.value)}
                            placeholder="https://your-scraper.example.com"
                            className="flex-1 min-h-[44px] px-4 py-2.5 rounded-2xl bg-[var(--bg-tertiary)] border border-[var(--border-subtle)] text-sm text-[var(--text-primary)] placeholder:text-[var(--text-muted)] focus:outline-none focus:border-[var(--accent)]"
                        />
                        <button
                            type="submit"
                            disabled={submitting || !addonUrl.trim()}
                            className="min-h-[44px] inline-flex items-center justify-center gap-2 px-5 py-2.5 rounded-full bg-[var(--accent)] hover:bg-[var(--accent-hover)] text-[var(--accent-contrast)] font-semibold text-sm disabled:opacity-50 transition-colors"
                        >
                            <Plus className="w-4 h-4" />
                            {submitting ? 'Connecting...' : 'Add Scraper URL'}
                        </button>
                    </div>
                </form>

                {/* Connected Addons List */}
                <div className="rounded-3xl bg-[var(--bg-secondary)] border border-[var(--border-subtle)] p-5 sm:p-6 space-y-4">
                    <div className="flex items-center justify-between">
                        <h2 className="text-base font-semibold text-[var(--text-primary)]">
                            Connected Scraper Addons ({addons.length})
                        </h2>
                    </div>

                    {loading ? (
                        <div className="text-sm text-[var(--text-muted)] py-8 text-center">Loading sources...</div>
                    ) : addons.length === 0 ? (
                        <div className="text-sm text-[var(--text-muted)] py-8 text-center">
                            No external scraper URL configured yet. Paste your scraper server URL above.
                        </div>
                    ) : (
                        <div className="divide-y divide-[var(--separator)] rounded-2xl bg-[var(--bg-tertiary)]/55 border border-[var(--border-subtle)] overflow-hidden">
                            {addons.map(addon => (
                                <div
                                    key={addon.id}
                                    className="p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-4"
                                >
                                    <div className="min-w-0 space-y-1">
                                        <div className="flex items-center gap-2 flex-wrap">
                                            <span className="font-semibold text-sm text-[var(--text-primary)]">{addon.name}</span>
                                            {addon.version && (
                                                <span className="text-[11px] px-2 py-0.5 rounded-full bg-[var(--bg-secondary)] text-[var(--text-muted)] tabular-nums">
                                                    v{addon.version}
                                                </span>
                                            )}
                                            <span className="text-[11px] px-2.5 py-0.5 rounded-full bg-[var(--accent-bg)] text-[var(--accent)] font-semibold tabular-nums">
                                                {addon.source_count || 0} upstream source(s)
                                            </span>
                                        </div>
                                        <div className="text-xs text-[var(--text-muted)] truncate">{addon.url}</div>
                                        {addon.description && (
                                            <div className="text-xs text-[var(--text-dim)]">{addon.description}</div>
                                        )}
                                    </div>

                                    <div className="flex items-center gap-2.5 shrink-0">
                                        <button
                                            type="button"
                                            role="switch"
                                            aria-checked={addon.enabled}
                                            aria-label={`Toggle ${addon.name}`}
                                            onClick={() => handleToggle(addon)}
                                            className={`relative inline-flex h-7 w-12 items-center rounded-full transition-colors ${
                                                addon.enabled ? 'bg-emerald-500' : 'bg-zinc-600'
                                            }`}
                                        >
                                            <span
                                                className={`inline-block h-5 w-5 transform rounded-full bg-white shadow transition-transform ${
                                                    addon.enabled ? 'translate-x-6' : 'translate-x-1'
                                                }`}
                                            />
                                        </button>
                                        <span className="text-xs font-semibold w-8 tabular-nums">
                                            {addon.enabled ? 'ON' : 'OFF'}
                                        </span>
                                        <button
                                            type="button"
                                            onClick={() => handleRefresh(addon.id)}
                                            className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-full bg-[var(--bg-secondary)] hover:bg-[var(--bg-elevated)] transition-colors"
                                            title="Refresh manifest"
                                            aria-label={`Refresh ${addon.name}`}
                                        >
                                            <RefreshCw className="w-4 h-4" />
                                        </button>
                                        <button
                                            type="button"
                                            onClick={() => handleRemove(addon.id)}
                                            className="min-w-[40px] min-h-[40px] flex items-center justify-center rounded-full bg-red-500/10 text-red-500 hover:bg-red-500/20 transition-colors"
                                            title="Remove addon"
                                            aria-label={`Remove ${addon.name}`}
                                        >
                                            <Trash2 className="w-4 h-4" />
                                        </button>
                                    </div>
                                </div>
                            ))}
                        </div>
                    )}
                </div>
            </div>
        </div>
    );
}
