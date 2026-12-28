import { useEffect, useState } from 'react';
import { Download, Flame, Layers } from 'lucide-react';
import { usePlatform } from '../../context/PlatformContext';
import { useAuth } from '../../context/AuthContext';
import { fetchAdminHotspots } from '../../services/intelligenceService';
import { fetchCityWards } from '../../services/adminService';
import { fetchMapIncidents } from '../../services/incidentService';
import IncidentMap from '../../components/IncidentMap';
import LoadingSkeleton from '../../components/LoadingSkeleton';
import ErrorState from '../../components/ErrorState';

export default function AdminHotspotsPage() {
  const { config } = usePlatform();
  const { user } = useAuth();
  const activeCityId =
    localStorage.getItem('groundtruth_city_id') || user?.cityId || 'hyd-in';

  const [category, setCategory] = useState('');
  const [severity, setSeverity] = useState('');
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [showMarkers, setShowMarkers] = useState(true);
  const [hotspots, setHotspots] = useState(null);
  const [wards, setWards] = useState([]);
  const [incidents, setIncidents] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadData = async () => {
    setLoading(true);
    setError('');
    try {
      const fromIso = fromDate ? new Date(fromDate).toISOString() : undefined;
      const toIso = toDate ? new Date(toDate).toISOString() : undefined;
      const [hRes, wRes, incRes] = await Promise.all([
        fetchAdminHotspots({
          cityId: activeCityId,
          category: category || undefined,
          severity: severity || undefined,
          fromDate: fromIso,
          toDate: toIso,
        }),
        fetchCityWards(activeCityId).catch(() => ({ data: [] })),
        fetchMapIncidents({
          cityId: activeCityId,
          category: category || undefined,
          priority: severity || undefined,
          fromDate: fromIso,
          toDate: toIso,
        }).catch(() => ({ data: [] })),
      ]);
      setHotspots(hRes?.data || null);
      setWards(Array.isArray(wRes?.data) ? wRes.data : []);
      setIncidents(Array.isArray(incRes?.data) ? incRes.data : []);
    } catch (err) {
      setError(err?.response?.data?.message || 'Unable to load geographic hotspots.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
  }, [activeCityId, category, severity, fromDate, toDate]);

  const exportHotspots = () => {
    const blob = new Blob([JSON.stringify(hotspots || {}, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `groundtruth-${activeCityId}-hotspots.json`;
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl font-bold text-white flex items-center gap-2">
            <Flame className="w-6 h-6 text-amber-400" /> Geographic Intelligence &amp; Heatmaps ({activeCityId})
          </h1>
          <p className="text-sm text-slate-400 mt-1">
            Privacy-safe grid density heatmaps, ward distributions, category clusters, and date/severity filters.
          </p>
        </div>

        <button
          type="button"
          onClick={exportHotspots}
          className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-cyan-400 text-navy-950 text-xs font-semibold"
        >
          <Download className="w-4 h-4" /> Export Hotspot Data
        </button>
      </div>

      <div className="glass-card p-4 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-3">
        <select
          value={category}
          onChange={(e) => setCategory(e.target.value)}
          className="input-field text-xs"
        >
          <option value="">All Categories</option>
          {(config?.categories || []).map((c) => (
            <option key={c.code} value={c.code}>{c.label}</option>
          ))}
        </select>

        <select
          value={severity}
          onChange={(e) => setSeverity(e.target.value)}
          className="input-field text-xs"
        >
          <option value="">All Severities</option>
          <option value="CRITICAL">CRITICAL</option>
          <option value="HIGH">HIGH</option>
          <option value="MEDIUM">MEDIUM</option>
          <option value="LOW">LOW</option>
        </select>

        <input
          type="date"
          aria-label="From date"
          value={fromDate}
          onChange={(e) => setFromDate(e.target.value)}
          className="input-field text-xs"
        />
        <input
          type="date"
          aria-label="To date"
          value={toDate}
          onChange={(e) => setToDate(e.target.value)}
          className="input-field text-xs"
        />

        <button
          type="button"
          onClick={() => setShowMarkers((s) => !s)}
          className="inline-flex items-center justify-center gap-2 px-3 py-2 rounded-xl bg-navy-900 border border-slate-700 text-xs text-cyan-200"
        >
          <Layers className="w-3.5 h-3.5" />
          {showMarkers ? 'Markers + Heatmap' : 'Heatmap Only'}
        </button>
      </div>

      {error && <ErrorState message={error} onRetry={loadData} />}

      {loading ? (
        <LoadingSkeleton lines={6} />
      ) : (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          <div className="lg:col-span-8 glass-card p-4">
            <IncidentMap
              incidents={showMarkers ? incidents : []}
              heatmapPoints={hotspots?.heatmapCells || []}
              wardBoundaries={wards}
              height="480px"
            />
          </div>

          <div className="lg:col-span-4 space-y-4">
            <div className="glass-card p-5 space-y-2 text-xs">
              <h2 className="font-display text-base font-semibold text-white">Spatial Summary</h2>
              <p className="text-slate-300">Matched Incidents: <strong className="text-white">{hotspots?.matchedIncidentsCount ?? 0}</strong></p>
              <p className="text-slate-300">Hotspot Cells (~450m bins): <strong className="text-cyan-300">{hotspots?.heatmapCells?.length ?? 0}</strong></p>
              <p className="text-slate-300">
                Recurring Issue Locations (&gt;=2):{' '}
                <strong className="text-amber-300">
                  {(hotspots?.heatmapCells || []).filter((c) => c.recurringIssueLocation || c.densityCount >= 2).length}
                </strong>
              </p>
              <p className="text-slate-300">
                Total Unresolved in Clusters:{' '}
                <strong className="text-rose-300">
                  {(hotspots?.heatmapCells || []).reduce((acc, c) => acc + (c.unresolvedCount || 0), 0)}
                </strong>
              </p>
              <p className="text-slate-300">Verified Configured Wards: <strong className="text-teal-300">{hotspots?.verifiedWardsCount ?? 0}</strong></p>
            </div>

            <div className="glass-card p-5 space-y-3 text-xs">
              <h2 className="font-display text-base font-semibold text-white">Ward Distribution</h2>
              {Object.keys(hotspots?.wardDistribution || {}).length === 0 ? (
                <p className="text-slate-400">No ward-tagged incidents match current filters.</p>
              ) : (
                <div className="space-y-2 max-h-64 overflow-y-auto">
                  {Object.entries(hotspots.wardDistribution).map(([ward, count]) => (
                    <div key={ward} className="flex justify-between p-2.5 rounded-lg bg-navy-900 border border-slate-800">
                      <span className="font-mono text-cyan-300">{ward}</span>
                      <span className="font-semibold text-white">{count}</span>
                    </div>
                  ))}
                </div>
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
