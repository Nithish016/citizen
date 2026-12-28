import { useEffect, useState } from 'react';
import {
  AlertTriangle,
  CheckCircle2,
  Globe2,
  PlusCircle,
  Server,
  ShieldCheck,
} from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import {
  fetchExpansionReadiness,
  onboardCity,
  updateCityConfig,
  updateCityStatus,
} from '../../services/adminService';
import LoadingSkeleton from '../../components/LoadingSkeleton';
import ErrorState from '../../components/ErrorState';

export default function AdminExpansionPage() {
  const { user } = useAuth();
  const isPlatformAdmin = user?.role === 'PLATFORM_ADMIN';

  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const [newCity, setNewCity] = useState({
    cityId: '',
    name: '',
    state: '',
    incidentPrefix: '',
    defaultLanguage: 'en',
    supportedLanguages: 'en,hi',
    lat: '',
    lng: '',
    boundarySource: '',
    reportingInstructions: '',
  });

  const [configEdit, setConfigEdit] = useState({
    cityId: user?.cityId || 'hyd-in',
    defaultLanguage: 'en',
    supportedLanguages: 'en,te,hi',
    boundarySource: '',
    reportingInstructions: '',
  });

  const loadReadiness = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await fetchExpansionReadiness();
      const payload = res?.data || null;
      setData(payload);
      if (payload?.cities?.length) {
        const first = payload.cities.find((c) => c.cityId === (user?.cityId || 'hyd-in')) || payload.cities[0];
        setConfigEdit({
          cityId: first.cityId,
          defaultLanguage: first.defaultLanguage || 'en',
          supportedLanguages: (first.supportedLanguages || ['en']).join(','),
          boundarySource: first.boundarySource === 'NOT_PROVIDED' ? '' : (first.boundarySource || ''),
          reportingInstructions: first.reportingInstructions || '',
        });
      }
    } catch (err) {
      setError(err?.response?.data?.message || 'Unable to load multi-city expansion readiness.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadReadiness();
  }, []);

  const handleToggleStatus = async (cityId, field, value) => {
    setError('');
    setNotice('');
    try {
      await updateCityStatus(cityId, { [field]: value });
      setNotice(`Updated ${field}=${value} for ${cityId}.`);
      loadReadiness();
    } catch (err) {
      setError(err?.response?.data?.message || 'Failed to update city status.');
    }
  };

  const handleSaveConfig = async (e) => {
    e.preventDefault();
    setError('');
    setNotice('');
    try {
      await updateCityConfig(configEdit.cityId, {
        defaultLanguage: configEdit.defaultLanguage.trim(),
        supportedLanguages: configEdit.supportedLanguages
          .split(',')
          .map((s) => s.trim())
          .filter(Boolean),
        boundarySource: configEdit.boundarySource.trim(),
        reportingInstructions: configEdit.reportingInstructions.trim(),
      });
      setNotice(`Saved configuration for ${configEdit.cityId}.`);
      loadReadiness();
    } catch (err) {
      setError(err?.response?.data?.message || 'Failed to update city configuration.');
    }
  };

  const handleOnboardCity = async (e) => {
    e.preventDefault();
    setError('');
    setNotice('');
    try {
      await onboardCity({
        cityId: newCity.cityId.trim().toLowerCase(),
        name: newCity.name.trim(),
        state: newCity.state.trim(),
        incidentPrefix: newCity.incidentPrefix.trim().toUpperCase(),
        defaultLanguage: newCity.defaultLanguage.trim().toLowerCase(),
        supportedLanguages: newCity.supportedLanguages
          .split(',')
          .map((s) => s.trim().toLowerCase())
          .filter(Boolean),
        lat: Number(newCity.lat),
        lng: Number(newCity.lng),
        boundarySource: newCity.boundarySource.trim() || undefined,
        reportingInstructions: newCity.reportingInstructions.trim() || undefined,
        pilotActive: false,
        active: true,
      });
      setNotice(`Onboarded city ${newCity.name} (${newCity.cityId}). Configure wards and staff before opening pilot.`);
      setNewCity({
        cityId: '',
        name: '',
        state: '',
        incidentPrefix: '',
        defaultLanguage: 'en',
        supportedLanguages: 'en,hi',
        lat: '',
        lng: '',
        boundarySource: '',
        reportingInstructions: '',
      });
      loadReadiness();
    } catch (err) {
      setError(err?.response?.data?.message || 'Failed to onboard city.');
    }
  };

  const cities = data?.cities || [];
  const scalability = data?.scalabilityAssessment || {};

  return (
    <div className="space-y-6">
      <div>
        <h1 className="font-display text-2xl font-bold text-white flex items-center gap-2">
          <Globe2 className="w-6 h-6 text-cyan-400" /> India Multi-City Expansion Readiness
        </h1>
        <p className="text-sm text-slate-400 mt-1">
          Scope: <span className="font-mono text-cyan-300">{data?.scope || user?.cityId || 'hyd-in'}</span> — prerequisite verification from real Supabase PostgreSQL city, ward, department, and staff tables.
        </p>
      </div>

      {notice && (
        <div className="p-3.5 rounded-xl bg-teal-500/10 border border-teal-500/30 text-teal-200 text-xs flex items-center gap-2">
          <CheckCircle2 className="w-4 h-4 shrink-0" />
          <span>{notice}</span>
        </div>
      )}

      {error && <ErrorState message={error} onRetry={loadReadiness} />}

      {loading ? (
        <LoadingSkeleton cards={4} />
      ) : (
        <div className="space-y-6">
          <div className="p-4 rounded-xl bg-amber-500/10 border border-amber-500/30 text-xs text-amber-200 flex items-start gap-2.5">
            <AlertTriangle className="w-4 h-4 text-amber-300 shrink-0 mt-0.5" />
            <span>{data?.datasetDisclaimer}</span>
          </div>

          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4 text-xs">
            {[
              ['Configured Cities', data?.totalConfiguredCities ?? 0],
              ['Pilot Active', data?.pilotActiveCitiesCount ?? 0],
              ['Ready for Pilot', data?.readyForPilotCitiesCount ?? 0],
              ['Not Ready (Missing Prereqs)', data?.notReadyCitiesCount ?? 0],
            ].map(([label, val]) => (
              <div key={label} className="glass-card p-5">
                <p className="text-slate-400">{label}</p>
                <p className="font-display text-2xl font-bold text-white mt-1">{String(val)}</p>
              </div>
            ))}
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
            {cities.map((c) => (
              <div key={c.cityId} className="glass-card p-5 space-y-3 text-xs">
                <div className="flex flex-wrap items-start justify-between gap-2">
                  <div>
                    <h2 className="font-display text-base font-semibold text-white">
                      {c.name}, {c.state}
                    </h2>
                    <p className="text-slate-400">
                      <span className="font-mono text-cyan-300">{c.cityId}</span> • Prefix {c.incidentPrefix} • Langs: {(c.supportedLanguages || []).join(', ')}
                    </p>
                  </div>
                  <span
                    className={`px-2.5 py-0.5 rounded-full font-semibold ${
                      c.readinessStatus === 'PILOT_ACTIVE'
                        ? 'bg-teal-500/20 text-teal-200 border border-teal-400/30'
                        : c.readinessStatus === 'READY_FOR_PILOT'
                        ? 'bg-cyan-500/20 text-cyan-200 border border-cyan-400/30'
                        : 'bg-rose-500/15 text-rose-200 border border-rose-500/30'
                    }`}
                  >
                    {c.readinessStatus}
                  </span>
                </div>

                <div className="grid grid-cols-3 gap-2">
                  <div className="p-2 rounded-lg bg-navy-900 border border-slate-800">
                    <p className="text-slate-400">Verified Wards</p>
                    <p className="font-bold text-white">{c.prerequisites?.verifiedWardsCount ?? 0}</p>
                  </div>
                  <div className="p-2 rounded-lg bg-navy-900 border border-slate-800">
                    <p className="text-slate-400">Departments</p>
                    <p className="font-bold text-white">{c.prerequisites?.departmentsCount ?? 0}</p>
                  </div>
                  <div className="p-2 rounded-lg bg-navy-900 border border-slate-800">
                    <p className="text-slate-400">Rev / Admin</p>
                    <p className="font-bold text-white">
                      {c.prerequisites?.reviewersCount ?? 0} / {c.prerequisites?.cityAdminsCount ?? 0}
                    </p>
                  </div>
                </div>

                <p className="text-slate-400">
                  Boundary Source: <span className="text-slate-200">{c.boundarySource}</span> • GeoJSON Boundary: {String(c.hasVerifiedGeoBoundary)}
                </p>

                {c.missingPrerequisites?.length > 0 && (
                  <div className="p-2.5 rounded-lg bg-rose-500/10 border border-rose-500/25 text-rose-200">
                    Missing prerequisites: {c.missingPrerequisites.join(', ')}
                  </div>
                )}

                {isPlatformAdmin && (
                  <div className="pt-2 border-t border-slate-800 flex flex-wrap gap-2">
                    <button
                      type="button"
                      onClick={() => handleToggleStatus(c.cityId, 'active', !c.active)}
                      className="px-3 py-1 rounded-lg bg-navy-900 border border-slate-700 text-slate-200 hover:border-cyan-400/50"
                    >
                      {c.active ? 'Deactivate City' : 'Activate City'}
                    </button>
                    <button
                      type="button"
                      onClick={() => handleToggleStatus(c.cityId, 'pilotActive', !c.pilotActive)}
                      className="px-3 py-1 rounded-lg bg-navy-900 border border-slate-700 text-teal-300 hover:border-teal-400/50"
                    >
                      {c.pilotActive ? 'Pause Pilot' : 'Mark Pilot Active'}
                    </button>
                  </div>
                )}
              </div>
            ))}
          </div>

          {/* City Config Editor */}
          <form onSubmit={handleSaveConfig} className="glass-card p-6 space-y-4 text-xs">
            <h2 className="font-display text-base font-semibold text-white flex items-center gap-2">
              <ShieldCheck className="w-4 h-4 text-teal-400" /> City Localization, Boundary Source &amp; Instructions
            </h2>
            <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
              <select
                value={configEdit.cityId}
                onChange={(e) => setConfigEdit((p) => ({ ...p, cityId: e.target.value }))}
                className="input-field text-xs"
              >
                {cities.map((c) => (
                  <option key={c.cityId} value={c.cityId}>{c.name} ({c.cityId})</option>
                ))}
              </select>
              <input
                type="text"
                value={configEdit.defaultLanguage}
                onChange={(e) => setConfigEdit((p) => ({ ...p, defaultLanguage: e.target.value }))}
                placeholder="Default lang (en)"
                className="input-field text-xs"
              />
              <input
                type="text"
                value={configEdit.supportedLanguages}
                onChange={(e) => setConfigEdit((p) => ({ ...p, supportedLanguages: e.target.value }))}
                placeholder="Supported langs csv (en,te,hi)"
                className="input-field text-xs"
              />
            </div>
            <input
              type="text"
              value={configEdit.boundarySource}
              onChange={(e) => setConfigEdit((p) => ({ ...p, boundarySource: e.target.value }))}
              placeholder="Verified Boundary Dataset Source URL or Citation (never invent boundaries)"
              className="input-field text-xs"
            />
            <textarea
              rows={2}
              value={configEdit.reportingInstructions}
              onChange={(e) => setConfigEdit((p) => ({ ...p, reportingInstructions: e.target.value }))}
              placeholder="City-specific reporting instructions and non-affiliation notice..."
              className="input-field text-xs"
            />
            <button
              type="submit"
              className="px-4 py-2 rounded-xl bg-cyan-400 hover:bg-cyan-300 text-navy-950 font-semibold"
            >
              Save City Configuration
            </button>
          </form>

          {isPlatformAdmin && (
            <form onSubmit={handleOnboardCity} className="glass-card p-6 space-y-4 text-xs">
              <h2 className="font-display text-base font-semibold text-white flex items-center gap-2">
                <PlusCircle className="w-4 h-4 text-cyan-400" /> Onboard New Indian City (Platform Admin)
              </h2>
              <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
                <input
                  type="text"
                  required
                  value={newCity.cityId}
                  onChange={(e) => setNewCity((p) => ({ ...p, cityId: e.target.value }))}
                  placeholder="City ID (e.g., jai-in)"
                  className="input-field text-xs"
                />
                <input
                  type="text"
                  required
                  value={newCity.name}
                  onChange={(e) => setNewCity((p) => ({ ...p, name: e.target.value }))}
                  placeholder="City Name (e.g., Jaipur)"
                  className="input-field text-xs"
                />
                <input
                  type="text"
                  required
                  value={newCity.state}
                  onChange={(e) => setNewCity((p) => ({ ...p, state: e.target.value }))}
                  placeholder="State (e.g., Rajasthan)"
                  className="input-field text-xs"
                />
                <input
                  type="text"
                  required
                  value={newCity.incidentPrefix}
                  onChange={(e) => setNewCity((p) => ({ ...p, incidentPrefix: e.target.value }))}
                  placeholder="Code Prefix (e.g., JAI)"
                  className="input-field text-xs"
                />
                <input
                  type="number"
                  step="any"
                  required
                  value={newCity.lat}
                  onChange={(e) => setNewCity((p) => ({ ...p, lat: e.target.value }))}
                  placeholder="Center Latitude"
                  className="input-field text-xs"
                />
                <input
                  type="number"
                  step="any"
                  required
                  value={newCity.lng}
                  onChange={(e) => setNewCity((p) => ({ ...p, lng: e.target.value }))}
                  placeholder="Center Longitude"
                  className="input-field text-xs"
                />
              </div>
              <input
                type="text"
                value={newCity.boundarySource}
                onChange={(e) => setNewCity((p) => ({ ...p, boundarySource: e.target.value }))}
                placeholder="Verified Geographic Dataset Source Reference (optional)"
                className="input-field text-xs"
              />
              <button
                type="submit"
                className="px-4 py-2 rounded-xl bg-teal-400 hover:bg-teal-300 text-navy-950 font-semibold"
              >
                Register Indian City
              </button>
            </form>
          )}

          {/* Scalability Architecture Snapshot */}
          <div className="glass-card p-6 space-y-3 text-xs">
            <h2 className="font-display text-base font-semibold text-white flex items-center gap-2">
              <Server className="w-4 h-4 text-cyan-400" /> Scalability &amp; Architecture Assessment
            </h2>
            <ul className="space-y-1.5 text-slate-300 list-disc pl-4">
              <li>Architecture: <strong>{scalability.architectureStyle}</strong> — {scalability.microservicesRationale}</li>
              <li>Public Data Caching: <strong>{String(scalability.publicCachingEnabled)}</strong> ({(scalability.cachedRegions || []).join(', ')})</li>
              <li>Geospatial Engine: <strong>{scalability.geoSpatialIndexing}</strong></li>
              <li>Pagination Cap: Max <strong>{scalability.maxPageSize}</strong> items/page • Async AI: <strong>{String(scalability.asyncAiProcessingEnabled)}</strong> • Storage: <strong>{scalability.storageProvider}</strong></li>
            </ul>
          </div>
        </div>
      )}
    </div>
  );
}
