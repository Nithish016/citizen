import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { Building2, Download } from 'lucide-react';
import { fetchPartnerDashboard } from '../services/growthService';
import LoadingSkeleton from '../components/LoadingSkeleton';
import ErrorState from '../components/ErrorState';

export default function OrgDashboardPage() {
  const [searchParams] = useSearchParams();
  const orgId = searchParams.get('orgId');
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!orgId) {
      setError('Select an approved partner organization from the Community & Partners portal.');
      setLoading(false);
      return;
    }
    setLoading(true);
    fetchPartnerDashboard(orgId)
      .then((res) => setData(res?.data || null))
      .catch((err) => setError(err?.response?.data?.message || 'Unable to load organization dashboard.'))
      .finally(() => setLoading(false));
  }, [orgId]);

  const exportJson = () => {
    const blob = new Blob([JSON.stringify(data || {}, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `partner-report-${data?.organization?.cityId || 'city'}.json`;
    a.click();
    URL.revokeObjectURL(url);
  };

  if (loading) return <LoadingSkeleton cards={3} />;
  if (error) return <ErrorState message={error} />;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl font-bold text-white inline-flex items-center gap-2">
            <Building2 className="w-6 h-6 text-cyan-400" />
            {data?.organization?.name}
          </h1>
          <p className="text-xs text-slate-400 mt-1">
            City: {data?.organization?.cityId} • Type: {data?.organization?.partnerType} • Tier: {data?.organization?.planTier} (Billing configured: {data?.organization?.billingConfigured ? 'YES' : 'NO'})
          </p>
        </div>

        <button
          type="button"
          onClick={exportJson}
          className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-cyan-400 text-navy-950 text-xs font-semibold"
        >
          <Download className="w-4 h-4" /> Export Public Report
        </button>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        <div className="glass-card p-5">
          <p className="text-xs text-slate-400">Total City Incidents</p>
          <p className="font-display text-2xl font-bold text-white mt-1">{data?.analytics?.totalCityIncidents || 0}</p>
        </div>
        <div className="glass-card p-5">
          <p className="text-xs text-slate-400">Verified Incidents</p>
          <p className="font-display text-2xl font-bold text-cyan-300 mt-1">{data?.analytics?.verifiedIncidents || 0}</p>
        </div>
        <div className="glass-card p-5">
          <p className="text-xs text-slate-400">API Quota Usage</p>
          <p className="font-display text-2xl font-bold text-teal-300 mt-1">
            {data?.organization?.currentApiUsage || 0} / {data?.organization?.monthlyApiQuota || 500}
          </p>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6 text-xs">
        <div className="glass-card p-6 space-y-3">
          <h2 className="font-display text-base font-semibold text-white">Category Distribution</h2>
          {Object.entries(data?.analytics?.byCategory || {}).map(([cat, cnt]) => (
            <div key={cat} className="flex justify-between p-2.5 rounded-lg bg-navy-900 border border-slate-800">
              <span className="font-mono text-slate-300">{cat}</span>
              <span className="font-semibold text-cyan-300">{cnt}</span>
            </div>
          ))}
        </div>

        <div className="glass-card p-6 space-y-3">
          <h2 className="font-display text-base font-semibold text-white">Organization Activity History</h2>
          {(data?.activityHistory || []).slice(-8).reverse().map((act, idx) => (
            <div key={idx} className="p-2.5 rounded-lg bg-navy-900 border border-slate-800 flex justify-between">
              <span className="font-mono text-cyan-300">{act.action}</span>
              <span className="text-slate-400">{act.timestamp}</span>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
