import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { FilePlus2, FileText } from 'lucide-react';
import { fetchMyReports } from '../services/reportService';
import IncidentCard from '../components/IncidentCard';
import LoadingSkeleton from '../components/LoadingSkeleton';
import EmptyState from '../components/EmptyState';
import ErrorState from '../components/ErrorState';

const STATUS_FILTERS = [
  'ALL',
  'SUBMITTED',
  'UNDER_REVIEW',
  'CONFIRMED',
  'ASSIGNED',
  'IN_PROGRESS',
  'RESOLVED',
  'REJECTED',
];

export default function MyReportsPage() {
  const [reports, setReports] = useState([]);
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadReports = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await fetchMyReports({
        status: statusFilter === 'ALL' ? undefined : statusFilter,
      });
      const items = res?.data?.content || res?.data || res?.content || [];
      setReports(Array.isArray(items) ? items : []);
    } catch (err) {
      if (err?.response?.status === 404 || err?.response?.status === 401) {
        setReports([]);
      } else {
        setError(err?.response?.data?.message || 'Unable to load your reports.');
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadReports();
  }, [statusFilter]);

  const filtered =
    statusFilter === 'ALL'
      ? reports
      : reports.filter((r) => (r.status || 'SUBMITTED') === statusFilter);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl font-bold text-white">My Reports</h1>
          <p className="text-sm text-slate-400 mt-1">
            Monitor every submission and its linked incident progress.
          </p>
        </div>

        <Link
          to="/citizen/report"
          className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-cyan-400 hover:bg-cyan-300 text-navy-950 text-sm font-semibold transition"
        >
          <FilePlus2 className="w-4 h-4" /> New Report
        </Link>
      </div>

      <div className="flex flex-wrap gap-2">
        {STATUS_FILTERS.map((status) => (
          <button
            key={status}
            type="button"
            onClick={() => setStatusFilter(status)}
            className={`px-3 py-1.5 rounded-xl text-xs font-medium border transition ${
              statusFilter === status
                ? 'bg-cyan-500/20 border-cyan-400/40 text-cyan-200'
                : 'bg-navy-900 border-slate-800 text-slate-400 hover:text-white'
            }`}
          >
            {status.replace('_', ' ')}
          </button>
        ))}
      </div>

      {error && <ErrorState message={error} onRetry={loadReports} />}

      {loading ? (
        <LoadingSkeleton cards={3} />
      ) : !filtered.length ? (
        <EmptyState
          icon={FileText}
          title="No Reports Found"
          description={
            statusFilter === 'ALL'
              ? 'You have not submitted any civic reports yet, or the Phase 4 reporting API is pending.'
              : `No reports matching status "${statusFilter}".`
          }
        />
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
          {filtered.map((rep) => (
            <IncidentCard key={rep.id} incident={rep} linkPrefix="/incidents" />
          ))}
        </div>
      )}
    </div>
  );
}
