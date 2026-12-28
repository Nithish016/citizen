import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router-dom';
import { AlertCircle, Database, LogIn } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { usePlatform } from '../context/PlatformContext';
import { formatApiError } from '../utils/formatters';

export default function LoginPage() {
  const { login } = useAuth();
  const { health, t } = usePlatform();
  const navigate = useNavigate();
  const location = useLocation();
  const redirectTo = location.state?.from || '/citizen/dashboard';
  const dbUnavailable = health?.database?.status === 'NOT_CONFIGURED';

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');

    if (!email.trim() || !password) {
      setError('Email and password are required.');
      return;
    }

    setSubmitting(true);
    try {
      const res = await login({ email: email.trim(), password });
      const role = res?.data?.user?.role || res?.user?.role;
      if (role === 'REVIEWER' || role === 'CITY_ADMIN' || role === 'PLATFORM_ADMIN') {
        navigate('/admin/dashboard', { replace: true });
      } else {
        navigate(redirectTo, { replace: true });
      }
    } catch (err) {
      const status = err?.response?.status;
      if (status === 503) {
        setError(err?.response?.data?.message || t('auth.dbNotConfigured'));
      } else if (status === 404 || status === 405) {
        setError('Authentication service is unavailable.');
      } else {
        setError(formatApiError(err, 'Invalid email or password.'));
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="max-w-md mx-auto py-6">
      <div className="glass-card p-7 space-y-6">
        <div>
          <h1 className="font-display text-2xl font-bold text-white">{t('auth.signInTitle')}</h1>
          <p className="text-sm text-slate-400 mt-1">
            {t('auth.signInSubtitle')}
          </p>
        </div>

        {dbUnavailable && (
          <div className="p-3.5 rounded-xl bg-amber-500/10 border border-amber-500/30 text-amber-200 text-xs flex items-start gap-2">
            <Database className="w-4 h-4 text-amber-300 shrink-0 mt-0.5" />
            <span>{t('auth.dbNotConfigured')}</span>
          </div>
        )}

        {error && (
          <div className="p-3.5 rounded-xl bg-rose-500/10 border border-rose-500/30 text-rose-200 text-xs flex items-start gap-2">
            <AlertCircle className="w-4 h-4 text-rose-400 shrink-0 mt-0.5" />
            <span>{error}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4">
          <div className="space-y-1.5">
            <label className="text-xs font-medium text-slate-300">{t('auth.emailLabel')}</label>
            <input
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="citizen@hyderabad.in"
              className="input-field"
              required
            />
          </div>

          <div className="space-y-1.5">
            <label className="text-xs font-medium text-slate-300">{t('auth.passwordLabel')}</label>
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="Enter your password"
              className="input-field"
              required
            />
          </div>

          <button
            type="submit"
            disabled={submitting}
            className="w-full inline-flex items-center justify-center gap-2 py-2.5 rounded-xl bg-cyan-400 hover:bg-cyan-300 text-navy-950 font-semibold text-sm transition disabled:opacity-50"
          >
            <LogIn className="w-4 h-4" />
            {submitting ? t('auth.signingIn') : t('auth.signInBtn')}
          </button>
        </form>

        <p className="text-xs text-slate-400 text-center">
          {t('auth.newUserPrompt')}{' '}
          <Link to="/register" className="text-cyan-300 hover:text-cyan-200 font-medium">
            {t('auth.createAccountLink')}
          </Link>
        </p>
      </div>
    </div>
  );
}
