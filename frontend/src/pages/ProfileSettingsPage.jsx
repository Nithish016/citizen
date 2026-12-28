import { useState } from 'react';
import { Globe, MapPin, Trash2, User } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { usePlatform } from '../context/PlatformContext';
import { LANGUAGE_OPTIONS } from '../i18n/translations';
import { deleteOwnAccount } from '../services/pilotService';

export default function ProfileSettingsPage() {
  const { user, logout } = useAuth();
  const { config, language, setLanguage } = usePlatform();
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [deleting, setDeleting] = useState(false);
  const [deleteError, setDeleteError] = useState('');

  const handleAccountDelete = async () => {
    setDeleting(true);
    setDeleteError('');
    try {
      await deleteOwnAccount();
      logout();
    } catch (err) {
      setDeleteError(err?.response?.data?.message || 'Unable to delete account right now.');
      setDeleting(false);
    }
  };

  return (
    <div className="max-w-3xl space-y-6">
      <div>
        <h1 className="font-display text-2xl font-bold text-white">
          Profile &amp; Settings
        </h1>
        <p className="text-sm text-slate-400 mt-1">
          Manage your account preferences, city scope, and interface language.
        </p>
      </div>

      <div className="glass-card p-6 space-y-4">
        <div className="flex items-center gap-3">
          <div className="w-11 h-11 rounded-xl bg-cyan-500/15 border border-cyan-400/25 flex items-center justify-center">
            <User className="w-5 h-5 text-cyan-300" />
          </div>
          <div>
            <p className="font-semibold text-white">{user?.fullName || 'Citizen Account'}</p>
            <p className="text-xs text-slate-400">{user?.email || 'Not signed in'}</p>
          </div>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4 pt-2 text-sm">
          <div className="p-4 rounded-xl bg-navy-900 border border-slate-800">
            <p className="text-xs text-slate-400">Role</p>
            <p className="font-mono text-cyan-300 mt-1">{user?.role || 'CITIZEN'}</p>
          </div>
          <div className="p-4 rounded-xl bg-navy-900 border border-slate-800">
            <p className="text-xs text-slate-400 flex items-center gap-1">
              <MapPin className="w-3.5 h-3.5 text-teal-400" /> Assigned City
            </p>
            <p className="text-white mt-1">
              {config?.defaultCity?.name || 'Hyderabad'} ({user?.cityId || config?.defaultCity?.cityId || 'hyd-in'})
            </p>
          </div>
        </div>
      </div>

      <div className="glass-card p-6 space-y-4">
        <div className="flex items-center gap-2">
          <Globe className="w-5 h-5 text-cyan-400" />
          <h2 className="font-display text-lg font-semibold text-white">
            Language Preference (India Multi-Language)
          </h2>
        </div>
        <p className="text-xs text-slate-400">
          GroundTruth AI supports 8 Indian regional languages with localized dates, numbers, and notifications.
        </p>

        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
          {LANGUAGE_OPTIONS.map((opt) => (
            <button
              key={opt.code}
              type="button"
              onClick={() => setLanguage(opt.code)}
              className={`px-3 py-2 rounded-xl text-sm font-medium border transition text-left ${
                language === opt.code
                  ? 'bg-cyan-500/20 border-cyan-400/40 text-cyan-200'
                  : 'bg-navy-900 border-slate-800 text-slate-300 hover:text-white'
              }`}
            >
              <span className="block text-sm">{opt.nativeLabel}</span>
              <span className="block text-[11px] text-slate-400">
                {opt.label} ({opt.code.toUpperCase()})
              </span>
            </button>
          ))}
        </div>
      </div>

      <div className="glass-card p-6 space-y-4 border border-rose-500/25">
        <div className="flex items-center gap-2">
          <Trash2 className="w-5 h-5 text-rose-400" />
          <h2 className="font-display text-lg font-semibold text-white">
            Account Deletion &amp; Data Erasure
          </h2>
        </div>
        <p className="text-xs text-slate-400">
          Anonymizes your account name, email, and phone immediately and deactivates login while preserving public-safe anonymized civic evidence.
        </p>
        {deleteError && <p className="text-xs text-rose-300">{deleteError}</p>}
        {!confirmDelete ? (
          <button
            type="button"
            onClick={() => setConfirmDelete(true)}
            className="px-4 py-2 rounded-xl bg-rose-500/15 hover:bg-rose-500/25 border border-rose-500/30 text-rose-200 text-xs font-medium"
          >
            Request Immediate Account Erasure
          </button>
        ) : (
          <div className="flex flex-wrap items-center gap-3">
            <button
              type="button"
              disabled={deleting}
              onClick={handleAccountDelete}
              className="px-4 py-2 rounded-xl bg-rose-500 hover:bg-rose-400 text-white text-xs font-semibold"
            >
              {deleting ? 'Anonymizing...' : 'Confirm Permanent Deletion'}
            </button>
            <button
              type="button"
              onClick={() => setConfirmDelete(false)}
              className="px-4 py-2 rounded-xl bg-navy-900 border border-slate-700 text-slate-300 text-xs"
            >
              Cancel
            </button>
          </div>
        )}
      </div>
    </div>
  );
}
