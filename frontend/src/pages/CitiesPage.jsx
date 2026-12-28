import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertCircle,
  CheckCircle2,
  Compass,
  Globe2,
  MapPin,
  Search,
  ShieldCheck,
} from 'lucide-react';
import { fetchCities } from '../services/publicService';
import { usePlatform } from '../context/PlatformContext';
import LoadingSkeleton from '../components/LoadingSkeleton';
import ErrorState from '../components/ErrorState';

export default function CitiesPage() {
  const { setLanguage, t } = usePlatform();
  const [cities, setCities] = useState([]);
  const [search, setSearch] = useState('');
  const [activeCityId, setActiveCityId] = useState(
    () => localStorage.getItem('groundtruth_city_id') || 'hyd-in'
  );
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const loadCities = async () => {
    setLoading(true);
    setError('');
    try {
      const list = await fetchCities();
      setCities(Array.isArray(list) ? list : []);
    } catch (err) {
      setError(err?.response?.data?.message || 'Unable to load configured cities.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadCities();
    const syncCity = () => {
      setActiveCityId(localStorage.getItem('groundtruth_city_id') || 'hyd-in');
    };
    window.addEventListener('groundtruth:city-changed', syncCity);
    return () => window.removeEventListener('groundtruth:city-changed', syncCity);
  }, []);

  const query = search.trim().toLowerCase();
  const filtered = cities.filter((c) => {
    if (!query) return true;
    return (
      String(c.name || '').toLowerCase().includes(query) ||
      String(c.state || '').toLowerCase().includes(query) ||
      String(c.cityId || '').toLowerCase().includes(query)
    );
  });

  const handleSelectCity = (city) => {
    setActiveCityId(city.cityId);
    localStorage.setItem('groundtruth_city_id', city.cityId);
    window.dispatchEvent(new Event('groundtruth:city-changed'));
    if (city.defaultLanguage) {
      setLanguage(city.defaultLanguage);
    }
    setNotice(`Active workspace switched to ${city.name}, ${city.state} (${city.cityId}).`);
  };

  return (
    <div className="max-w-5xl space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl font-bold text-white flex items-center gap-2">
            <Globe2 className="w-6 h-6 text-cyan-400" /> {t('cities.title')}
          </h1>
          <p className="text-sm text-slate-400 mt-1">
            {t('cities.subtitle')}
          </p>
        </div>
        <Link
          to="/citizen/report"
          className="px-4 py-2 rounded-xl bg-cyan-400 hover:bg-cyan-300 text-navy-950 text-xs font-semibold"
        >
          {t('cities.reportBtn')}
        </Link>
      </div>

      <div className="glass-card p-4 flex flex-col sm:flex-row gap-3 items-center justify-between">
        <div className="relative w-full sm:max-w-md">
          <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="search"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Search by city, state, or code (e.g., Hyderabad, Bengaluru, Pune)..."
            aria-label="Search supported cities"
            className="input-field pl-9 text-xs"
          />
        </div>
        <p className="text-xs text-slate-400">
          GroundTruth AI is independent; no municipal portal partnership is implied.
        </p>
      </div>

      {notice && (
        <div className="p-3.5 rounded-xl bg-teal-500/10 border border-teal-500/30 text-teal-200 text-xs flex items-center gap-2">
          <CheckCircle2 className="w-4 h-4 shrink-0" />
          <span>{notice}</span>
        </div>
      )}

      {error && <ErrorState message={error} onRetry={loadCities} />}

      {loading ? (
        <LoadingSkeleton cards={3} />
      ) : filtered.length === 0 ? (
        <div className="glass-card p-6 space-y-2 border border-amber-500/30 bg-amber-500/5 text-xs">
          <div className="flex items-center gap-2 text-amber-200 font-semibold text-sm">
            <AlertCircle className="w-4 h-4 text-amber-300" />
            <span>City Not Yet Supported: &ldquo;{search.trim()}&rdquo;</span>
          </div>
          <p className="text-slate-300 leading-relaxed">
            No configured GroundTruth AI deployment matches &ldquo;{search.trim()}&rdquo;. GroundTruth AI never silently assigns reports to another city or fabricates city boundaries. For urgent municipal hazards in unsupported cities, contact national emergency services (<strong>112</strong>) or local municipal portals directly.
          </p>
          <button
            type="button"
            onClick={() => setSearch('')}
            className="px-3 py-1.5 rounded-lg bg-navy-800 border border-slate-700 text-cyan-300 font-medium"
          >
            Show All Configured Cities
          </button>
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {filtered.map((city) => {
            const isSelected = city.cityId === activeCityId;
            const coords = city.center?.coordinates;
            return (
              <div
                key={city.cityId}
                className={`glass-card p-5 space-y-3 border ${
                  isSelected ? 'border-cyan-400/50 bg-cyan-500/5' : 'border-slate-800'
                }`}
              >
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <h2 className="font-display text-lg font-semibold text-white">
                      {city.name}
                    </h2>
                    <p className="text-xs text-slate-400">
                      {city.state}, {city.country || 'India'} • <span className="font-mono text-cyan-300">{city.cityId}</span> ({city.incidentPrefix})
                    </p>
                  </div>
                  <div className="flex flex-wrap gap-1.5">
                    {city.pilotActive ? (
                      <span className="px-2 py-0.5 rounded-full text-[11px] font-semibold bg-teal-500/20 text-teal-200 border border-teal-400/30">
                        Active Pilot
                      </span>
                    ) : city.active ? (
                      <span className="px-2 py-0.5 rounded-full text-[11px] font-semibold bg-cyan-500/15 text-cyan-200 border border-cyan-400/25">
                        Configured
                      </span>
                    ) : (
                      <span className="px-2 py-0.5 rounded-full text-[11px] font-semibold bg-slate-800 text-slate-400 border border-slate-700">
                        Inactive
                      </span>
                    )}
                  </div>
                </div>

                <div className="text-xs text-slate-300 space-y-1">
                  <p>
                    <strong className="text-slate-200">Languages:</strong>{' '}
                    {(city.supportedLanguages || ['en']).join(', ').toUpperCase()}
                  </p>
                  <p>
                    <strong className="text-slate-200">Enabled Categories:</strong>{' '}
                    {city.enabledCategories?.length || 0}
                  </p>
                  {Array.isArray(coords) && coords.length === 2 && (
                    <p className="flex items-center gap-1 text-slate-400">
                      <MapPin className="w-3.5 h-3.5 text-cyan-400" />
                      Center (GeoJSON [lng, lat]): [{coords[0]}, {coords[1]}]
                    </p>
                  )}
                  <p className="text-slate-400">
                    {city.reportingInstructions ||
                      'Submit verifiable photos with GPS or manual map placement. Do not claim automated municipal ticket creation.'}
                  </p>
                </div>

                <div className="pt-2 border-t border-slate-800/80 flex items-center justify-between gap-2">
                  <button
                    type="button"
                    onClick={() => handleSelectCity(city)}
                    disabled={!city.active}
                    className={`px-3.5 py-1.5 rounded-xl text-xs font-semibold transition ${
                      isSelected
                        ? 'bg-teal-500/20 text-teal-200 border border-teal-400/40'
                        : 'bg-cyan-400 hover:bg-cyan-300 text-navy-950 disabled:opacity-40'
                    }`}
                  >
                    {isSelected ? 'Selected City' : city.active ? `Select ${city.name}` : 'Not Active'}
                  </button>

                  <Link
                    to="/nearby"
                    onClick={() => city.active && handleSelectCity(city)}
                    className="inline-flex items-center gap-1 text-xs text-cyan-300 hover:text-cyan-200"
                  >
                    <Compass className="w-3.5 h-3.5" /> View Map
                  </Link>
                </div>
              </div>
            );
          })}
        </div>
      )}

      <div className="p-4 rounded-xl bg-navy-900 border border-slate-800 text-xs text-slate-400 flex items-start gap-2">
        <ShieldCheck className="w-4 h-4 text-teal-400 shrink-0 mt-0.5" />
        <span>
          City selection strictly scopes citizen reports and public maps by <code className="text-cyan-300">cityId</code>. Reviewer and admin access remains isolated per city.
        </span>
      </div>
    </div>
  );
}
