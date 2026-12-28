import { useEffect, useState } from 'react';
import { Compass, Crosshair, List, Map as MapIcon, Search, Shield } from 'lucide-react';
import { env } from '../config/env';
import { fetchNearbyIncidents } from '../services/incidentService';
import { fetchCities } from '../services/publicService';
import { usePlatform } from '../context/PlatformContext';
import IncidentMap from '../components/IncidentMap';
import IncidentCard from '../components/IncidentCard';
import LoadingSkeleton from '../components/LoadingSkeleton';
import EmptyState from '../components/EmptyState';
import ErrorState from '../components/ErrorState';

export default function NearbyIncidentsPage() {
  const { config, health, t } = usePlatform();
  const [cities, setCities] = useState([]);
  const [activeCityId, setActiveCityId] = useState(
    () => localStorage.getItem('groundtruth_city_id') || 'hyd-in'
  );
  const [center, setCenter] = useState({
    lat: env.defaultCity.lat,
    lng: env.defaultCity.lng,
  });
  const [radiusMeters, setRadiusMeters] = useState(5000);
  const [category, setCategory] = useState('');
  const [status, setStatus] = useState('');
  const [priority, setPriority] = useState('');
  const [fromDate, setFromDate] = useState('');
  const [query, setQuery] = useState('');
  const [viewMode, setViewMode] = useState('map');
  const [incidents, setIncidents] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    fetchCities()
      .then((list) => {
        if (Array.isArray(list)) setCities(list);
      })
      .catch(() => {});
    const onCityChanged = () => {
      const next = localStorage.getItem('groundtruth_city_id') || 'hyd-in';
      setActiveCityId(next);
    };
    window.addEventListener('groundtruth:city-changed', onCityChanged);
    return () => window.removeEventListener('groundtruth:city-changed', onCityChanged);
  }, []);

  useEffect(() => {
    const matched = cities.find((c) => c.cityId === activeCityId);
    const coords = matched?.center?.coordinates;
    if (Array.isArray(coords) && coords.length === 2) {
      setCenter({ lat: coords[1], lng: coords[0] });
    }
  }, [activeCityId, cities]);

  const loadNearby = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await fetchNearbyIncidents({
        cityId: activeCityId,
        lat: center.lat,
        lng: center.lng,
        radiusMeters,
        category,
        status,
        priority,
        q: query,
        fromDate: fromDate ? new Date(fromDate).toISOString() : undefined,
      });
      const items = res?.data?.content || res?.data || [];
      setIncidents(Array.isArray(items) ? items : []);
    } catch (err) {
      if (err?.response?.status === 404) {
        setIncidents([]);
      } else {
        setError(err?.response?.data?.message || 'Unable to query nearby incidents.');
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadNearby();
  }, [activeCityId, center.lat, center.lng, radiusMeters, category, status, priority, fromDate]);

  const activeCityName =
    cities.find((c) => c.cityId === activeCityId)?.name ||
    config?.defaultCity?.name ||
    'Hyderabad';

  const locateMe = () => {
    if (!navigator.geolocation) return;
    navigator.geolocation.getCurrentPosition((pos) => {
      setCenter({
        lat: Number(pos.coords.latitude.toFixed(6)),
        lng: Number(pos.coords.longitude.toFixed(6)),
      });
    });
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl font-bold text-white">
            {activeCityName} — {t('nearby.titleSuffix')}
          </h1>
          <p className="text-sm text-slate-400 mt-1">
            {t('nearby.subtitle')}
          </p>
        </div>

        <div className="flex items-center gap-2">
          <div className="inline-flex rounded-xl bg-navy-900 border border-slate-800 p-1">
            <button
              type="button"
              onClick={() => setViewMode('map')}
              className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium ${
                viewMode === 'map' ? 'bg-cyan-500/20 text-cyan-200' : 'text-slate-400'
              }`}
            >
              <MapIcon className="w-3.5 h-3.5" /> {t('nearby.mapBtn')}
            </button>
            <button
              type="button"
              onClick={() => setViewMode('list')}
              className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-medium ${
                viewMode === 'list' ? 'bg-cyan-500/20 text-cyan-200' : 'text-slate-400'
              }`}
            >
              <List className="w-3.5 h-3.5" /> {t('nearby.listBtn')}
            </button>
          </div>

          <button
            type="button"
            onClick={locateMe}
            className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-teal-500/15 hover:bg-teal-500/25 border border-teal-400/30 text-teal-200 text-xs font-medium transition"
          >
            <Crosshair className="w-4 h-4" /> {t('nearby.myGps')}
          </button>
        </div>
      </div>

      <div className="p-3.5 rounded-xl bg-teal-500/10 border border-teal-500/25 text-xs text-teal-200 flex items-start gap-2">
        <Shield className="w-4 h-4 text-teal-300 shrink-0 mt-0.5" />
        <span>
          <strong>Privacy Protection:</strong> Public map markers display approximate locations (~100m grid) and EXIF-stripped images only. Citizen emails, phone numbers, and private originals are never exposed.
        </span>
      </div>

      <form
        onSubmit={(e) => {
          e.preventDefault();
          loadNearby();
        }}
        className="glass-card p-4 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-6 gap-3"
      >
        <div className="relative lg:col-span-2">
          <Search className="w-4 h-4 text-slate-500 absolute left-3 top-3" />
          <input
            type="text"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder={t('nearby.searchPlaceholder')}
            className="input-field !pl-9"
          />
        </div>

        <select
          value={category}
          onChange={(e) => setCategory(e.target.value)}
          className="input-field"
        >
          <option value="">{t('nearby.allCategories')}</option>
          {(config?.categories || []).map((cat) => (
            <option key={cat.code} value={cat.code}>
              {t(`categories.${cat.code}`) !== `categories.${cat.code}`
                ? t(`categories.${cat.code}`)
                : cat.label}
            </option>
          ))}
        </select>

        <select
          value={status}
          onChange={(e) => setStatus(e.target.value)}
          className="input-field"
        >
          <option value="">{t('nearby.allStatuses')}</option>
          <option value="SUBMITTED">SUBMITTED</option>
          <option value="UNDER_REVIEW">UNDER REVIEW</option>
          <option value="CONFIRMED">CONFIRMED</option>
          <option value="ASSIGNED">ASSIGNED</option>
          <option value="IN_PROGRESS">IN PROGRESS</option>
          <option value="RESOLVED">RESOLVED</option>
        </select>

        <select
          value={priority}
          onChange={(e) => setPriority(e.target.value)}
          className="input-field"
        >
          <option value="">{t('nearby.allSeverities')}</option>
          <option value="CRITICAL">CRITICAL</option>
          <option value="HIGH">HIGH</option>
          <option value="MEDIUM">MEDIUM</option>
          <option value="LOW">LOW</option>
        </select>

        <div className="flex gap-2">
          <input
            type="date"
            value={fromDate}
            onChange={(e) => setFromDate(e.target.value)}
            title="Filter from date"
            className="input-field text-xs"
          />
          <select
            value={radiusMeters}
            onChange={(e) => setRadiusMeters(Number(e.target.value))}
            className="input-field !w-24 text-xs"
          >
            <option value={1000}>1 km</option>
            <option value={3000}>3 km</option>
            <option value={5000}>5 km</option>
            <option value={15000}>15 km</option>
          </select>
        </div>
      </form>

      {health?.database?.status === 'NOT_CONFIGURED' && (
        <div className="p-3 rounded-xl bg-amber-500/10 border border-amber-500/25 text-xs text-amber-200">
          Database is not configured locally (`DATABASE_URL` unset) — displaying live interactive map with 0 stored incidents (no fabricated demo data).
        </div>
      )}

      {error && <ErrorState message={error} onRetry={loadNearby} />}

      {viewMode === 'map' && (
        <div className="glass-card p-4">
          <IncidentMap incidents={incidents} center={center} zoom={12} height="440px" />
        </div>
      )}

      {loading ? (
        <LoadingSkeleton cards={3} />
      ) : !incidents.length ? (
        <EmptyState
          icon={Compass}
          title={t('nearby.emptyTitle')}
          description={t('nearby.emptyDesc')}
        />
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
          {incidents.map((inc) => (
            <IncidentCard key={inc.id} incident={inc} linkPrefix="/incidents" />
          ))}
        </div>
      )}
    </div>
  );
}
