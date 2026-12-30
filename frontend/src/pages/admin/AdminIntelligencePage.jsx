import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { AlertTriangle, Download, Filter, Flame, GitMerge, ShieldAlert, Sparkles, TrendingUp } from 'lucide-react';
import { fetchAiAnalytics, fetchCityWards } from '../../services/adminService';
import { fetchIncidents } from '../../services/incidentService';
import {
  exportIntelligenceBundle,
  fetchCityComparison,
  fetchIntelligenceOverview,
  fetchPredictiveAnalytics,
} from '../../services/intelligenceService';
import { useAuth } from '../../context/AuthContext';
import StatCard from '../../components/StatCard';
import DataChart from '../../components/DataChart';
import IncidentCard from '../../components/IncidentCard';
import LoadingSkeleton from '../../components/LoadingSkeleton';
import EmptyState from '../../components/EmptyState';
import ErrorState from '../../components/ErrorState';

export default function AdminIntelligencePage() {
  const { user } = useAuth();
  const activeCityId =
    localStorage.getItem('groundtruth_city_id') || user?.cityId || 'hyd-in';

  const [analytics, setAnalytics] = useState(null);
  const [overview, setOverview] = useState(null);
  const [predictions, setPredictions] = useState(null);
  const [cityComparison, setCityComparison] = useState(null);
  const [wards, setWards] = useState([]);
  const [incidents, setIncidents] = useState([]);
  const [filters, setFilters] = useState({
    fromDate: '',
    toDate: '',
    category: '',
    wardId: '',
    status: '',
  });
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadData = async () => {
    setLoading(true);
    setError('');
    try {
      const overviewParams = {
        cityId: activeCityId,
        fromDate: filters.fromDate ? `${filters.fromDate}T00:00:00Z` : undefined,
        toDate: filters.toDate ? `${filters.toDate}T23:59:59Z` : undefined,
        category: filters.category || undefined,
        wardId: filters.wardId || undefined,
        status: filters.status || undefined,
      };
      const [aiRes, incRes, overRes, predRes, wardRes, cmpRes] = await Promise.all([
        fetchAiAnalytics({ cityId: activeCityId }).catch(() => ({ data: null })),
        fetchIncidents({ cityId: activeCityId, hasAiAnalysis: true }).catch(() => ({ data: [] })),
        fetchIntelligenceOverview(overviewParams).catch(() => ({ data: null })),
        fetchPredictiveAnalytics({ cityId: activeCityId }).catch(() => ({ data: null })),
        fetchCityWards(activeCityId).catch(() => ({ data: [] })),
        fetchCityComparison().catch(() => ({ data: null })),
      ]);
      setAnalytics(aiRes?.data || null);
      setOverview(overRes?.data || null);
      setPredictions(predRes?.data || null);
      setWards(Array.isArray(wardRes?.data) ? wardRes.data : []);
      setCityComparison(cmpRes?.data || null);
      const items = incRes?.data?.content || incRes?.data || [];
      setIncidents(Array.isArray(items) ? items : []);
    } catch (err) {
      setError(err?.response?.data?.message || 'Unable to load AI intelligence metrics.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
  }, [activeCityId]);

  const handleExport = async () => {
    try {
      const res = await exportIntelligenceBundle({ cityId: activeCityId });
      const blob = new Blob([JSON.stringify(res?.data || {}, null, 2)], { type: 'application/json' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `groundtruth-${activeCityId}-civic-intelligence.json`;
      a.click();
      URL.revokeObjectURL(url);
    } catch {
      // Export failure handled cleanly
    }
  };

  const summary = analytics?.summary || {};
  const dups = analytics?.duplicates || {};

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl font-bold text-white">
            AI Intelligence &amp; Pattern Detection ({activeCityId})
          </h1>
          <p className="text-sm text-slate-400 mt-1">
            Civic issue patterns, emerging spikes, recurring geographic zones, predictive baselines, and Evidence Fusion oversight.
          </p>
        </div>

        <div className="flex flex-wrap gap-2">
          <Link to="/admin/impact" className="px-3 py-2 rounded-xl bg-navy-800 border border-teal-400/40 text-xs text-teal-200">
            Civic Impact Command Center
          </Link>
          <Link to="/admin/hotspots" className="px-3 py-2 rounded-xl bg-navy-800 border border-slate-700 text-xs text-cyan-200">
            Hotspot Map
          </Link>
          <Link to="/admin/data-quality" className="px-3 py-2 rounded-xl bg-navy-800 border border-slate-700 text-xs text-cyan-200">
            Data Quality
          </Link>
          <Link to="/admin/model-evaluation" className="px-3 py-2 rounded-xl bg-navy-800 border border-slate-700 text-xs text-cyan-200">
            Model Evaluation
          </Link>
          <button
            type="button"
            onClick={handleExport}
            className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-cyan-400 text-navy-950 text-xs font-semibold"
          >
            <Download className="w-3.5 h-3.5" /> Export Bundle
          </button>
        </div>
      </div>

      {error && <ErrorState message={error} onRetry={loadData} />}

      <form
        onSubmit={(e) => {
          e.preventDefault();
          loadData();
        }}
        className="glass-card p-4 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-6 gap-3 items-end text-xs"
      >
        <input
          type="date"
          aria-label="From date"
          value={filters.fromDate}
          onChange={(e) => setFilters((p) => ({ ...p, fromDate: e.target.value }))}
          className="input-field text-xs"
        />
        <input
          type="date"
          aria-label="To date"
          value={filters.toDate}
          onChange={(e) => setFilters((p) => ({ ...p, toDate: e.target.value }))}
          className="input-field text-xs"
        />
        <select
          value={filters.category}
          onChange={(e) => setFilters((p) => ({ ...p, category: e.target.value }))}
          className="input-field text-xs"
        >
          <option value="">All Categories</option>
          {['POTHOLE_ROAD', 'GARBAGE', 'WATER_LEAKAGE', 'BLOCKED_DRAINAGE', 'BROKEN_STREETLIGHT', 'OTHER_INFRASTRUCTURE'].map((c) => (
            <option key={c} value={c}>{c}</option>
          ))}
        </select>
        <select
          value={filters.wardId}
          onChange={(e) => setFilters((p) => ({ ...p, wardId: e.target.value }))}
          className="input-field text-xs"
        >
          <option value="">All Verified Wards</option>
          {wards.map((w) => (
            <option key={w.id || w.code} value={w.id || w.code}>{w.name || w.code}</option>
          ))}
        </select>
        <select
          value={filters.status}
          onChange={(e) => setFilters((p) => ({ ...p, status: e.target.value }))}
          className="input-field text-xs"
        >
          <option value="">All Statuses</option>
          {['SUBMITTED', 'UNDER_REVIEW', 'CONFIRMED', 'ASSIGNED', 'IN_PROGRESS', 'RESOLVED', 'REJECTED'].map((s) => (
            <option key={s} value={s}>{s}</option>
          ))}
        </select>
        <button
          type="submit"
          className="inline-flex items-center justify-center gap-1.5 px-3 py-2 rounded-xl bg-teal-500/20 border border-teal-400/40 text-teal-200 font-semibold"
        >
          <Filter className="w-3.5 h-3.5" /> Apply Filters
        </button>
      </form>

      {loading ? (
        <LoadingSkeleton cards={4} />
      ) : (
        <>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4">
            <StatCard
              title="Total AI Analyses"
              value={summary.totalAnalyses ?? 0}
              subtitle={`Avg confidence: ${Math.round((summary.averageConfidence || 0) * 100)}%`}
              icon={Sparkles}
            />
            <StatCard
              title="Uncertain / Non-Civic"
              value={summary.uncertain ?? 0}
              subtitle="Flagged for human inspection"
              icon={ShieldAlert}
            />
            <StatCard
              title="Pending Duplicate Reviews"
              value={dups.pending ?? 0}
              subtitle={`${dups.accepted ?? 0} merged • ${dups.reversed ?? 0} reversed`}
              icon={GitMerge}
            />
            <StatCard
              title="Provider Failures"
              value={summary.failedOrUnavailable ?? 0}
              subtitle={`Reviewer overrides: ${summary.reviewerOverrides ?? 0}`}
              icon={AlertTriangle}
            />
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <DataChart
              title="AI Classifications by Category"
              type="bar"
              data={analytics?.byCategory || []}
            />
            <DataChart
              title="AI Analysis Outcomes"
              type="pie"
              data={analytics?.byStatus || []}
            />
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <DataChart
              title="Observed Facts: Unresolved Incident Trend"
              type="bar"
              data={overview?.unresolvedTrends || []}
            />
            <DataChart
              title="Observed Facts: Verification & Evidence-Backed Resolution"
              type="bar"
              data={overview?.verificationTrends || []}
            />
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6 text-xs">
            <div className="glass-card p-6 space-y-3">
              <h2 className="font-display text-base font-semibold text-white flex items-center gap-2">
                <TrendingUp className="w-4 h-4 text-amber-400" /> Emerging Issue Detection (Potential Patterns Only)
              </h2>
              <p className="text-slate-400">
                7-Day Delta: {overview?.historicalComparison?.recent7DaysCount ?? 0} recent vs{' '}
                {overview?.historicalComparison?.previous7DaysCount ?? 0} prior baseline • Unresolved:{' '}
                <strong className="text-white">{overview?.unresolvedIncidentsCount ?? 0}</strong> • Recurring spatial zones:{' '}
                <strong className="text-cyan-300">{overview?.recurringZonesCount ?? 0}</strong> • Proof-backed resolutions:{' '}
                <strong className="text-teal-300">{overview?.resolutionTrends?.evidenceBackedResolved ?? 0}</strong>
              </p>
              {overview?.emergingSignals?.length ? (
                <div className="space-y-2">
                  {overview.emergingSignals.map((sig) => (
                    <div key={sig.category} className="p-2.5 rounded-lg bg-navy-900 border border-amber-500/30 space-y-1">
                      <div className="flex justify-between">
                        <span className="font-mono text-amber-300">{sig.category} • Potential Pattern (Not Confirmed Emergency)</span>
                        <span>+{sig.growthPercent}% ({sig.recentCount} recent)</span>
                      </div>
                      {sig.uncertaintyNote && <p className="text-slate-400 text-[11px]">{sig.uncertaintyNote}</p>}
                    </div>
                  ))}
                </div>
              ) : (
                <p className="text-slate-400">No statistically emerging category spikes detected in the past 7 days.</p>
              )}
              {overview?.recurringZones?.length > 0 && (
                <div className="pt-2 border-t border-slate-800 space-y-1.5">
                  <p className="font-semibold text-slate-300 flex items-center gap-1">
                    <Flame className="w-3.5 h-3.5 text-rose-400" /> Top Recurring Zones
                  </p>
                  {overview.recurringZones.slice(0, 4).map((z, idx) => (
                    <div key={idx} className="flex justify-between p-2 rounded-lg bg-navy-900 border border-slate-800">
                      <span className="font-mono text-slate-300">{z.lat}, {z.lng} ({z.dominantCategory})</span>
                      <span className="text-cyan-300 font-semibold">{z.densityCount} incidents ({z.unresolvedCount ?? 0} unresolved)</span>
                    </div>
                  ))}
                </div>
              )}
            </div>

            <div className="glass-card p-6 space-y-3">
              <h2 className="font-display text-base font-semibold text-white">
                Statistical Forecast (Separate From Observed Facts)
              </h2>
              {predictions?.predictionStatus === 'INSUFFICIENT DATA' ||
              predictions?.predictionStatus === 'Insufficient data for reliable prediction.' ? (
                <div className="p-3.5 rounded-xl bg-amber-500/10 border border-amber-500/30 text-amber-200 space-y-1">
                  <p className="font-mono font-semibold">Insufficient data for reliable prediction.</p>
                  <p>
                    Observed sample: {predictions.sampleReportCount ?? 0} report(s) over{' '}
                    {predictions.historicalSpanDays ?? 0} day(s). Minimum 10 reports across 14+ days required.
                  </p>
                </div>
              ) : (
                <div className="space-y-3">
                  <div className="grid grid-cols-2 gap-3">
                    <div className="p-3 rounded-lg bg-navy-900 border border-slate-800">
                      <p className="text-slate-400">Expected Next 7d Volume</p>
                      <p className="font-mono text-white text-base mt-1">{String(predictions?.expectedNext7DaysVolume ?? 'Insufficient data for reliable prediction.')}</p>
                      {predictions?.predictionInterval && typeof predictions.predictionInterval === 'object' && (
                        <p className="text-[11px] text-slate-400">
                          Interval: [{predictions.predictionInterval.lowerBound} – {predictions.predictionInterval.upperBound}]
                        </p>
                      )}
                    </div>
                    <div className="p-3 rounded-lg bg-navy-900 border border-slate-800">
                      <p className="text-slate-400">Validation &amp; Confidence</p>
                      <p className="font-mono text-cyan-300 text-base mt-1">{String(predictions?.confidence ?? 'N/A')}</p>
                      {predictions?.holdoutValidation?.maeReports !== undefined && (
                        <p className="text-[11px] text-slate-400">7d Holdout MAE: {predictions.holdoutValidation.maeReports}</p>
                      )}
                    </div>
                    <div className="p-3 rounded-lg bg-navy-900 border border-slate-800 col-span-2">
                      <p className="text-slate-400">Unresolved Trend &amp; Recurrence</p>
                      <p className="text-slate-200 mt-1">
                        Trend: {String(predictions?.unresolvedTrendForecast ?? 'STABLE')} • {String(predictions?.recurrenceRiskEstimate ?? '')}
                      </p>
                    </div>
                  </div>
                </div>
              )}
              {predictions?.causalDisclaimer && (
                <p className="text-[11px] text-amber-200/80">{predictions.causalDisclaimer}</p>
              )}
              <ul className="text-[11px] text-slate-400 list-disc pl-4 space-y-0.5">
                {(predictions?.limitations || []).map((lim, i) => (
                  <li key={i}>{lim}</li>
                ))}
              </ul>
            </div>
          </div>

          {cityComparison?.cities?.length > 0 && (
            <div className="glass-card p-6 space-y-3 text-xs">
              <h2 className="font-display text-base font-semibold text-white">
                Multi-City Aggregated Comparison ({cityComparison.scope})
              </h2>
              <p className="text-slate-400">{cityComparison.note}</p>
              <div className="overflow-x-auto">
                <table className="w-full text-left text-slate-300">
                  <thead className="text-slate-400 border-b border-slate-800">
                    <tr>
                      <th className="py-2 pr-4">City</th>
                      <th className="py-2 pr-4">Reports</th>
                      <th className="py-2 pr-4">Canonical</th>
                      <th className="py-2 pr-4">Unresolved</th>
                      <th className="py-2">Forecast Status</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-800/70">
                    {cityComparison.cities.map((c) => (
                      <tr key={c.cityId}>
                        <td className="py-2 pr-4 font-semibold text-white">{c.cityName} ({c.cityId})</td>
                        <td className="py-2 pr-4">{c.reportCount}</td>
                        <td className="py-2 pr-4">{c.canonicalIncidents}</td>
                        <td className="py-2 pr-4">{c.unresolvedIncidents}</td>
                        <td className="py-2 font-mono text-cyan-300">{c.forecastStatus}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}

          <div className="space-y-4">
            <div className="flex items-center justify-between">
              <h2 className="font-display text-lg font-semibold text-white">
                AI-Analyzed Incidents
              </h2>
              <Link to="/admin/incidents" className="text-xs text-cyan-300 hover:text-cyan-200">
                Open Full Queue
              </Link>
            </div>

            {!incidents.length ? (
              <EmptyState
                icon={Sparkles}
                title="No AI-Analyzed Incidents Yet"
                description="Analyze submitted citizen reports to populate AI classifications, priority scores, and duplicate fusion candidates."
              />
            ) : (
              <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
                {incidents.map((inc) => (
                  <IncidentCard
                    key={inc.id}
                    incident={inc}
                    linkPrefix="/admin/incidents"
                  />
                ))}
              </div>
            )}
          </div>
        </>
      )}
    </div>
  );
}
