import { Navigate, useLocation } from 'react-router-dom';
import { ShieldAlert } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import LoadingSkeleton from './LoadingSkeleton';

export default function ProtectedRoute({ allowedRoles, children }) {
  const { isAuthenticated, user, authLoading } = useAuth();
  const location = useLocation();

  if (authLoading) {
    return <LoadingSkeleton lines={4} />;
  }

  if (!isAuthenticated) {
    return <Navigate to="/login" state={{ from: location.pathname }} replace />;
  }

  if (allowedRoles?.length && !allowedRoles.includes(user?.role)) {
    return (
      <div className="glass-card p-8 max-w-lg mx-auto text-center space-y-3 mt-10">
        <div className="w-12 h-12 rounded-2xl bg-amber-500/15 border border-amber-400/30 flex items-center justify-center mx-auto">
          <ShieldAlert className="w-6 h-6 text-amber-300" />
        </div>
        <h2 className="font-display text-xl font-semibold text-white">
          Restricted Workspace
        </h2>
        <p className="text-sm text-slate-400">
          Your current role ({user?.role || 'UNKNOWN'}) does not have permission to access this view.
        </p>
      </div>
    );
  }

  return children;
}
