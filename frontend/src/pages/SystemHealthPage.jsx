import { useHealthStatus } from '../hooks/useHealthStatus';
import LoadingState from '../components/LoadingState';
import ErrorState from '../components/ErrorState';

export default function SystemHealthPage() {
  const { health, config, loading, error, refreshStatus } = useHealthStatus();

  if (loading && !health) {
    return <LoadingState message="Fetching live backend and Supabase PostgreSQL diagnostics..." />;
  }

  return (
    <div className="space-y-6">
      <div>
        <h1 className="font-display text-2xl font-bold text-white">
          System &amp; Supabase PostgreSQL Health
        </h1>
        <p className="text-sm text-slate-400 mt-1">
          Live JSON telemetry returned by <code className="text-cyan-300">GET /api/v1/health</code> and <code className="text-cyan-300">GET /api/v1/meta/config</code>.
        </p>
      </div>

      {error && (
        <ErrorState
          title="Health Check Failed"
          message={error}
          onRetry={refreshStatus}
        />
      )}

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="glass-card p-6">
          <h2 className="font-display text-base font-semibold text-white mb-3">
            /api/v1/health
          </h2>
          <pre className="text-xs font-mono text-cyan-200 bg-navy-950/90 border border-slate-800 rounded-xl p-4 overflow-x-auto">
            {JSON.stringify(health, null, 2)}
          </pre>
        </div>

        <div className="glass-card p-6">
          <h2 className="font-display text-base font-semibold text-white mb-3">
            /api/v1/meta/config
          </h2>
          <pre className="text-xs font-mono text-teal-200 bg-navy-950/90 border border-slate-800 rounded-xl p-4 overflow-x-auto">
            {JSON.stringify(config, null, 2)}
          </pre>
        </div>
      </div>
    </div>
  );
}
