import { useEffect, useState } from 'react';
import {
  Activity,
  AlertTriangle,
  CheckCircle2,
  ClipboardCheck,
  Database,
  Download,
  Flag,
  Layers,
  Users,
} from 'lucide-react';
import {
  createImprovement,
  createPilot,
  exportAnonymizedCityData,
  fetchAdminFeedback,
  fetchImprovements,
  fetchMonitoringSnapshot,
  fetchPilotEvaluation,
  fetchPilots,
  fetchReportQualityMetrics,
  fetchReviewerAnalytics,
  recordBackupVerification,
  respondToFeedback,
  updateCityRetention,
  updateImprovement,
  updatePilot,
} from '../../services/pilotService';
import { fetchCityWards } from '../../services/adminService';
import { useAuth } from '../../context/AuthContext';
import LoadingSkeleton from '../../components/LoadingSkeleton';
import ErrorState from '../../components/ErrorState';

const TABS = [
  { id: 'campaigns', label: 'Pilot Campaigns & Eval', icon: Flag },
  { id: 'quality', label: 'Report Quality', icon: ClipboardCheck },
  { id: 'reviewers', label: 'Reviewer Workload', icon: Users },
  { id: 'feedback', label: 'Feedback & Backlog', icon: Layers },
  { id: 'monitoring', label: 'Reliability & Alerts', icon: Activity },
  { id: 'data', label: 'Data & Retention', icon: Database },
];

export default function AdminPilotOpsPage() {
  const { user } = useAuth();
  const activeCityId =
    localStorage.getItem('groundtruth_city_id') || user?.cityId || 'hyd-in';

  const [tab, setTab] = useState('campaigns');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const [pilots, setPilots] = useState([]);
  const [wards, setWards] = useState([]);
  const [evaluation, setEvaluation] = useState(null);
  const [quality, setQuality] = useState(null);
  const [reviewerData, setReviewerData] = useState(null);
  const [feedbackList, setFeedbackList] = useState([]);
  const [improvements, setImprovements] = useState([]);
  const [monitoring, setMonitoring] = useState(null);

  const [pilotForm, setPilotForm] = useState({
    name: '',
    description: '',
    startDate: '',
    endDate: '',
    wardIds: [],
    invitedEmails: '',
    reviewerEmails: '',
  });
  const [impForm, setImpForm] = useState({
    title: '',
    description: '',
    itemType: 'IMPROVEMENT',
    priority: 'MEDIUM',
    assignedOwner: '',
  });
  const [retentionDays, setRetentionDays] = useState(365);
  const [backupRef, setBackupRef] = useState('');
  const [feedbackReply, setFeedbackReply] = useState({});

  const loadAll = async () => {
    setLoading(true);
    setError('');
    try {
      const [pRes, wRes, qRes, rRes, fRes, iRes, mRes] = await Promise.all([
        fetchPilots(activeCityId),
        fetchCityWards(activeCityId).catch(() => ({ data: [] })),
        fetchReportQualityMetrics(activeCityId),
        fetchReviewerAnalytics(activeCityId),
        fetchAdminFeedback(activeCityId),
        fetchImprovements(activeCityId),
        fetchMonitoringSnapshot(),
      ]);
      setPilots(Array.isArray(pRes?.data) ? pRes.data : []);
      setWards(Array.isArray(wRes?.data) ? wRes.data : []);
      setQuality(qRes?.data || null);
      setReviewerData(rRes?.data || null);
      setFeedbackList(Array.isArray(fRes?.data) ? fRes.data : []);
      setImprovements(Array.isArray(iRes?.data) ? iRes.data : []);
      setMonitoring(mRes?.data || null);
    } catch (err) {
      setError(err?.response?.data?.message || 'Unable to load pilot operations data.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadAll();
  }, [activeCityId]);

  const downloadJson = (filename, data) => {
    const blob = new Blob([JSON.stringify(data, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    a.click();
    URL.revokeObjectURL(url);
  };

  const handleCreatePilot = async (e) => {
    e.preventDefault();
    setError('');
    setNotice('');
    try {
      await createPilot({
        cityId: activeCityId,
        name: pilotForm.name,
        description: pilotForm.description,
        startDate: pilotForm.startDate ? new Date(pilotForm.startDate).toISOString() : null,
        endDate: pilotForm.endDate ? new Date(pilotForm.endDate).toISOString() : null,
        registrationOpen: true,
        participatingWardIds: pilotForm.wardIds,
        invitedEmails: pilotForm.invitedEmails.split(',').map((s) => s.trim()).filter(Boolean),
        assignedReviewerEmails: pilotForm.reviewerEmails.split(',').map((s) => s.trim()).filter(Boolean),
      });
      setPilotForm({ name: '', description: '', startDate: '', endDate: '', wardIds: [], invitedEmails: '', reviewerEmails: '' });
      setNotice('Pilot campaign created.');
      await loadAll();
    } catch (err) {
      setError(err?.response?.data?.message || 'Could not create pilot campaign.');
    }
  };

  const handleToggleRegistration = async (pilot) => {
    try {
      await updatePilot(pilot.id, { registrationOpen: !pilot.registrationOpen });
      setNotice(`Updated registration state for ${pilot.name}.`);
      await loadAll();
    } catch (err) {
      setError(err?.response?.data?.message || 'Could not update pilot campaign.');
    }
  };

  const handleGenerateEvaluation = async (pilot) => {
    try {
      const res = await fetchPilotEvaluation(pilot.id);
      setEvaluation(res?.data || null);
      setNotice('Generated pilot evaluation report from live database records.');
    } catch (err) {
      setError(err?.response?.data?.message || 'Failed to compute pilot evaluation.');
    }
  };

  const handleCreateImprovement = async (e) => {
    e.preventDefault();
    try {
      await createImprovement({ ...impForm, cityId: activeCityId });
      setImpForm({ title: '', description: '', itemType: 'IMPROVEMENT', priority: 'MEDIUM', assignedOwner: '' });
      setNotice('Improvement task added with change history.');
      await loadAll();
    } catch (err) {
      setError(err?.response?.data?.message || 'Failed to create improvement task.');
    }
  };

  const handleRespondFeedback = async (fbId, status) => {
    try {
      await respondToFeedback(fbId, {
        adminStatus: status,
        adminResponse: feedbackReply[fbId] || 'Reviewed by pilot team.',
      });
      setNotice('Feedback response recorded.');
      await loadAll();
    } catch (err) {
      setError(err?.response?.data?.message || 'Failed to update feedback.');
    }
  };

  const handleExportCityData = async () => {
    try {
      const res = await exportAnonymizedCityData(activeCityId);
      downloadJson(`groundtruth-${activeCityId}-anonymized-export.json`, res?.data || {});
      setNotice('Anonymized city dataset exported.');
    } catch (err) {
      setError(err?.response?.data?.message || 'Export failed.');
    }
  };

  const handleRetentionSave = async (e) => {
    e.preventDefault();
    try {
      await updateCityRetention(activeCityId, Number(retentionDays));
      setNotice(`Updated retention window to ${retentionDays} days.`);
    } catch (err) {
      setError(err?.response?.data?.message || 'Failed to update retention window.');
    }
  };

  const handleBackupVerify = async (e) => {
    e.preventDefault();
    try {
      await recordBackupVerification({
        cityId: activeCityId,
        provider: 'Supabase PostgreSQL',
        snapshotReference: backupRef || 'manual-supabase-check',
      });
      setBackupRef('');
      setNotice('Backup verification recorded in audit logs.');
    } catch (err) {
      setError(err?.response?.data?.message || 'Backup check logging failed.');
    }
  };

  if (loading) return <LoadingSkeleton cards={3} />;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="font-display text-2xl font-bold text-white">
            Pilot Execution &amp; Operations ({activeCityId})
          </h1>
          <p className="text-sm text-slate-400 mt-1">
            Controlled pilot campaigns, real-world quality metrics, reviewer workload, citizen feedback triage, and reliability monitoring.
          </p>
        </div>
      </div>

      {error && <ErrorState message={error} onRetry={loadAll} />}
      {notice && (
        <div className="p-3 rounded-xl bg-teal-500/10 border border-teal-500/30 text-teal-200 text-xs flex items-center gap-2">
          <CheckCircle2 className="w-4 h-4 shrink-0" />
          <span>{notice}</span>
        </div>
      )}

      <div className="flex flex-wrap gap-2">
        {TABS.map((item) => {
          const Icon = item.icon;
          return (
            <button
              key={item.id}
              type="button"
              onClick={() => setTab(item.id)}
              className={`inline-flex items-center gap-2 px-3.5 py-2 rounded-xl text-xs font-medium border transition ${
                tab === item.id
                  ? 'bg-cyan-500/20 border-cyan-400/40 text-cyan-200'
                  : 'bg-navy-900 border-slate-800 text-slate-300 hover:text-white'
              }`}
            >
              <Icon className="w-3.5 h-3.5" />
              {item.label}
            </button>
          );
        })}
      </div>

      {tab === 'campaigns' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          <form onSubmit={handleCreatePilot} className="lg:col-span-5 glass-card p-6 space-y-4">
            <h2 className="font-display text-base font-semibold text-white">Configure Pilot Campaign</h2>
            <input
              type="text"
              required
              value={pilotForm.name}
              onChange={(e) => setPilotForm((p) => ({ ...p, name: e.target.value }))}
              placeholder="Campaign name (e.g., Madhapur Ward Pilot)"
              className="input-field text-xs"
            />
            <textarea
              rows={2}
              value={pilotForm.description}
              onChange={(e) => setPilotForm((p) => ({ ...p, description: e.target.value }))}
              placeholder="Scope and objectives..."
              className="input-field text-xs"
            />
            <div className="grid grid-cols-2 gap-3">
              <input
                type="date"
                value={pilotForm.startDate}
                onChange={(e) => setPilotForm((p) => ({ ...p, startDate: e.target.value }))}
                className="input-field text-xs"
              />
              <input
                type="date"
                value={pilotForm.endDate}
                onChange={(e) => setPilotForm((p) => ({ ...p, endDate: e.target.value }))}
                className="input-field text-xs"
              />
            </div>

            <div className="space-y-1.5">
              <p className="text-xs text-slate-300">Verified Configured Wards ({wards.length})</p>
              {wards.length === 0 ? (
                <p className="text-[11px] text-amber-300">
                  No wards configured yet for {activeCityId}. Add verified wards in Users &amp; Departments first.
                </p>
              ) : (
                <div className="max-h-28 overflow-y-auto space-y-1 p-2 rounded-xl bg-navy-900 border border-slate-800 text-xs">
                  {wards.map((w) => (
                    <label key={w.id} className="flex items-center gap-2 text-slate-200">
                      <input
                        type="checkbox"
                        checked={pilotForm.wardIds.includes(w.id)}
                        onChange={(e) => {
                          setPilotForm((p) => ({
                            ...p,
                            wardIds: e.target.checked
                              ? [...p.wardIds, w.id]
                              : p.wardIds.filter((id) => id !== w.id),
                          }));
                        }}
                      />
                      <span>{w.code} — {w.name}</span>
                    </label>
                  ))}
                </div>
              )}
            </div>

            <input
              type="text"
              value={pilotForm.invitedEmails}
              onChange={(e) => setPilotForm((p) => ({ ...p, invitedEmails: e.target.value }))}
              placeholder="Invited participant emails (comma-separated)"
              className="input-field text-xs"
            />
            <input
              type="text"
              value={pilotForm.reviewerEmails}
              onChange={(e) => setPilotForm((p) => ({ ...p, reviewerEmails: e.target.value }))}
              placeholder="Assigned reviewer emails (comma-separated)"
              className="input-field text-xs"
            />
            <button
              type="submit"
              className="px-4 py-2 rounded-xl bg-cyan-400 hover:bg-cyan-300 text-navy-950 text-xs font-semibold"
            >
              Create Pilot Campaign
            </button>
          </form>

          <div className="lg:col-span-7 space-y-4">
            <div className="glass-card p-6 space-y-3">
              <h2 className="font-display text-base font-semibold text-white">Active &amp; Past Campaigns</h2>
              {pilots.length === 0 ? (
                <p className="text-xs text-slate-400">No pilot campaigns configured for {activeCityId}.</p>
              ) : (
                pilots.map((p) => (
                  <div key={p.id} className="p-4 rounded-xl bg-navy-900 border border-slate-800 space-y-2 text-xs">
                    <div className="flex flex-wrap justify-between gap-2">
                      <div>
                        <p className="font-semibold text-white text-sm">{p.name}</p>
                        <p className="text-slate-400">
                          Wards: {p.participatingWardIds?.length || 0} • Invited: {p.invitedEmails?.length || 0} • Reviewers: {p.assignedReviewerEmails?.length || 0}
                        </p>
                      </div>
                      <div className="flex flex-wrap gap-2">
                        <button
                          type="button"
                          onClick={() => handleToggleRegistration(p)}
                          className="px-2.5 py-1 rounded-lg bg-navy-800 border border-slate-700 text-slate-200"
                        >
                          {p.registrationOpen ? 'Disable Registration' : 'Enable Registration'}
                        </button>
                        <button
                          type="button"
                          onClick={() => handleGenerateEvaluation(p)}
                          className="px-2.5 py-1 rounded-lg bg-cyan-500/20 border border-cyan-400/30 text-cyan-200"
                        >
                          Evaluate Pilot
                        </button>
                      </div>
                    </div>
                  </div>
                ))
              )}
            </div>

            {evaluation && (
              <div className="glass-card p-6 space-y-3 text-xs">
                <div className="flex items-center justify-between gap-2">
                  <h3 className="font-display text-base font-semibold text-white">
                    Pilot Evaluation: {evaluation.pilotName}
                  </h3>
                  <button
                    type="button"
                    onClick={() => downloadJson(`pilot-eval-${evaluation.pilotId}.json`, evaluation)}
                    className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-cyan-400 text-navy-950 font-semibold"
                  >
                    <Download className="w-3.5 h-3.5" /> Export Report
                  </button>
                </div>
                <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                  <div className="p-3 rounded-lg bg-navy-900 border border-slate-800">
                    <p className="text-slate-400">Active Citizens</p>
                    <p className="font-mono text-white text-base mt-1">{evaluation.activeCitizensCount}</p>
                  </div>
                  <div className="p-3 rounded-lg bg-navy-900 border border-slate-800">
                    <p className="text-slate-400">Reports Submitted</p>
                    <p className="font-mono text-white text-base mt-1">{evaluation.reportsSubmitted}</p>
                  </div>
                  <div className="p-3 rounded-lg bg-navy-900 border border-slate-800">
                    <p className="text-slate-400">AI Correction Rate</p>
                    <p className="font-mono text-cyan-300 text-base mt-1">{evaluation.aiCorrectionRate}</p>
                  </div>
                  <div className="p-3 rounded-lg bg-navy-900 border border-slate-800">
                    <p className="text-slate-400">Satisfaction (/5)</p>
                    <p className="font-mono text-teal-300 text-base mt-1">{evaluation.citizenSatisfactionAverageOutOf5}</p>
                  </div>
                </div>
              </div>
            )}
          </div>
        </div>
      )}

      {tab === 'quality' && quality && (
        <div className="grid grid-cols-2 sm:grid-cols-4 gap-4 text-xs">
          {[
            ['Valid Report %', quality.validReportPercentage],
            ['Incomplete Submissions', quality.incompleteSubmissions],
            ['Duplicate Accuracy %', quality.duplicateSuggestionAccuracy],
            ['AI Correction Rate %', quality.aiClassificationCorrectionRate],
            ['Reviewer Rejection %', quality.reviewerRejectionRate],
            ['Evidence Quality %', quality.evidenceQualityPercentage],
            ['Location Accuracy %', quality.locationAccuracyPercentage],
            ['Spam / Rejected', quality.spamOrRejectedCount],
          ].map(([label, val]) => (
            <div key={label} className="glass-card p-5">
              <p className="text-slate-400">{label}</p>
              <p className="font-display text-xl font-bold text-white mt-1">{String(val)}</p>
            </div>
          ))}
        </div>
      )}

      {tab === 'reviewers' && reviewerData && (
        <div className="glass-card p-6 space-y-4">
          <div className="p-3 rounded-xl bg-amber-500/10 border border-amber-500/30 text-amber-200 text-xs">
            {reviewerData.fairnessNotice}
          </div>
          {reviewerData.reviewers?.length ? (
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs text-slate-300">
                <thead className="text-slate-400 border-b border-slate-800">
                  <tr>
                    <th className="py-2 pr-4">Reviewer</th>
                    <th className="py-2 pr-4">Assigned</th>
                    <th className="py-2 pr-4">Reviewed</th>
                    <th className="py-2 pr-4">Pending</th>
                    <th className="py-2 pr-4">Avg First Review (h)</th>
                    <th className="py-2 pr-4">Completion %</th>
                    <th className="py-2 pr-4">Correction Rate %</th>
                    <th className="py-2">Res. Evidence</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-800/70">
                  {reviewerData.reviewers.map((r) => (
                    <tr key={r.reviewerEmail}>
                      <td className="py-2 pr-4 font-mono text-white">{r.reviewerEmail}</td>
                      <td className="py-2 pr-4">{r.reportsAssigned}</td>
                      <td className="py-2 pr-4">{r.reportsReviewed}</td>
                      <td className="py-2 pr-4">{r.pendingWorkload}</td>
                      <td className="py-2 pr-4">{String(r.averageHoursToFirstReview)}</td>
                      <td className="py-2 pr-4">{String(r.reviewCompletionRate)}</td>
                      <td className="py-2 pr-4">{String(r.reviewerCorrectionRate)}</td>
                      <td className="py-2">{r.resolutionEvidenceSubmitted}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          ) : (
            <p className="text-xs text-slate-400">NOT ENOUGH DATA — no reviewer assignments or reviews recorded yet.</p>
          )}
        </div>
      )}

      {tab === 'feedback' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          <div className="glass-card p-6 space-y-4">
            <h2 className="font-display text-base font-semibold text-white">Citizen Feedback Triage</h2>
            {feedbackList.length === 0 ? (
              <p className="text-xs text-slate-400">No feedback submissions yet.</p>
            ) : (
              <div className="space-y-3 max-h-[500px] overflow-y-auto">
                {feedbackList.map((f) => (
                  <div key={f.id} className="p-3.5 rounded-xl bg-navy-900 border border-slate-800 space-y-2 text-xs">
                    <div className="flex justify-between text-slate-400">
                      <span className="font-mono text-cyan-300">{f.feedbackType}</span>
                      <span>{f.adminStatus || 'OPEN'}</span>
                    </div>
                    <p className="text-slate-200">{f.comment || `Rating: ${f.rating}/5`}</p>
                    <div className="flex gap-2">
                      <input
                        type="text"
                        value={feedbackReply[f.id] || ''}
                        onChange={(e) => setFeedbackReply((p) => ({ ...p, [f.id]: e.target.value }))}
                        placeholder="Response note..."
                        className="input-field py-1.5 text-xs"
                      />
                      <button
                        type="button"
                        onClick={() => handleRespondFeedback(f.id, 'ACTIONED')}
                        className="px-2.5 py-1.5 rounded-lg bg-teal-500/20 border border-teal-400/30 text-teal-200 shrink-0"
                      >
                        Action
                      </button>
                    </div>
                  </div>
                ))}
              </div>
            )}
          </div>

          <div className="glass-card p-6 space-y-4">
            <h2 className="font-display text-base font-semibold text-white">Feedback-Driven Improvements Backlog</h2>
            <form onSubmit={handleCreateImprovement} className="space-y-2.5">
              <input
                type="text"
                required
                value={impForm.title}
                onChange={(e) => setImpForm((p) => ({ ...p, title: e.target.value }))}
                placeholder="Task title (bug, feature request, or improvement)"
                className="input-field text-xs"
              />
              <div className="grid grid-cols-3 gap-2">
                <select
                  value={impForm.itemType}
                  onChange={(e) => setImpForm((p) => ({ ...p, itemType: e.target.value }))}
                  className="input-field text-xs"
                >
                  <option value="BUG">Bug</option>
                  <option value="FEATURE_REQUEST">Feature Request</option>
                  <option value="IMPROVEMENT">Improvement</option>
                </select>
                <select
                  value={impForm.priority}
                  onChange={(e) => setImpForm((p) => ({ ...p, priority: e.target.value }))}
                  className="input-field text-xs"
                >
                  <option value="LOW">Low</option>
                  <option value="MEDIUM">Medium</option>
                  <option value="HIGH">High</option>
                  <option value="CRITICAL">Critical</option>
                </select>
                <input
                  type="text"
                  value={impForm.assignedOwner}
                  onChange={(e) => setImpForm((p) => ({ ...p, assignedOwner: e.target.value }))}
                  placeholder="Owner"
                  className="input-field text-xs"
                />
              </div>
              <button
                type="submit"
                className="px-3.5 py-2 rounded-xl bg-cyan-400 text-navy-950 text-xs font-semibold"
              >
                Log Improvement Task
              </button>
            </form>

            <div className="space-y-2.5 max-h-80 overflow-y-auto pt-2 border-t border-slate-800">
              {improvements.map((t) => (
                <div key={t.id} className="p-3 rounded-xl bg-navy-900 border border-slate-800 text-xs space-y-1.5">
                  <div className="flex justify-between gap-2">
                    <span className="font-semibold text-white">{t.title}</span>
                    <span className="font-mono text-cyan-300">{t.status}</span>
                  </div>
                  <p className="text-slate-400">
                    {t.itemType} • {t.priority} • Owner: {t.assignedOwner || 'Unassigned'}
                  </p>
                  {t.status !== 'COMPLETED' && (
                    <button
                      type="button"
                      onClick={async () => {
                        await updateImprovement(t.id, { status: 'COMPLETED', note: 'Completed during pilot' });
                        await loadAll();
                      }}
                      className="px-2 py-1 rounded bg-teal-500/20 text-teal-200 border border-teal-400/30"
                    >
                      Mark Completed
                    </button>
                  )}
                </div>
              ))}
            </div>
          </div>
        </div>
      )}

      {tab === 'monitoring' && monitoring && (
        <div className="space-y-4">
          {monitoring.alerts?.length > 0 && (
            <div className="space-y-2">
              {monitoring.alerts.map((a) => (
                <div key={a.code} className="p-3.5 rounded-xl bg-amber-500/10 border border-amber-500/30 text-amber-200 text-xs flex items-center gap-2">
                  <AlertTriangle className="w-4 h-4 shrink-0" />
                  <span><strong>[{a.severity}] {a.code}:</strong> {a.message}</span>
                </div>
              ))}
            </div>
          )}

          <div className="grid grid-cols-2 sm:grid-cols-4 gap-4 text-xs">
            <div className="glass-card p-4">
              <p className="text-slate-400">Database Status</p>
              <p className="font-mono text-white text-base mt-1">{monitoring.databaseStatus}</p>
            </div>
            <div className="glass-card p-4">
              <p className="text-slate-400">API 5xx Errors</p>
              <p className="font-mono text-rose-300 text-base mt-1">{monitoring.metrics?.server5xxCount || 0}</p>
            </div>
            <div className="glass-card p-4">
              <p className="text-slate-400">AI Failures</p>
              <p className="font-mono text-amber-300 text-base mt-1">{monitoring.metrics?.aiFailureCount || 0}</p>
            </div>
            <div className="glass-card p-4">
              <p className="text-slate-400">Map Tile Errors</p>
              <p className="font-mono text-cyan-300 text-base mt-1">{monitoring.metrics?.mapTileFailureCount || 0}</p>
            </div>
          </div>
        </div>
      )}

      {tab === 'data' && (
        <div className="grid grid-cols-1 md:grid-cols-3 gap-6 text-xs">
          <div className="glass-card p-6 space-y-3">
            <h2 className="font-display text-base font-semibold text-white">Anonymized Data Export</h2>
            <p className="text-slate-400">Exports pilot incidents and reports with citizen emails and raw evidence filenames stripped.</p>
            <button
              type="button"
              onClick={handleExportCityData}
              className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-cyan-400 text-navy-950 font-semibold"
            >
              <Download className="w-4 h-4" /> Export City JSON
            </button>
          </div>

          <form onSubmit={handleRetentionSave} className="glass-card p-6 space-y-3">
            <h2 className="font-display text-base font-semibold text-white">Data Retention Policy</h2>
            <input
              type="number"
              min={30}
              max={3650}
              value={retentionDays}
              onChange={(e) => setRetentionDays(e.target.value)}
              className="input-field text-xs"
            />
            <button type="submit" className="px-4 py-2 rounded-xl bg-navy-800 border border-slate-700 text-cyan-200 font-medium">
              Update Retention Days
            </button>
          </form>

          <form onSubmit={handleBackupVerify} className="glass-card p-6 space-y-3">
            <h2 className="font-display text-base font-semibold text-white">Backup Verification Log</h2>
            <input
              type="text"
              value={backupRef}
              onChange={(e) => setBackupRef(e.target.value)}
              placeholder="Supabase Snapshot ID / Verification ref"
              className="input-field text-xs"
            />
            <button type="submit" className="px-4 py-2 rounded-xl bg-navy-800 border border-slate-700 text-teal-200 font-medium">
              Record Backup Verification
            </button>
          </form>
        </div>
      )}
    </div>
  );
}
