import { useEffect, useState } from 'react';
import { Building2, MapPin, Plus, Users } from 'lucide-react';
import {
  createCityWard,
  createDepartment,
  fetchCityWards,
  fetchDepartments,
  fetchUsers,
  updateUserRole,
} from '../../services/adminService';
import { useAuth } from '../../context/AuthContext';
import { usePlatform } from '../../context/PlatformContext';
import LoadingSkeleton from '../../components/LoadingSkeleton';
import EmptyState from '../../components/EmptyState';
import ErrorState from '../../components/ErrorState';

const ASSIGNABLE_ROLES = ['CITIZEN', 'REVIEWER', 'CITY_ADMIN', 'PLATFORM_ADMIN'];

export default function AdminUsersDepartmentsPage() {
  const { user: currentUser } = useAuth();
  const { config } = usePlatform();
  const activeCityId = currentUser?.cityId || config?.defaultCity?.cityId || 'hyd-in';

  const [users, setUsers] = useState([]);
  const [departments, setDepartments] = useState([]);
  const [wards, setWards] = useState([]);
  const [deptCode, setDeptCode] = useState('');
  const [deptName, setDeptName] = useState('');
  const [wardCode, setWardCode] = useState('');
  const [wardName, setWardName] = useState('');
  const [wardZone, setWardZone] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadDirectory = async () => {
    setLoading(true);
    setError('');
    try {
      const [usersRes, deptsRes, wardsRes] = await Promise.all([
        fetchUsers({ page: 0, size: 50 }),
        fetchDepartments(),
        fetchCityWards(activeCityId).catch(() => ({ data: [] })),
      ]);
      const userItems = usersRes?.data?.content || usersRes?.data || [];
      setUsers(Array.isArray(userItems) ? userItems : []);
      setDepartments(Array.isArray(deptsRes?.data) ? deptsRes.data : []);
      setWards(Array.isArray(wardsRes?.data) ? wardsRes.data : []);
    } catch (err) {
      setError(err?.response?.data?.message || 'Unable to load directory data.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadDirectory();
  }, [activeCityId]);

  const handleRoleChange = async (userId, newRole) => {
    setError('');
    try {
      await updateUserRole(userId, newRole);
      setUsers((prev) =>
        prev.map((u) => (u.id === userId ? { ...u, role: newRole } : u))
      );
    } catch (err) {
      setError(err?.response?.data?.message || 'Failed to update user role.');
    }
  };

  const handleCreateDept = async (e) => {
    e.preventDefault();
    if (!deptCode.trim() || !deptName.trim()) return;
    setError('');
    try {
      const res = await createDepartment({
        code: deptCode.trim().toUpperCase(),
        name: deptName.trim(),
      });
      if (res?.data) {
        setDepartments((prev) => [...prev, res.data]);
      }
      setDeptCode('');
      setDeptName('');
    } catch (err) {
      setError(err?.response?.data?.message || 'Failed to create department.');
    }
  };

  const handleCreateWard = async (e) => {
    e.preventDefault();
    if (!wardCode.trim() || !wardName.trim()) return;
    setError('');
    try {
      const res = await createCityWard(activeCityId, {
        code: wardCode.trim().toUpperCase(),
        name: wardName.trim(),
        zone: wardZone.trim() || undefined,
      });
      if (res?.data) {
        setWards((prev) => [...prev, res.data]);
      }
      setWardCode('');
      setWardName('');
      setWardZone('');
    } catch (err) {
      setError(err?.response?.data?.message || 'Failed to configure ward.');
    }
  };

  if (loading) return <LoadingSkeleton cards={2} />;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="font-display text-2xl font-bold text-white">
          City Configuration, Users &amp; Departments
        </h1>
        <p className="text-sm text-slate-400 mt-1">
          Administrator-configured pilot setup for {activeCityId} (no fabricated ward boundaries or official contacts).
        </p>
      </div>

      {error && <ErrorState message={error} onRetry={loadDirectory} />}

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="space-y-3">
          <h2 className="font-display text-lg font-semibold text-white flex items-center gap-2">
            <Users className="w-5 h-5 text-cyan-400" /> City Accounts ({users.length})
          </h2>
          {!users.length ? (
            <EmptyState
              icon={Users}
              title="No Users Loaded"
              description="No user records found for your city scope."
            />
          ) : (
            <div className="glass-card divide-y divide-slate-800">
              {users.map((u) => (
                <div key={u.id} className="p-4 flex flex-wrap items-center justify-between gap-3 text-sm">
                  <div>
                    <p className="font-medium text-white">{u.fullName}</p>
                    <p className="text-xs text-slate-400">
                      {u.email} • <span className="font-mono">{u.cityId}</span>
                    </p>
                  </div>
                  <select
                    value={u.role}
                    disabled={u.id === currentUser?.id}
                    onChange={(e) => handleRoleChange(u.id, e.target.value)}
                    className="input-field !w-auto !py-1 text-xs font-mono"
                  >
                    {ASSIGNABLE_ROLES.filter(
                      (r) => currentUser?.role === 'PLATFORM_ADMIN' || r !== 'PLATFORM_ADMIN'
                    ).map((r) => (
                      <option key={r} value={r}>
                        {r}
                      </option>
                    ))}
                  </select>
                </div>
              ))}
            </div>
          )}
        </div>

        <div className="space-y-3">
          <h2 className="font-display text-lg font-semibold text-white flex items-center gap-2">
            <Building2 className="w-5 h-5 text-teal-400" /> Configured Departments ({departments.length})
          </h2>

          <form onSubmit={handleCreateDept} className="glass-card p-4 flex flex-wrap gap-2">
            <input
              type="text"
              value={deptCode}
              onChange={(e) => setDeptCode(e.target.value)}
              placeholder="Code (e.g. ROADS-W)"
              className="input-field !w-36 text-xs font-mono"
              required
            />
            <input
              type="text"
              value={deptName}
              onChange={(e) => setDeptName(e.target.value)}
              placeholder="Department name"
              className="input-field flex-1 text-xs"
              required
            />
            <button
              type="submit"
              className="inline-flex items-center gap-1 px-3 py-2 rounded-xl bg-cyan-400 hover:bg-cyan-300 text-navy-950 text-xs font-semibold"
            >
              <Plus className="w-3.5 h-3.5" /> Add
            </button>
          </form>

          {!departments.length ? (
            <EmptyState
              icon={Building2}
              title="No Departments Configured"
              description="Add administrator-configured departments for this city using the form above."
            />
          ) : (
            <div className="glass-card divide-y divide-slate-800">
              {departments.map((d) => (
                <div key={d.id} className="p-4 flex items-center justify-between text-sm">
                  <div>
                    <p className="font-medium text-white">{d.name}</p>
                    <p className="text-xs text-slate-400">{d.cityId}</p>
                  </div>
                  <span className="text-xs font-mono text-teal-300">{d.code}</span>
                </div>
              ))}
            </div>
          )}
        </div>
      </div>

      <div className="space-y-3">
        <h2 className="font-display text-lg font-semibold text-white flex items-center gap-2">
          <MapPin className="w-5 h-5 text-sky-400" /> Administrator-Configured Wards ({wards.length})
        </h2>

        <form onSubmit={handleCreateWard} className="glass-card p-4 grid grid-cols-1 sm:grid-cols-4 gap-2">
          <input
            type="text"
            value={wardCode}
            onChange={(e) => setWardCode(e.target.value)}
            placeholder="Ward Code"
            className="input-field text-xs font-mono"
            required
          />
          <input
            type="text"
            value={wardName}
            onChange={(e) => setWardName(e.target.value)}
            placeholder="Ward Name"
            className="input-field text-xs"
            required
          />
          <input
            type="text"
            value={wardZone}
            onChange={(e) => setWardZone(e.target.value)}
            placeholder="Zone (Optional)"
            className="input-field text-xs"
          />
          <button
            type="submit"
            className="inline-flex items-center justify-center gap-1 px-3 py-2 rounded-xl bg-teal-400 hover:bg-teal-300 text-navy-950 text-xs font-semibold"
          >
            <Plus className="w-3.5 h-3.5" /> Add Ward
          </button>
        </form>

        {!wards.length ? (
          <EmptyState
            icon={MapPin}
            title="No Wards Configured Yet"
            description="Wards are configured by authorized city administrators from verified municipal datasets."
          />
        ) : (
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
            {wards.map((w) => (
              <div key={w.id} className="glass-card p-4 flex items-center justify-between text-xs">
                <div>
                  <p className="font-semibold text-white">{w.name}</p>
                  <p className="text-slate-400">{w.zone || w.cityId}</p>
                </div>
                <span className="font-mono text-cyan-300">{w.code}</span>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
