import { useEffect, useState } from 'react';
import { ScrollText } from 'lucide-react';
import { fetchAuditLogs } from '../../services/adminService';
import LoadingSkeleton from '../../components/LoadingSkeleton';
import EmptyState from '../../components/EmptyState';
import ErrorState from '../../components/ErrorState';

export default function AdminAuditLogsPage() {
  const [logs, setLogs] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadLogs = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await fetchAuditLogs({ page: 0, size: 50 });
      const items = res?.data?.content || res?.data || [];
      setLogs(Array.isArray(items) ? items : []);
    } catch (err) {
      if (err?.response?.status === 404 || err?.response?.status === 401 || err?.response?.status === 403) {
        setLogs([]);
      } else {
        setError(err?.response?.data?.message || 'Unable to load audit logs.');
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadLogs();
  }, []);

  return (
    <div className="space-y-6">
      <div>
        <h1 className="font-display text-2xl font-bold text-white">
          Security &amp; Action Audit Logs
        </h1>
        <p className="text-sm text-slate-400 mt-1">
          Immutable log of status updates, incident merges, role changes, and verification events.
        </p>
      </div>

      {error && <ErrorState message={error} onRetry={loadLogs} />}

      {loading ? (
        <LoadingSkeleton lines={6} />
      ) : !logs.length ? (
        <EmptyState
          icon={ScrollText}
          title="No Audit Entries Recorded"
          description="Audit trails will appear here as reviewers and administrators manage incidents."
        />
      ) : (
        <div className="glass-card overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead className="border-b border-slate-800 text-slate-400 uppercase">
              <tr>
                <th className="p-3.5">Timestamp</th>
                <th className="p-3.5">Actor</th>
                <th className="p-3.5">Action</th>
                <th className="p-3.5">Target</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/70 text-slate-200">
              {logs.map((entry, idx) => (
                <tr key={entry.id || idx}>
                  <td className="p-3.5 font-mono text-slate-400">
                    {entry.createdAt ? new Date(entry.createdAt).toLocaleString() : '—'}
                  </td>
                  <td className="p-3.5">{entry.actorEmail || entry.actorId}</td>
                  <td className="p-3.5 font-mono text-cyan-300">{entry.action}</td>
                  <td className="p-3.5 font-mono">{entry.targetId}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
