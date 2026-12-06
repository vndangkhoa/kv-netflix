import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { authAPI } from '../api/client';
import { useAuth } from '../context/AuthContext';
import { useLang } from '../context/LanguageContext';

export default function DeviceLoginPage() {
    const [code, setCode] = useState('');
    const [error, setError] = useState('');
    const [loading, setLoading] = useState(false);
    const navigate = useNavigate();
    const { loginWithToken } = useAuth();
    const { t } = useLang();

    const handleLogin = async (e: React.FormEvent) => {
        e.preventDefault();
        setError('');
        setLoading(true);
        try {
            const res = await authAPI.loginWithCode(code);
            loginWithToken(res.token, res.user);
            navigate('/');
        } catch (err) {
            setError(err instanceof Error ? err.message : t.invalidOrExpiredCode);
        } finally {
            setLoading(false);
        }
    };

    return (
        <div className="min-h-screen bg-[var(--bg-primary)] flex items-center justify-center px-4 safe-area-top safe-area-bottom">
            <div className="w-full max-w-sm bg-[var(--bg-secondary)] border border-[var(--border-subtle)] rounded-3xl p-6 shadow-xl">
                <div className="text-center mb-6">
                    <h1 className="text-2xl font-bold text-[var(--text-primary)] mb-1.5">{t.pairDevice}</h1>
                    <p className="text-[var(--text-muted)] text-sm">{t.enterCodeFromDevice}</p>
                </div>

                {error && (
                    <div className="bg-red-500/10 border border-red-500/30 text-red-500 text-sm px-4 py-2.5 rounded-xl mb-4">
                        {error}
                    </div>
                )}

                <form onSubmit={handleLogin} className="space-y-4">
                    <input
                        type="text"
                        value={code}
                        onChange={(e) => setCode(e.target.value.replace(/\D/g, '').slice(0, 6))}
                        maxLength={6}
                        className="w-full min-h-[54px] px-3 py-3 bg-[var(--bg-tertiary)] border border-[var(--border-primary)] rounded-2xl text-[var(--text-primary)] text-center text-3xl tracking-[0.5em] font-mono tabular-nums focus:outline-none focus:border-[var(--accent)]"
                        placeholder="000000"
                        autoFocus
                    />
                    <button
                        type="submit"
                        disabled={code.length < 6 || loading}
                        className="w-full min-h-[44px] py-3 bg-[var(--accent)] hover:bg-[var(--accent-hover)] disabled:opacity-50 text-[var(--accent-contrast)] text-sm font-semibold rounded-full transition-colors"
                    >
                        {loading ? t.loggingIn : t.login}
                    </button>
                </form>

                <p className="text-center text-xs text-[var(--text-muted)] mt-5">
                    <button type="button" onClick={() => navigate('/')} className="text-[var(--accent)] hover:underline font-semibold px-2 py-1">
                        {t.backToHome}
                    </button>
                </p>
            </div>
        </div>
    );
}
