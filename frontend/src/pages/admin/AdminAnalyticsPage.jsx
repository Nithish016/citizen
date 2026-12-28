import { useEffect, useState } from 'react';
import { Download } from 'lucide-react';
import { fetchAdminAnalytics } from '../../services/adminService';
import {
  exportIntelligenceBundle,
  fetchIntelligenceOverview,
  fetchPredictiveAnalytics,
} from '../../services/intelligenceService';
import { useAuth } from '../../context/AuthContext';
import DataChart from '../../components/DataChart';
import LoadingSkeleton from '../../components/LoadingSkeleton';
import ErrorState from '../../components/ErrorState';

export default function AdminAnalyticsPage() {
  const { user } = useAuth();
  const activeCityId =
    localStorage.getItem('groundtruth_city_id') || user?.cityId || 'hyd-in';

  const [analytics, setAnalytics] = useState(null);
  const [overview, setOverview] = useState(null);
  const [predictions, setPredictions] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadAnalytics = async () => {
    setLoading(true);
    setError('');
    try {
      const [res, overRes, predRes] = await Promise.all([
        fetchAdminAnalytics({ cityId: activeCityId }),
        fetchIntelligenceOverview({ cityId: activeCityId }).catch(() => ({ data: null })),
        fetchPredictiveAnalytics({ cityId: activeCityId }).catch(() => ({ data: null })),
      ]);
      setAnalytics(res?.data || res || null);
      setOverview(overRes?.data || null);
      setPredictions(predRes?.data || null);
    } catch (err) {
      if (err?.response?.status === 404 || err?.response?.status === 401 || err?.response?.status === 403) {
        setAnalytics(null);
      } else {
        setError(err?.response?.data?.message || 'Unable to load analytics.');
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadAnalytics();
  }, [activeCityId]);

  const handleExport = async () => {
    const res = await exportIntelligenceBundle({ cityId: activeCityId });
    const blob = new Blob([JSON.stringify(res?.data || {}, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `groundtruth-${activeCityId}-advanced-analytics.json`;
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl font-bold text-white">
            Advanced Civic Intelligence Analytics ({activeCityId})
          </h1>
          <p className="text-sm text-slate-400 mt-1">
            Category trends, historical comparisons, ward distributions, and statistical forecasts from PostgreSQL data.
          </p>
        </div>

        <button
          type="button"
          onClick={handleExport}
          className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-cyan-400 text-navy-950 text-xs font-semibold"
        >
          <Download className="w-4 h-4" /> Export Analytics
        </button>
      </div>

      {error && <ErrorState message={error} onRetry={loadAnalytics} />}

      {loading ? (
        <LoadingSkeleton cards={3} />
      ) : (
        <div className="space-y-6">
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-4 text-xs">
            <div className="glass-card p-5">
              <p className="text-slate-400">Recent 7 Days Incidents</p>
              <p className="font-display text-2xl font-bold text-white mt-1">
                {overview?.historicalComparison?.recent7DaysCount ?? 0}
              </p>
            </div>
            <div className="glass-card p-5">
              <p className="text-slate-400">Previous 7 Days Incidents</p>
              <p className="font-display text-2xl font-bold text-cyan-300 mt-1">
                {overview?.historicalComparison?.previous7DaysCount ?? 0}
              </p>
            </div>
            <div className="glass-card p-5">
              <p className="text-slate-400">7-Day Expected Volume Forecast</p>
              <p className="font-display text-2xl font-bold text-amber-300 mt-1">
                {String(predictions?.expectedNext7DaysVolume ?? 'INSUFFICIENT DATA')}
              </p>
            </div>
          </div>

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <DataChart
              title="Incidents by Category"
              type="bar"
              data={analytics?.byCategory || []}
            />
            <DataChart
              title="Incidents by Status"
              type="pie"
              data={analytics?.byStatus || []}
            />
            <DataChart
              title="Daily Incident Trend (Historical)"
              type="bar"
              data={overview?.timeSeries || []}
            />
            <DataChart
              title="Ward-Level Distribution"
              type="bar"
              data={overview?.wardDistribution || []}
            />
          </div>
        </div>
      )}
    </div>
  );
}
