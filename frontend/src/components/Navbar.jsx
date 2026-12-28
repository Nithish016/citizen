import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Bell, Download, Globe, LogOut, MapPin, Menu, ShieldCheck, WifiOff } from 'lucide-react';
import { usePlatform } from '../context/PlatformContext';
import { useAuth } from '../context/AuthContext';
import { LANGUAGE_OPTIONS } from '../i18n/translations';
import { fetchCities } from '../services/publicService';

export default function Navbar({ onToggleSidebar }) {
  const { config, health, language, setLanguage, t } = usePlatform();
  const { user, isAuthenticated, logout } = useAuth();
  const apiUp = health?.status === 'UP';
  const [cities, setCities] = useState([]);
  const [activeCityId, setActiveCityId] = useState(
    () => localStorage.getItem('groundtruth_city_id') || 'hyd-in'
  );
  const [isOnline, setIsOnline] = useState(
    () => (typeof navigator !== 'undefined' ? navigator.onLine : true)
  );
  const [installPrompt, setInstallPrompt] = useState(null);

  useEffect(() => {
    let active = true;
    fetchCities()
      .then((list) => {
        if (active && Array.isArray(list)) {
          setCities(list);
        }
      })
      .catch(() => {});
    const onCityChanged = () => {
      setActiveCityId(localStorage.getItem('groundtruth_city_id') || 'hyd-in');
    };
    const goOnline = () => setIsOnline(true);
    const goOffline = () => setIsOnline(false);
    const onBeforeInstall = (e) => {
      e.preventDefault();
      setInstallPrompt(e);
    };
    window.addEventListener('groundtruth:city-changed', onCityChanged);
    window.addEventListener('online', goOnline);
    window.addEventListener('offline', goOffline);
    window.addEventListener('beforeinstallprompt', onBeforeInstall);
    return () => {
      active = false;
      window.removeEventListener('groundtruth:city-changed', onCityChanged);
      window.removeEventListener('online', goOnline);
      window.removeEventListener('offline', goOffline);
      window.removeEventListener('beforeinstallprompt', onBeforeInstall);
    };
  }, []);

  const handleInstallClick = async () => {
    if (!installPrompt) return;
    installPrompt.prompt();
    await installPrompt.userChoice.catch(() => {});
    setInstallPrompt(null);
  };

  const currentCity = cities.find((c) => c.cityId === activeCityId);
  const displayCityName = currentCity?.name || config?.defaultCity?.name || 'Hyderabad';

  const handleCityChange = (nextCityId) => {
    setActiveCityId(nextCityId);
    localStorage.setItem('groundtruth_city_id', nextCityId);
    window.dispatchEvent(new Event('groundtruth:city-changed'));
  };

  return (
    <header className="sticky top-0 z-30 h-16 bg-navy-900/90 backdrop-blur-md border-b border-slate-800/80 px-4 lg:px-6 flex items-center justify-between gap-3">
      <div className="flex items-center gap-3 min-w-0">
        <button
          type="button"
          onClick={onToggleSidebar}
          aria-label="Toggle navigation"
          className="lg:hidden p-2 rounded-xl bg-navy-800 border border-slate-700/70 text-slate-200 hover:text-cyan-300 transition"
        >
          <Menu className="w-5 h-5" />
        </button>

        <div className="truncate">
          <p className="text-sm font-semibold text-white truncate">
            {displayCityName} Civic Intelligence
          </p>
          <p className="text-xs text-slate-400 truncate">
            {t('tagline')}
          </p>
        </div>
      </div>

      <div className="flex items-center gap-2 shrink-0">
        {!isOnline && (
          <span
            role="status"
            aria-live="polite"
            className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium bg-rose-500/20 text-rose-200 border border-rose-500/35"
          >
            <WifiOff className="w-3.5 h-3.5" />
            Offline
          </span>
        )}

        {installPrompt && (
          <button
            type="button"
            onClick={handleInstallClick}
            className="hidden sm:inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-xl bg-cyan-500/20 border border-cyan-400/35 text-cyan-200 text-xs font-medium hover:bg-cyan-500/30 transition"
          >
            <Download className="w-3.5 h-3.5" />
            Install App
          </button>
        )}

        <span
          className={`hidden xl:inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-medium border ${
            apiUp
              ? 'bg-teal-500/15 text-teal-300 border-teal-400/30'
              : 'bg-amber-500/15 text-amber-300 border-amber-400/30'
          }`}
        >
          <ShieldCheck className="w-3.5 h-3.5" />
          {apiUp ? 'API Live' : 'API Offline'}
        </span>

        {cities.length > 0 && (
          <label className="hidden md:inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-xl bg-navy-800 border border-slate-700/80 text-xs text-slate-200">
            <MapPin className="w-3.5 h-3.5 text-teal-400 shrink-0" />
            <select
              aria-label="Active city"
              value={activeCityId}
              onChange={(e) => handleCityChange(e.target.value)}
              className="bg-transparent text-xs font-medium text-slate-200 focus:outline-none cursor-pointer"
            >
              {cities.map((c) => (
                <option key={c.cityId} value={c.cityId} className="bg-navy-900 text-slate-200">
                  {c.name}
                </option>
              ))}
            </select>
          </label>
        )}

        <label className="inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-xl bg-navy-800 border border-slate-700/80 text-xs font-medium text-slate-200 hover:border-cyan-400/40 transition">
          <Globe className="w-3.5 h-3.5 text-cyan-400 shrink-0" />
          <select
            aria-label={t('languageLabel')}
            value={language}
            onChange={(e) => setLanguage(e.target.value)}
            className="bg-transparent text-xs font-medium text-slate-200 focus:outline-none cursor-pointer"
          >
            {LANGUAGE_OPTIONS.map((opt) => (
              <option key={opt.code} value={opt.code} className="bg-navy-900 text-slate-200">
                {opt.nativeLabel} ({opt.code.toUpperCase()})
              </option>
            ))}
          </select>
        </label>

        {isAuthenticated ? (
          <>
            <Link
              to="/citizen/notifications"
              className="p-2 rounded-xl bg-navy-800 border border-slate-700/80 text-slate-300 hover:text-cyan-300 transition"
              title="Notifications"
            >
              <Bell className="w-4 h-4" />
            </Link>
            <div className="hidden sm:flex items-center gap-2 px-3 py-1.5 rounded-xl bg-navy-800 border border-slate-700/80 text-xs">
              <span className="text-slate-200 font-medium">{user?.fullName || user?.email}</span>
              <span className="px-1.5 py-0.5 rounded bg-cyan-500/15 text-cyan-300 font-mono text-[10px]">
                {user?.role}
              </span>
            </div>
            <button
              type="button"
              onClick={logout}
              className="inline-flex items-center gap-1.5 px-2.5 py-1.5 rounded-xl bg-rose-500/15 hover:bg-rose-500/25 border border-rose-500/30 text-rose-200 text-xs font-medium transition"
            >
              <LogOut className="w-3.5 h-3.5" />
              <span className="hidden sm:inline">{t('logout')}</span>
            </button>
          </>
        ) : (
          <div className="flex items-center gap-2">
            <Link
              to="/login"
              className="px-3 py-1.5 rounded-xl bg-navy-800 hover:bg-navy-700 border border-slate-700 text-xs font-medium text-slate-200 transition"
            >
              {t('login')}
            </Link>
            <Link
              to="/register"
              className="px-3 py-1.5 rounded-xl bg-cyan-400 hover:bg-cyan-300 text-navy-950 text-xs font-semibold transition"
            >
              {t('register')}
            </Link>
          </div>
        )}
      </div>
    </header>
  );
}
