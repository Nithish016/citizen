import { useEffect, useState } from 'react';
import { Bell, Check } from 'lucide-react';
import { fetchNotifications, markNotificationRead } from '../services/adminService';
import LoadingSkeleton from '../components/LoadingSkeleton';
import EmptyState from '../components/EmptyState';
import ErrorState from '../components/ErrorState';

export default function NotificationsPage() {
  const [notifications, setNotifications] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadNotifications = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await fetchNotifications({ page: 0, size: 30 });
      const items = res?.data?.content || res?.data || [];
      setNotifications(Array.isArray(items) ? items : []);
    } catch (err) {
      if (err?.response?.status === 404 || err?.response?.status === 401) {
        setNotifications([]);
      } else {
        setError(err?.response?.data?.message || 'Unable to load notifications.');
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadNotifications();
  }, []);

  const handleMarkRead = async (id) => {
    try {
      await markNotificationRead(id);
      setNotifications((prev) =>
        prev.map((n) => (n.id === id ? { ...n, read: true } : n))
      );
    } catch (err) {
      setError(err?.response?.data?.message || 'Failed to update notification.');
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="font-display text-2xl font-bold text-white">Notifications</h1>
        <p className="text-sm text-slate-400 mt-1">
          Real-time updates when authorities review, verify, or resolve your reports.
        </p>
      </div>

      {error && <ErrorState message={error} onRetry={loadNotifications} />}

      {loading ? (
        <LoadingSkeleton lines={5} />
      ) : !notifications.length ? (
        <EmptyState
          icon={Bell}
          title="No Notifications Yet"
          description="You are all caught up. Updates on your reports and merged incidents will appear here."
        />
      ) : (
        <div className="space-y-3">
          {notifications.map((n, idx) => (
            <div
              key={n.id || idx}
              className={`glass-card p-4 flex items-start justify-between gap-4 ${
                n.read ? 'opacity-70' : 'border-cyan-400/35'
              }`}
            >
              <div className="space-y-1">
                <p className="text-sm font-semibold text-white">{n.title || 'Incident Update'}</p>
                <p className="text-xs text-slate-300">{n.message}</p>
                <span className="text-[11px] font-mono text-slate-500 block">
                  {n.createdAt ? new Date(n.createdAt).toLocaleString() : ''}
                </span>
              </div>
              {!n.read && n.id && (
                <button
                  type="button"
                  onClick={() => handleMarkRead(n.id)}
                  className="inline-flex items-center gap-1 px-2.5 py-1 rounded-lg bg-cyan-500/15 hover:bg-cyan-500/25 border border-cyan-400/30 text-cyan-200 text-xs shrink-0"
                >
                  <Check className="w-3.5 h-3.5" /> Mark Read
                </button>
              )}
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
