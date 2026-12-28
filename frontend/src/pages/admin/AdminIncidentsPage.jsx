import { useEffect, useState } from 'react';
import { CheckCircle2, ChevronLeft, ChevronRight, Layers, ListChecks, Search } from 'lucide-react';
import { fetchIncidents } from '../../services/incidentService';
import { bulkUpdateIncidents, fetchCityWards } from '../../services/adminService';
import { usePlatform } from '../../context/PlatformContext';
import { useAuth } from '../../context/AuthContext';
import IncidentCard from '../../components/IncidentCard';
import ConfirmationDialog from '../../components/ConfirmationDialog';
import LoadingSkeleton from '../../components/LoadingSkeleton';
import EmptyState from '../../components/EmptyState';
import ErrorState from '../../components/ErrorState';

export default function AdminIncidentsPage() {
  const { config } = usePlatform();
  const { user } = useAuth();
  const activeCityId =
    localStorage.getItem('groundtruth_city_id') || user?.cityId || 'hyd-in';

  const [incidents, setIncidents] = useState([]);
  const [wards, setWards] = useState([]);
  const [query, setQuery] = useState('');
  const [searchTerm, setSearchTerm] = useState('');
  const [wardId, setWardId] = useState('');
  const [category, setCategory] = useState('');
  const [status, setStatus] = useState('');
  const [priority, setPriority] = useState('');
  const [fromDate, setFromDate] = useState('');
  const [toDate, setToDate] = useState('');
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(0);
  const [totalElements, setTotalElements] = useState(0);

  const [selectedIds, setSelectedIds] = useState([]);
  const [bulkAction, setBulkAction] = useState('UPDATE_STATUS');
  const [bulkValue, setBulkValue] = useState('UNDER_REVIEW');
  const [confirmOpen, setConfirmOpen] = useState(false);
  const [bulkLoading, setBulkLoading] = useState(false);
  const [bulkNotice, setBulkNotice] = useState('');

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    fetchCityWards(activeCityId)
      .then((res) => setWards(Array.isArray(res?.data) ? res.data : []))
      .catch(() => {});
  }, [activeCityId]);

  const loadIncidents = async (targetPage = page) => {
    setLoading(true);
    setError('');
    try {
      const res = await fetchIncidents({
        cityId: activeCityId,
        wardId: wardId || undefined,
        q: searchTerm || undefined,
        category: category || undefined,
        status: status || undefined,
        priority: priority || undefined,
        fromDate: fromDate ? new Date(fromDate).toISOString() : undefined,
        toDate: toDate ? new Date(toDate).toISOString() : undefined,
        page: targetPage,
        size: 12,
      });
      const pageObj = res?.data;
      const items = pageObj?.content || (Array.isArray(pageObj) ? pageObj : []);
      setIncidents(Array.isArray(items) ? items : []);
      setTotalPages(pageObj?.totalPages ?? 1);
      setTotalElements(pageObj?.totalElements ?? items.length);
    } catch (err) {
      if (err?.response?.status === 404 || err?.response?.status === 401) {
        setIncidents([]);
      } else {
        setError(err?.response?.data?.message || 'Unable to fetch incidents.');
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadIncidents(page);
  }, [activeCityId, wardId, category, status, priority, fromDate, toDate, searchTerm, page]);

  const toggleSelected = (id) => {
    setSelectedIds((prev) =>
      prev.includes(id) ? prev.filter((item) => item !== id) : [...prev, id]
    );
  };

  const executeBulkAction = async () => {
    setBulkLoading(true);
    setError('');
    setBulkNotice('');
    try {
      const payload = { incidentIds: selectedIds, action: bulkAction };
      if (bulkAction === 'UPDATE_STATUS') payload.status = bulkValue;
      if (bulkAction === 'ASSIGN_DEPARTMENT') payload.departmentId = bulkValue;
      if (bulkAction === 'ASSIGN_REVIEWER') payload.reviewerIdentifier = bulkValue;

      const res = await bulkUpdateIncidents(payload);
      setBulkNotice(`Bulk ${bulkAction} applied to ${res?.data?.processedCount || selectedIds.length} incident(s).`);
      setSelectedIds([]);
      setConfirmOpen(false);
      await loadIncidents(page);
    } catch (err) {
      setError(err?.response?.data?.message || 'Bulk action failed.');
      setConfirmOpen(false);
    } finally {
      setBulkLoading(false);
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="font-display text-2xl font-bold text-white">
          Incident Management ({activeCityId})
        </h1>
        <p className="text-sm text-slate-400 mt-1">
          Server-paginated search by incident or report reference ID, ward filters, date range, and audited bulk operations.
        </p>
      </div>

      {bulkNotice && (
        <div role="status" className="p-3.5 rounded-xl bg-teal-500/10 border border-teal-500/30 text-teal-200 text-xs flex items-center gap-2">
          <CheckCircle2 className="w-4 h-4 shrink-0" />
          <span>{bulkNotice}</span>
        </div>
      )}

      <form
        onSubmit={(e) => {
          e.preventDefault();
          setPage(0);
          setSearchTerm(query.trim());
        }}
        className="glass-card p-4 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-3"
      >
        <div className="relative sm:col-span-2">
          <Search className="w-4 h-4 text-slate-500 absolute left-3 top-3" />
          <input
            type="text"
            aria-label="Search incidents or report reference code"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Search incident ID, HYD-RPT-... code, or summary..."
            className="input-field !pl-9"
          />
        </div>

        <select
          aria-label="Filter by ward"
          value={wardId}
          onChange={(e) => {
            setPage(0);
            setWardId(e.target.value);
          }}
          className="input-field"
        >
          <option value="">All Wards</option>
          {wards.map((w) => (
            <option key={w.id} value={w.id}>
              {w.code} — {w.name}
            </option>
          ))}
        </select>

        <select
          aria-label="Filter by category"
          value={category}
          onChange={(e) => {
            setPage(0);
            setCategory(e.target.value);
          }}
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
          aria-label="Filter by status"
          value={status}
          onChange={(e) => {
            setPage(0);
            setStatus(e.target.value);
          }}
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
          aria-label="Filter by priority"
          value={priority}
          onChange={(e) => {
            setPage(0);
            setPriority(e.target.value);
          }}
          className="input-field"
        >
          <option value="">All Priorities</option>
          <option value="CRITICAL">CRITICAL</option>
          <option value="HIGH">HIGH</option>
          <option value="MEDIUM">MEDIUM</option>
          <option value="LOW">LOW</option>
        </select>

        <input
          type="date"
          aria-label="From date"
          value={fromDate}
          onChange={(e) => {
            setPage(0);
            setFromDate(e.target.value);
          }}
          className="input-field"
        />

        <div className="flex gap-2">
          <input
            type="date"
            aria-label="To date"
            value={toDate}
            onChange={(e) => {
              setPage(0);
              setToDate(e.target.value);
            }}
            className="input-field"
          />
          <button
            type="submit"
            className="px-4 py-2 rounded-xl bg-cyan-400 text-navy-950 text-xs font-semibold shrink-0"
          >
            Search
          </button>
        </div>
      </form>

      {selectedIds.length > 0 && (
        <div className="glass-card p-4 border border-cyan-400/35 flex flex-wrap items-center justify-between gap-3 text-xs">
          <span className="font-semibold text-cyan-200 inline-flex items-center gap-2">
            <Layers className="w-4 h-4" />
            {selectedIds.length} incident(s) selected for bulk action
          </span>

          <div className="flex flex-wrap items-center gap-2">
            <select
              aria-label="Bulk action"
              value={bulkAction}
              onChange={(e) => {
                setBulkAction(e.target.value);
                setBulkValue(e.target.value === 'UPDATE_STATUS' ? 'UNDER_REVIEW' : '');
              }}
              className="input-field w-44 py-1.5 text-xs"
            >
              <option value="UPDATE_STATUS">Update Status</option>
              <option value="ASSIGN_DEPARTMENT">Assign Department</option>
              <option value="ASSIGN_REVIEWER">Assign Reviewer</option>
            </select>

            {bulkAction === 'UPDATE_STATUS' ? (
              <select
                aria-label="Bulk status value"
                value={bulkValue}
                onChange={(e) => setBulkValue(e.target.value)}
                className="input-field w-40 py-1.5 text-xs"
              >
                <option value="UNDER_REVIEW">UNDER_REVIEW</option>
                <option value="IN_PROGRESS">IN_PROGRESS</option>
                <option value="RESOLVED">RESOLVED</option>
              </select>
            ) : (
              <input
                type="text"
                aria-label="Bulk target identifier"
                value={bulkValue}
                onChange={(e) => setBulkValue(e.target.value)}
                placeholder={bulkAction === 'ASSIGN_REVIEWER' ? 'Reviewer email' : 'Department ID'}
                className="input-field w-48 py-1.5 text-xs"
              />
            )}

            <button
              type="button"
              disabled={!bulkValue.trim()}
              onClick={() => setConfirmOpen(true)}
              className="px-3.5 py-2 rounded-xl bg-cyan-400 text-navy-950 font-semibold disabled:opacity-50"
            >
              Apply Bulk Action
            </button>
          </div>
        </div>
      )}

      {error && <ErrorState message={error} onRetry={() => loadIncidents(page)} />}

      {loading ? (
        <LoadingSkeleton cards={6} />
      ) : !incidents.length ? (
        <EmptyState
          icon={ListChecks}
          title="No Matching Incidents"
          description="Try clearing search filters or wait for citizen reports to arrive."
        />
      ) : (
        <div className="space-y-4">
          <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
            {incidents.map((inc) => (
              <div key={inc.id} className="space-y-2">
                <label className="inline-flex items-center gap-2 text-xs text-slate-300 cursor-pointer">
                  <input
                    type="checkbox"
                    checked={selectedIds.includes(inc.id)}
                    onChange={() => toggleSelected(inc.id)}
                    className="rounded border-slate-600 text-cyan-400"
                  />
                  <span>Select for bulk action</span>
                </label>
                <IncidentCard incident={inc} linkPrefix="/admin/incidents" />
              </div>
            ))}
          </div>

          <div className="flex items-center justify-between pt-2 text-xs text-slate-400">
            <span>
              Page {page + 1} of {Math.max(1, totalPages)} • {totalElements} total matching incidents
            </span>
            <div className="flex gap-2">
              <button
                type="button"
                disabled={page <= 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg bg-navy-900 border border-slate-800 disabled:opacity-40"
              >
                <ChevronLeft className="w-3.5 h-3.5" /> Previous
              </button>
              <button
                type="button"
                disabled={page + 1 >= totalPages}
                onClick={() => setPage((p) => p + 1)}
                className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg bg-navy-900 border border-slate-800 disabled:opacity-40"
              >
                Next <ChevronRight className="w-3.5 h-3.5" />
              </button>
            </div>
          </div>
        </div>
      )}

      <ConfirmationDialog
        open={confirmOpen}
        title="Confirm Bulk Incident Action"
        message={`Apply ${bulkAction} (${bulkValue}) across ${selectedIds.length} selected incident(s)? This action will be recorded in audit logs.`}
        confirmLabel="Confirm Bulk Update"
        loading={bulkLoading}
        onCancel={() => setConfirmOpen(false)}
        onConfirm={executeBulkAction}
      />
    </div>
  );
}
