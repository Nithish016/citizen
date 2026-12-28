import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { AlertOctagon, CheckCircle2, Clock, FileText, ShieldCheck } from 'lucide-react';
import { fetchAdminDashboard } from '../../services/adminService';
import StatCard from '../../components/StatCard';
import IncidentCard from '../../components/IncidentCard';
import LoadingSkeleton from '../../components/LoadingSkeleton';
import EmptyState from '../../components/EmptyState';
import ErrorState from '../../components/ErrorState';

export default function AdminDashboardPage() {
  const [dashboard, setDashboard] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadDashboard = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await fetchAdminDashboard();
      setDashboard(res?.data || res || null);
    } catch (err) {
      if (err?.response?.status === 404 || err?.response?.status === 401 || err?.response?.status === 403) {
        setDashboard(null);
      } else {
        setError(err?.response?.data?.message || 'Unable to load command center metrics.');
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadDashboard();
  }, []);

  const stats = dashboard?.stats || {};
  const queue = dashboard?.priorityQueue || [];

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl font-bold text-white">
            Civic Intelligence Command Center
          </h1>
          <p className="text-sm text-slate-400 mt-1">
            Authority monitoring for verified incidents, priority queues, and municipal response.
          </p>
        </div>

        <Link
          to="/admin/map"
          className="px-4 py-2 rounded-xl bg-cyan-500/15 hover:bg-cyan-500/25 border border-cyan-400/30 text-cyan-200 text-xs font-medium transition"
        >
          Open Live Map Monitor
        </Link>
      </div>

      {error && <ErrorState message={error} onRetry={loadDashboard} />}

      {loading ? (
        <LoadingSkeleton cards={4} />
      ) : (
        <>
          <div className="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-5 gap-4">
            <StatCard title="Total Reports" value={stats.totalReports ?? '—'} icon={FileText} />
            <StatCard title="Open Incidents" value={stats.openIncidents ?? '—'} icon={Clock} />
            <StatCard title="Under Review" value={stats.underReviewIncidents ?? '—'} icon={ShieldCheck} />
            <StatCard title="Resolved" value={stats.resolvedIncidents ?? '—'} icon={CheckCircle2} />
            <StatCard title="High Priority" value={stats.highPriorityIncidents ?? '—'} icon={AlertOctagon} />
          </div>

          <div className="space-y-4">
            <div className="flex items-center justify-between">
              <h2 className="font-display text-lg font-semibold text-white">
                Priority Incident Queue
              </h2>
              <Link to="/admin/incidents" className="text-xs text-cyan-300 hover:text-cyan-200">
                View All Incidents
              </Link>
            </div>

            {!queue.length ? (
              <EmptyState
                title="No Incidents in Queue"
                description="Live metrics and priority queues will populate automatically once Phase 6 admin endpoints and citizen reports are active."
              />
            ) : (
              <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
                {queue.map((inc) => (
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
