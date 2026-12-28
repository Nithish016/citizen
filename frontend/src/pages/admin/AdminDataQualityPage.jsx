import { useEffect, useState } from 'react';
import { ClipboardCheck, Download, Filter } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import { fetchReportQualityMetrics } from '../../services/pilotService';
import { fetchCityWards } from '../../services/adminService';
import LoadingSkeleton from '../../components/LoadingSkeleton';
import ErrorState from '../../components/ErrorState';

export default function AdminDataQualityPage() {
  const { user } = useAuth();
  const activeCityId =
    localStorage.getItem('groundtruth_city_id') || user?.cityId || 'hyd-in';

  const [wards, setWards] = useState([]);
  const [filters, setFilters] = useState({
    fromDate: '',
    toDate: '',
    category: '',
    wardId: '',
    status: '',
  });
  const [metrics, setMetrics] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadData = async () => {
    setLoading(true);
    setError('');
    try {
      const [res, wRes] = await Promise.all([
        fetchReportQualityMetrics(activeCityId, {
          fromDate: filters.fromDate ? `${filters.fromDate}T00:00:00Z` : undefined,
          toDate: filters.toDate ? `${filters.toDate}T23:59:59Z` : undefined,
          category: filters.category || undefined,
          wardId: filters.wardId || undefined,
          status: filters.status || undefined,
        }),
        fetchCityWards(activeCityId).catch(() => ({ data: [] })),
      ]);
      setMetrics(res?.data || null);
      setWards(Array.isArray(wRes?.data) ? wRes.data : []);
    } catch (err) {
      setError(err?.response?.data?.message || 'Unable to load report data quality metrics.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadData();
  }, [activeCityId]);

  const exportQuality = () => {
    const blob = new Blob([JSON.stringify(metrics || {}, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `groundtruth-${activeCityId}-data-quality.json`;
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl font-bold text-white flex items-center gap-2">
            <ClipboardCheck className="w-6 h-6 text-teal-400" /> Data Quality Intelligence ({activeCityId})
          </h1>
          <p className="text-sm text-slate-400 mt-1">
            Real-time submission completeness, evidence integrity, GPS validity, and moderation hygiene calculated from PostgreSQL records.
          </p>
        </div>

        <button
          type="button"
          onClick={exportQuality}
          className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-cyan-400 text-navy-950 text-xs font-semibold"
        >
          <Download className="w-4 h-4" /> Export Quality Report
        </button>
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
          value={filters.fromDate}
          onChange={(e) => setFilters((p) => ({ ...p, fromDate: e.target.value }))}
          className="input-field text-xs"
        />
        <input
          type="date"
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
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4 text-xs">
          {[
            ['Total Reports', metrics?.totalReports ?? 0],
            ['Valid Report %', metrics?.validReportPercentage ?? 'NOT ENOUGH DATA'],
            ['Incomplete Report %', metrics?.incompleteReportPercentage ?? 'NOT ENOUGH DATA'],
            ['Evidence Quality %', metrics?.evidenceQualityPercentage ?? 'NOT ENOUGH DATA'],
            ['Missing / Unusable Evidence', metrics?.missingOrUnusableEvidence ?? 0],
            ['Location Accuracy %', metrics?.locationAccuracyPercentage ?? 'NOT ENOUGH DATA'],
            ['Incorrect Location Flags', metrics?.incorrectLocationFlags ?? 0],
            ['Incorrect Category Signals', metrics?.incorrectCategorySuggestions ?? 0],
            ['Incomplete Submissions', metrics?.incompleteSubmissions ?? 0],
            ['Duplicate Accuracy %', metrics?.duplicateSuggestionAccuracy ?? 'NOT ENOUGH DATA'],
            ['AI Correction Rate %', metrics?.aiClassificationCorrectionRate ?? 'NOT ENOUGH DATA'],
            ['Reviewer Rejection %', metrics?.reviewerRejectionRate ?? 'NOT ENOUGH DATA'],
            ['Spam / Rejected Incidents', metrics?.spamOrRejectedCount ?? 0],
            ['Inappropriate Content Flags', metrics?.inappropriateContentFlags ?? 0],
          ].map(([label, val]) => (
            <div key={label} className="glass-card p-5">
              <p className="text-slate-400">{label}</p>
              <p className="font-display text-xl font-bold text-white mt-1">{String(val)}</p>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
