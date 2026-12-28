import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { AlertCircle, CheckCircle2, Shield, UserPlus } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { usePlatform } from '../context/PlatformContext';
import { LANGUAGE_OPTIONS } from '../i18n/translations';
import { fetchCities } from '../services/publicService';
import { formatApiError } from '../utils/formatters';

export default function RegisterPage() {
  const { register } = useAuth();
  const { health, language, setLanguage, t } = usePlatform();
  const navigate = useNavigate();
  const [cities, setCities] = useState([]);
  const dbUnavailable = health?.database?.status === 'NOT_CONFIGURED';

  useEffect(() => {
    fetchCities()
      .then((list) => {
        if (Array.isArray(list)) setCities(list);
      })
      .catch(() => {});
  }, []);

  const [form, setForm] = useState({
    fullName: '',
    email: '',
    phone: '',
    cityId: 'hyd-in',
    preferredLanguage: language || 'en',
    privacyConsent: false,
    password: '',
    confirmPassword: '',
  });
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const updateField = (key, val) => setForm((prev) => ({ ...prev, [key]: val }));

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');

    if (form.fullName.trim().length < 2) {
      setError('Please enter your full name.');
      return;
    }
    if (!form.privacyConsent) {
      setError('Please review and accept the privacy & pilot notice to continue.');
      return;
    }
    if (!/(?=.*[A-Za-z])(?=.*\d).{8,}/.test(form.password)) {
      setError('Password must be at least 8 characters and include at least one letter and one number.');
      return;
    }
    if (form.password !== form.confirmPassword) {
      setError('Passwords do not match.');
      return;
    }

    setSubmitting(true);
    try {
      await register({
        fullName: form.fullName.trim(),
        email: form.email.trim(),
        phone: form.phone.trim(),
        cityId: form.cityId,
        preferredLanguage: form.preferredLanguage,
        privacyConsent: form.privacyConsent,
        password: form.password,
      });
      setLanguage(form.preferredLanguage);
      setSuccess('Account created. Redirecting to onboarding & dashboard...');
      setTimeout(() => navigate('/citizen/dashboard'), 900);
    } catch (err) {
      setError(formatApiError(err, 'Registration failed.'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="max-w-lg mx-auto py-4">
      <div className="glass-card p-7 space-y-6">
        <div className="flex flex-wrap items-start justify-between gap-2">
          <div>
            <h1 className="font-display text-2xl font-bold text-white">
              {t('auth.registerTitle')}
            </h1>
            <p className="text-sm text-slate-400 mt-1">
              {t('auth.registerSubtitle')}
            </p>
          </div>
          <Link to="/onboarding" className="text-xs text-cyan-300 hover:text-cyan-200 underline">
            {t('auth.howItWorks')}
          </Link>
        </div>

        {dbUnavailable && (
          <div className="p-3.5 rounded-xl bg-amber-500/10 border border-amber-500/30 text-amber-200 text-xs flex items-start gap-2">
            <AlertCircle className="w-4 h-4 text-amber-300 shrink-0 mt-0.5" />
            <span>{t('auth.dbNotConfigured')}</span>
          </div>
        )}

        {error && (
          <div className="p-3.5 rounded-xl bg-rose-500/10 border border-rose-500/30 text-rose-200 text-xs flex items-start gap-2">
            <AlertCircle className="w-4 h-4 text-rose-400 shrink-0 mt-0.5" />
            <span>{error}</span>
          </div>
        )}

        {success && (
          <div className="p-3.5 rounded-xl bg-teal-500/10 border border-teal-500/30 text-teal-200 text-xs flex items-center gap-2">
            <CheckCircle2 className="w-4 h-4 text-teal-400" />
            <span>{success}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4">
          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div className="space-y-1.5">
              <label className="text-xs font-medium text-slate-300">{t('auth.fullNameLabel')}</label>
              <input
                type="text"
                value={form.fullName}
                onChange={(e) => updateField('fullName', e.target.value)}
                placeholder="Ananya Rao"
                className="input-field"
                required
              />
            </div>

            <div className="space-y-1.5">
              <label className="text-xs font-medium text-slate-300">{t('auth.cityLabel')}</label>
              <select
                value={form.cityId}
                onChange={(e) => updateField('cityId', e.target.value)}
                className="input-field"
              >
                {cities.length > 0 ? (
                  cities.map((c) => (
                    <option key={c.cityId} value={c.cityId}>
                      {c.name}, {c.state}
                    </option>
                  ))
                ) : (
                  <option value="hyd-in">Hyderabad, Telangana</option>
                )}
              </select>
            </div>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div className="space-y-1.5">
              <label className="text-xs font-medium text-slate-300">{t('auth.emailLabel')}</label>
              <input
                type="email"
                value={form.email}
                onChange={(e) => updateField('email', e.target.value)}
                placeholder="ananya@example.com"
                className="input-field"
                required
              />
            </div>

            <div className="space-y-1.5">
              <label className="text-xs font-medium text-slate-300">{t('auth.preferredLanguageLabel')}</label>
              <select
                value={form.preferredLanguage}
                onChange={(e) => {
                  updateField('preferredLanguage', e.target.value);
                  setLanguage(e.target.value);
                }}
                className="input-field"
              >
                {LANGUAGE_OPTIONS.map((opt) => (
                  <option key={opt.code} value={opt.code}>
                    {opt.nativeLabel} ({opt.code.toUpperCase()})
                  </option>
                ))}
              </select>
            </div>
          </div>

          <div className="space-y-1.5">
            <label className="text-xs font-medium text-slate-300">{t('auth.phoneOptional')}</label>
            <input
              type="tel"
              value={form.phone}
              onChange={(e) => updateField('phone', e.target.value)}
              placeholder="+91 98XXXXXXXX"
              className="input-field"
            />
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
            <div className="space-y-1.5">
              <label className="text-xs font-medium text-slate-300">{t('auth.passwordLabel')}</label>
              <input
                type="password"
                value={form.password}
                onChange={(e) => updateField('password', e.target.value)}
                placeholder="Min. 8 chars (letters + numbers)"
                className="input-field"
                required
              />
            </div>

            <div className="space-y-1.5">
              <label className="text-xs font-medium text-slate-300">{t('auth.confirmPasswordLabel')}</label>
              <input
                type="password"
                value={form.confirmPassword}
                onChange={(e) => updateField('confirmPassword', e.target.value)}
                placeholder="Repeat password"
                className="input-field"
                required
              />
            </div>
          </div>

          <label className="flex items-start gap-2.5 p-3.5 rounded-xl bg-navy-900/70 border border-slate-800 text-xs text-slate-300 cursor-pointer">
            <input
              type="checkbox"
              checked={form.privacyConsent}
              onChange={(e) => updateField('privacyConsent', e.target.checked)}
              className="mt-0.5 rounded border-slate-600 text-cyan-400 focus:ring-cyan-400"
            />
            <span>
              <Shield className="w-3.5 h-3.5 text-teal-400 inline mr-1" />
              I understand that uploaded photos have EXIF metadata stripped, public maps show approximate locations without my contact details, and GroundTruth AI is an independent pilot (not an official municipal grievance portal).
            </span>
          </label>

          <button
            type="submit"
            disabled={submitting}
            className="w-full inline-flex items-center justify-center gap-2 py-2.5 rounded-xl bg-cyan-400 hover:bg-cyan-300 text-navy-950 font-semibold text-sm transition disabled:opacity-50"
          >
            <UserPlus className="w-4 h-4" />
            {submitting ? t('auth.creatingAccount') : t('auth.createAccountBtn')}
          </button>
        </form>

        <p className="text-xs text-slate-400 text-center">
          {t('auth.alreadyHaveAccount')}{' '}
          <Link to="/login" className="text-cyan-300 hover:text-cyan-200 font-medium">
            Sign in here
          </Link>
        </p>
      </div>
    </div>
  );
}
