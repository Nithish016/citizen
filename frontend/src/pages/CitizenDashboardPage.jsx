import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { CheckCircle2, Clock, FilePlus2, FileText } from 'lucide-react';
import { fetchMyReports } from '../services/reportService';
import StatCard from '../components/StatCard';
import IncidentCard from '../components/IncidentCard';
import LoadingSkeleton from '../components/LoadingSkeleton';
import EmptyState from '../components/EmptyState';
import ErrorState from '../components/ErrorState';

export default function CitizenDashboardPage() {
  const [reports, setReports] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadReports = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await fetchMyReports({ size: 6 });
      const items = res?.data?.content || res?.data || res?.content || [];
      setReports(Array.isArray(items) ? items : []);
    } catch (err) {
      if (err?.response?.status === 404 || err?.response?.status === 401) {
        setReports([]);
      } else {
        setError(err?.response?.data?.message || 'Could not load citizen reports.');
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadReports();
  }, []);

  const total = reports.length;
  const inReview = reports.filter((r) => r.status !== 'RESOLVED').length;
  const resolved = reports.filter((r) => r.status === 'RESOLVED').length;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl font-bold text-white">Citizen Dashboard</h1>
          <p className="text-sm text-slate-400 mt-1">
            Track your submitted civic reports and resolution updates.
          </p>
        </div>

        <Link
          to="/citizen/report"
          className="inline-flex items-center gap-2 px-4 py-2.5 rounded-xl bg-cyan-400 hover:bg-cyan-300 text-navy-950 text-sm font-semibold transition"
        >
          <FilePlus2 className="w-4 h-4" />
          Report New Issue
        </Link>
      </div>

      {error && <ErrorState message={error} onRetry={loadReports} />}

      {loading ? (
        <LoadingSkeleton cards={3} />
      ) : (
        <>
          <div className="grid grid-cols-1 md:grid-cols-3 gap-5">
            <StatCard
              title="Submitted Reports"
              value={total}
              subtitle="Verified records returned from API"
              icon={FileText}
            />
            <StatCard
              title="Active / In Review"
              value={inReview}
              subtitle="Awaiting field or authority action"
              icon={Clock}
            />
            <StatCard
              title="Resolved"
              value={resolved}
              subtitle="Confirmed municipal closures"
              icon={CheckCircle2}
            />
          </div>

          <div className="space-y-4">
            <h2 className="font-display text-lg font-semibold text-white">
              Recent Activity
            </h2>
            {!reports.length ? (
              <EmptyState
                title="No Citizen Reports Yet"
                description="Your submitted civic reports will appear here once submitted and connected to the reporting API."
                action={
                  <Link
                    to="/citizen/report"
                    className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-cyan-500/15 border border-cyan-400/30 text-cyan-200 text-sm font-medium"
                  >
                    <FilePlus2 className="w-4 h-4" /> Submit First Report
                  </Link>
                }
              />
            ) : (
              <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
                {reports.map((rep) => (
                  <IncidentCard
                    key={rep.id}
                    incident={rep}
                    linkPrefix="/incidents"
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
