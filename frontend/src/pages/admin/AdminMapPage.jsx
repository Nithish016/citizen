import { useEffect, useState } from 'react';
import { Map } from 'lucide-react';
import { fetchMapIncidents } from '../../services/incidentService';
import { usePlatform } from '../../context/PlatformContext';
import IncidentMap from '../../components/IncidentMap';
import LoadingSkeleton from '../../components/LoadingSkeleton';
import ErrorState from '../../components/ErrorState';

export default function AdminMapPage() {
  const { config } = usePlatform();
  const [incidents, setIncidents] = useState([]);
  const [category, setCategory] = useState('');
  const [status, setStatus] = useState('');
  const [priority, setPriority] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadMapData = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await fetchMapIncidents({
        category: category || undefined,
        status: status || undefined,
        priority: priority || undefined,
      });
      const items = res?.data || [];
      setIncidents(Array.isArray(items) ? items : []);
    } catch (err) {
      if (err?.response?.status === 404 || err?.response?.status === 401) {
        setIncidents([]);
      } else {
        setError(err?.response?.data?.message || 'Unable to load map incidents.');
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadMapData();
  }, [category, status, priority]);

  return (
    <div className="space-y-6">
      <div>
        <h1 className="font-display text-2xl font-bold text-white flex items-center gap-2">
          <Map className="w-6 h-6 text-cyan-400" /> Live Incident Map Monitor
        </h1>
        <p className="text-sm text-slate-400 mt-1">
          Clustered geospatial monitoring across Hyderabad wards with category and priority overlays.
        </p>
      </div>

      <div className="glass-card p-4 grid grid-cols-1 sm:grid-cols-3 gap-3">
        <select
          value={category}
          onChange={(e) => setCategory(e.target.value)}
          className="input-field"
        >
          <option value="">All Categories</option>
          {(config?.categories || []).map((c) => (
            <option key={c.code} value={c.code}>
              {c.label}
            </option>
          ))}
        </select>

        <select
          value={status}
          onChange={(e) => setStatus(e.target.value)}
          className="input-field"
        >
          <option value="">All Statuses</option>
          <option value="SUBMITTED">SUBMITTED</option>
          <option value="UNDER_REVIEW">UNDER REVIEW</option>
          <option value="CONFIRMED">CONFIRMED</option>
          <option value="ASSIGNED">ASSIGNED</option>
          <option value="IN_PROGRESS">IN PROGRESS</option>
          <option value="RESOLVED">RESOLVED</option>
          <option value="REJECTED">REJECTED</option>
        </select>

        <select
          value={priority}
          onChange={(e) => setPriority(e.target.value)}
          className="input-field"
        >
          <option value="">All Priorities</option>
          <option value="CRITICAL">CRITICAL</option>
          <option value="HIGH">HIGH</option>
          <option value="MEDIUM">MEDIUM</option>
          <option value="LOW">LOW</option>
        </select>
      </div>

      {error && <ErrorState message={error} onRetry={loadMapData} />}

      {loading ? (
        <LoadingSkeleton lines={6} />
      ) : (
        <div className="glass-card p-4">
          <IncidentMap incidents={incidents} zoom={12} height="520px" />
        </div>
      )}
    </div>
  );
}
