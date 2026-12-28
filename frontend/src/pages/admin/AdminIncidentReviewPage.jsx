import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import {
  ArrowLeft,
  CheckCircle2,
  GitMerge,
  Lock,
  RotateCcw,
  ScrollText,
  ShieldCheck,
  Upload,
  UserCheck,
} from 'lucide-react';
import {
  fetchIncidentById,
  overrideIncidentReview,
  reverseIncidentMerge,
  reviewDuplicateSuggestion,
  verifyIncident,
} from '../../services/incidentService';
import { analyzeReport } from '../../services/reportService';
import {
  assignIncidentDepartment,
  assignIncidentReviewer,
  uploadResolutionEvidence,
} from '../../services/adminService';
import { fetchReviewerDecisionSupport } from '../../services/intelligenceService';
import PriorityBadge from '../../components/PriorityBadge';
import EvidenceGallery from '../../components/EvidenceGallery';
import AIAnalysisPanel from '../../components/AIAnalysisPanel';
import StatusTimeline from '../../components/StatusTimeline';
import ReportUpload from '../../components/ReportUpload';
import ConfirmationDialog from '../../components/ConfirmationDialog';
import LoadingSkeleton from '../../components/LoadingSkeleton';
import EmptyState from '../../components/EmptyState';
import ErrorState from '../../components/ErrorState';

const AI_CATEGORIES = [
  'ROAD_DAMAGE',
  'GARBAGE',
  'WATER_LEAKAGE',
  'DRAINAGE',
  'STREETLIGHT',
  'OTHER',
  'UNCERTAIN',
];

const SEVERITIES = ['LOW', 'MEDIUM', 'HIGH', 'CRITICAL'];
const STATUSES = [
  'SUBMITTED',
  'UNDER_REVIEW',
  'CONFIRMED',
  'ASSIGNED',
  'IN_PROGRESS',
  'RESOLVED',
  'REJECTED',
];

export default function AdminIncidentReviewPage() {
  const { id } = useParams();
  const [incident, setIncident] = useState(null);
  const [decisionSupport, setDecisionSupport] = useState(null);
  const [statusInput, setStatusInput] = useState('UNDER_REVIEW');
  const [aiCategoryInput, setAiCategoryInput] = useState('ROAD_DAMAGE');
  const [severityInput, setSeverityInput] = useState('MEDIUM');
  const [priorityScoreInput, setPriorityScoreInput] = useState('');
  const [departmentInput, setDepartmentInput] = useState('');
  const [reviewerInput, setReviewerInput] = useState('');
  const [note, setNote] = useState('');
  const [internalNote, setInternalNote] = useState('');
  const [resolutionFile, setResolutionFile] = useState(null);
  const [resolutionNote, setResolutionNote] = useState('');
  const [loading, setLoading] = useState(true);
  const [analyzing, setAnalyzing] = useState(false);
  const [aiError, setAiError] = useState('');
  const [actionMsg, setActionMsg] = useState('');
  const [error, setError] = useState('');
  const [confirmState, setConfirmState] = useState({ open: false, type: null, payload: null });

  const loadIncident = async () => {
    setLoading(true);
    setError('');
    try {
      const [res, dsRes] = await Promise.all([
        fetchIncidentById(id),
        fetchReviewerDecisionSupport(id).catch(() => ({ data: null })),
      ]);
      const data = res?.data || res || null;
      setIncident(data);
      setDecisionSupport(dsRes?.data || null);
      if (data?.status) setStatusInput(data.status);
      if (data?.aiCategory) setAiCategoryInput(data.aiCategory);
      if (data?.priority) setSeverityInput(data.priority);
      if (typeof data?.priorityScore === 'number') setPriorityScoreInput(String(data.priorityScore));
      if (data?.departmentId) setDepartmentInput(data.departmentId);
      if (data?.assignedReviewerEmail) setReviewerInput(data.assignedReviewerEmail);
    } catch (err) {
      if (err?.response?.status === 404) {
        setIncident(null);
      } else {
        setError(err?.response?.data?.message || 'Unable to load incident for review.');
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadIncident();
  }, [id]);

  const handleRunAi = async () => {
    const primaryReportId = incident?.reportIds?.[0];
    if (!primaryReportId) return;
    setAnalyzing(true);
    setAiError('');
    try {
      await analyzeReport(primaryReportId);
      await loadIncident();
    } catch (err) {
      setAiError(err?.response?.data?.message || 'AI provider unavailable.');
    } finally {
      setAnalyzing(false);
    }
  };

  const handleAction = async () => {
    setActionMsg('');
    setError('');
    try {
      if (confirmState.type === 'VERIFY') {
        await verifyIncident(id, { verified: true, note });
        setActionMsg('Incident confirmed by human reviewer.');
      } else if (confirmState.type === 'OVERRIDE') {
        await overrideIncidentReview(id, {
          correctedCategory: aiCategoryInput,
          adjustedSeverity: severityInput,
          adjustedPriorityScore: priorityScoreInput ? Number(priorityScoreInput) : undefined,
          status: statusInput,
          notes: note,
          internalNote: internalNote.trim() || undefined,
        });
        setInternalNote('');
        setActionMsg('Reviewer assessment, status, and internal notes saved.');
      } else if (confirmState.type === 'ACCEPT_DUP' && confirmState.payload) {
        await reviewDuplicateSuggestion(id, confirmState.payload.id, {
          decision: 'ACCEPT',
          note: note || 'Confirmed duplicate by reviewer',
        });
        setActionMsg('Duplicate suggestion accepted and evidence fused.');
      } else if (confirmState.type === 'REJECT_DUP' && confirmState.payload) {
        await reviewDuplicateSuggestion(id, confirmState.payload.id, {
          decision: 'REJECT',
          note: note || 'Rejected duplicate suggestion',
        });
        setActionMsg('Duplicate suggestion rejected.');
      } else if (confirmState.type === 'REVERSE_MERGE' && confirmState.payload) {
        await reverseIncidentMerge(id, confirmState.payload.mergeId, {
          reason: note || 'Incorrect merge reversed by reviewer',
        });
        setActionMsg(`Merge ${confirmState.payload.mergeId} reversed and original incident restored.`);
      }
      await loadIncident();
    } catch (err) {
      setError(err?.response?.data?.message || 'Action could not be completed.');
    } finally {
      setConfirmState({ open: false, type: null, payload: null });
    }
  };

  const handleAssignDepartment = async (e) => {
    e.preventDefault();
    if (!departmentInput.trim()) return;
    setError('');
    try {
      await assignIncidentDepartment(id, { departmentId: departmentInput.trim() });
      setActionMsg('Department assigned.');
      await loadIncident();
    } catch (err) {
      setError(err?.response?.data?.message || 'Department assignment failed.');
    }
  };

  const handleAssignReviewer = async (e) => {
    e.preventDefault();
    if (!reviewerInput.trim()) return;
    setError('');
    try {
      await assignIncidentReviewer(id, reviewerInput.trim());
      setActionMsg('Reviewer assigned.');
      await loadIncident();
    } catch (err) {
      setError(err?.response?.data?.message || 'Reviewer assignment failed.');
    }
  };

  const handleResolutionUpload = async (e) => {
    e.preventDefault();
    if (!resolutionFile) return;
    setError('');
    try {
      const fd = new FormData();
      fd.append('photo', resolutionFile);
      if (resolutionNote.trim()) fd.append('note', resolutionNote.trim());
      await uploadResolutionEvidence(id, fd);
      setResolutionFile(null);
      setResolutionNote('');
      setActionMsg('Resolution evidence uploaded.');
      await loadIncident();
    } catch (err) {
      setError(err?.response?.data?.message || 'Resolution evidence upload failed.');
    }
  };

  if (loading) return <LoadingSkeleton lines={6} />;
  if (error && !incident) return <ErrorState message={error} onRetry={loadIncident} />;
  if (!incident) {
    return (
      <EmptyState
        title="Incident Not Found"
        description={`No incident record found for "${id}".`}
        action={
          <Link to="/admin/incidents" className="text-sm text-cyan-300">
            Back to Incident Queue
          </Link>
        }
      />
    );
  }

  return (
    <div className="space-y-6">
      <Link
        to="/admin/incidents"
        className="inline-flex items-center gap-1.5 text-xs font-medium text-cyan-300 hover:text-cyan-200"
      >
        <ArrowLeft className="w-3.5 h-3.5" /> Back to Queue
      </Link>

      {error && <ErrorState message={error} />}
      {actionMsg && (
        <div className="p-3.5 rounded-xl bg-teal-500/10 border border-teal-500/30 text-teal-200 text-xs flex items-center gap-2">
          <CheckCircle2 className="w-4 h-4 text-teal-400" />
          <span>{actionMsg}</span>
        </div>
      )}

      <div className="glass-card p-6 flex flex-wrap items-center justify-between gap-4">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <span className="text-xs font-mono text-cyan-300">{incident.incidentCode || id}</span>
            <span className="px-2 py-0.5 rounded-full text-[11px] font-mono bg-navy-900 border border-slate-700 text-slate-200">
              {incident.status}
            </span>
            {incident.verified && (
              <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] bg-teal-500/15 text-teal-300 border border-teal-400/30">
                <ShieldCheck className="w-3 h-3" /> Confirmed by {incident.verifiedBy}
              </span>
            )}
          </div>
          <h1 className="font-display text-2xl font-bold text-white mt-1">
            {incident.title || incident.category}
          </h1>
        </div>
        <div className="flex items-center gap-3">
          <PriorityBadge priority={incident.priority || 'MEDIUM'} />
          <button
            type="button"
            onClick={() => setConfirmState({ open: true, type: 'VERIFY', payload: null })}
            className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl bg-teal-500/20 hover:bg-teal-500/30 border border-teal-400/35 text-teal-200 text-xs font-semibold transition"
          >
            <ShieldCheck className="w-4 h-4" /> Confirm Incident
          </button>
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <div className="lg:col-span-7 space-y-6">
          <div className="glass-card p-6 space-y-4">
            <h2 className="font-display text-lg font-semibold text-white">
              Evidence Review ({incident.reportCount || 1} Linked Report(s))
            </h2>
            <EvidenceGallery items={incident.evidence || []} />
          </div>

          {decisionSupport && (
            <div className="glass-card p-6 space-y-3 text-xs border border-cyan-500/20">
              <div className="flex items-center justify-between gap-2">
                <h2 className="font-display text-base font-semibold text-white">
                  AI-Assisted Decision Support (Advisory Only)
                </h2>
                <span className="px-2.5 py-0.5 rounded-full bg-cyan-500/15 text-cyan-200 border border-cyan-400/25 font-mono">
                  {decisionSupport.suggestedInvestigationPriority}
                </span>
              </div>
              <p className="text-amber-200/90">{decisionSupport.advisoryDisclaimer}</p>
              <p className="text-slate-300">
                Context: <strong>{decisionSupport.emergingIssueSummary}</strong> • Pending duplicates:{' '}
                <strong>{decisionSupport.potentialDuplicateClusterCount}</strong> • Same-category open in city:{' '}
                <strong>{decisionSupport.historicalIssueContext?.sameCategoryOpenInCity ?? 0}</strong>
              </p>
              <div className="space-y-2">
                {(decisionSupport.suggestedNextActions || []).map((act, idx) => (
                  <div key={idx} className="p-2.5 rounded-lg bg-navy-900 border border-slate-800 space-y-1">
                    <p className="text-white font-medium">{act.action}</p>
                    <p className="text-slate-400">Evidence: {act.supportingEvidence}</p>
                    <p className="text-amber-300/90">Uncertainty: {act.uncertainty}</p>
                  </div>
                ))}
              </div>
            </div>
          )}

          <form onSubmit={handleResolutionUpload} className="glass-card p-6 space-y-4">
            <h2 className="font-display text-base font-semibold text-white flex items-center gap-2">
              <Upload className="w-4 h-4 text-teal-400" /> Upload Resolution Evidence
            </h2>
            <ReportUpload file={resolutionFile} onFileChange={setResolutionFile} />
            <input
              type="text"
              value={resolutionNote}
              onChange={(e) => setResolutionNote(e.target.value)}
              placeholder="Resolution inspection note..."
              className="input-field"
            />
            <button
              type="submit"
              disabled={!resolutionFile}
              className="px-4 py-2 rounded-xl bg-teal-400 hover:bg-teal-300 text-navy-950 text-xs font-semibold disabled:opacity-50"
            >
              Attach Resolution Photo
            </button>
          </form>

          {incident.fusionHistory?.length > 0 && (
            <div className="glass-card p-6 space-y-3">
              <h2 className="font-display text-base font-semibold text-white flex items-center gap-2">
                <GitMerge className="w-4 h-4 text-cyan-400" /> Evidence Fusion History
              </h2>
              <div className="space-y-2.5 text-xs">
                {incident.fusionHistory.map((f) => (
                  <div
                    key={f.mergeId}
                    className="p-3.5 rounded-xl bg-navy-900 border border-slate-800 flex flex-wrap items-center justify-between gap-2"
                  >
                    <div>
                      <p className="font-mono text-cyan-300">
                        {f.mergeId} • Source: {f.sourceIncidentCode || f.sourceIncidentId}
                      </p>
                      <p className="text-slate-400 mt-0.5">
                        Merged by {f.mergedBy} • Reports: {f.movedReportIds?.length || 0}
                      </p>
                    </div>
                    {f.reversed ? (
                      <span className="px-2.5 py-1 rounded-full bg-amber-500/15 text-amber-300 border border-amber-400/25">
                        Reversed
                      </span>
                    ) : (
                      <button
                        type="button"
                        onClick={() =>
                          setConfirmState({ open: true, type: 'REVERSE_MERGE', payload: f })
                        }
                        className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg bg-rose-500/15 hover:bg-rose-500/25 border border-rose-500/30 text-rose-200 font-medium"
                      >
                        <RotateCcw className="w-3.5 h-3.5" /> Reverse Merge
                      </button>
                    )}
                  </div>
                ))}
              </div>
            </div>
          )}

          <div className="glass-card p-6 space-y-4">
            <h2 className="font-display text-lg font-semibold text-white">
              Status History &amp; Audit Trail
            </h2>
            <StatusTimeline updates={incident.updates || []} />

            {incident.internalNotes?.length > 0 && (
              <div className="pt-4 border-t border-slate-800 space-y-2">
                <p className="text-xs font-semibold uppercase tracking-wider text-amber-300 flex items-center gap-1.5">
                  <Lock className="w-3.5 h-3.5" /> Authority-Only Internal Notes
                </p>
                <div className="space-y-1.5 text-xs">
                  {incident.internalNotes.map((n, idx) => (
                    <div key={idx} className="p-2.5 rounded-lg bg-amber-500/5 border border-amber-500/20 text-amber-100">
                      {n}
                    </div>
                  ))}
                </div>
              </div>
            )}

            {incident.auditLogs?.length > 0 && (
              <div className="pt-4 border-t border-slate-800 space-y-2">
                <p className="text-xs font-semibold uppercase tracking-wider text-slate-400 flex items-center gap-1.5">
                  <ScrollText className="w-3.5 h-3.5 text-teal-400" /> Audit Trail
                </p>
                <div className="space-y-1.5 text-xs">
                  {incident.auditLogs.map((log) => (
                    <div
                      key={log.id}
                      className="p-2.5 rounded-lg bg-navy-900/70 border border-slate-800 flex items-center justify-between gap-2"
                    >
                      <span className="font-mono text-cyan-300">{log.action}</span>
                      <span className="text-slate-400">{log.actorEmail}</span>
                    </div>
                  ))}
                </div>
              </div>
            )}
          </div>
        </div>

        <div className="lg:col-span-5 space-y-6">
          <AIAnalysisPanel
            analysis={incident.aiAnalysis}
            priorityBreakdown={incident.priorityBreakdown}
            duplicates={incident.duplicateSuggestions || []}
            analyzing={analyzing}
            aiError={aiError}
            onRetryAnalyze={incident?.reportIds?.length ? handleRunAi : undefined}
            onAcceptDuplicate={(dup) =>
              setConfirmState({ open: true, type: 'ACCEPT_DUP', payload: dup })
            }
            onRejectDuplicate={(dup) =>
              setConfirmState({ open: true, type: 'REJECT_DUP', payload: dup })
            }
          />

          <div className="glass-card p-6 space-y-4">
            <h2 className="font-display text-base font-semibold text-white">
              Reviewer Decision &amp; Status Workflow
            </h2>

            <div className="space-y-3">
              <div className="space-y-1">
                <label className="text-xs text-slate-400">Correct AI Classification</label>
                <select
                  value={aiCategoryInput}
                  onChange={(e) => setAiCategoryInput(e.target.value)}
                  className="input-field"
                >
                  {AI_CATEGORIES.map((c) => (
                    <option key={c} value={c}>{c}</option>
                  ))}
                </select>
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div className="space-y-1">
                  <label className="text-xs text-slate-400">Adjust Severity</label>
                  <select
                    value={severityInput}
                    onChange={(e) => setSeverityInput(e.target.value)}
                    className="input-field"
                  >
                    {SEVERITIES.map((s) => (
                      <option key={s} value={s}>{s}</option>
                    ))}
                  </select>
                </div>
                <div className="space-y-1">
                  <label className="text-xs text-slate-400">Priority Score (0-100)</label>
                  <input
                    type="number"
                    min="0"
                    max="100"
                    step="0.5"
                    value={priorityScoreInput}
                    onChange={(e) => setPriorityScoreInput(e.target.value)}
                    className="input-field"
                  />
                </div>
              </div>

              <div className="space-y-1">
                <label className="text-xs text-slate-400">Incident Status</label>
                <select
                  value={statusInput}
                  onChange={(e) => setStatusInput(e.target.value)}
                  className="input-field"
                >
                  {STATUSES.map((st) => (
                    <option key={st} value={st}>{st}</option>
                  ))}
                </select>
              </div>

              <textarea
                rows={2}
                value={note}
                onChange={(e) => setNote(e.target.value)}
                placeholder="Public status timeline note..."
                className="input-field"
              />

              <textarea
                rows={2}
                value={internalNote}
                onChange={(e) => setInternalNote(e.target.value)}
                placeholder="Internal reviewer-only note (hidden from citizens)..."
                className="input-field"
              />

              <button
                type="button"
                onClick={() => setConfirmState({ open: true, type: 'OVERRIDE', payload: null })}
                className="w-full py-2.5 rounded-xl bg-cyan-400 hover:bg-cyan-300 text-navy-950 font-semibold text-xs transition"
              >
                Save Reviewer Assessment
              </button>
            </div>

            <form onSubmit={handleAssignReviewer} className="pt-4 border-t border-slate-800 space-y-2">
              <label className="text-xs font-medium text-slate-300 flex items-center gap-1.5">
                <UserCheck className="w-3.5 h-3.5 text-cyan-400" /> Assign Reviewer
              </label>
              <div className="flex gap-2">
                <input
                  type="text"
                  value={reviewerInput}
                  onChange={(e) => setReviewerInput(e.target.value)}
                  placeholder="reviewer@city.org"
                  className="input-field"
                />
                <button
                  type="submit"
                  className="px-4 py-2 rounded-xl bg-navy-900 border border-cyan-400/30 text-cyan-200 text-xs font-medium shrink-0"
                >
                  Assign
                </button>
              </div>
            </form>

            <form onSubmit={handleAssignDepartment} className="pt-3 border-t border-slate-800 space-y-2">
              <label className="text-xs font-medium text-slate-300">
                Assign Department
              </label>
              <div className="flex gap-2">
                <input
                  type="text"
                  value={departmentInput}
                  onChange={(e) => setDepartmentInput(e.target.value)}
                  placeholder="Department code or name"
                  className="input-field"
                />
                <button
                  type="submit"
                  className="px-4 py-2 rounded-xl bg-navy-900 border border-cyan-400/30 text-cyan-200 text-xs font-medium shrink-0"
                >
                  Assign
                </button>
              </div>
            </form>
          </div>
        </div>
      </div>

      <ConfirmationDialog
        open={confirmState.open}
        destructive={confirmState.type === 'REVERSE_MERGE'}
        title={
          confirmState.type === 'ACCEPT_DUP'
            ? 'Confirm Evidence Fusion Merge'
            : confirmState.type === 'REJECT_DUP'
              ? 'Reject Duplicate Suggestion'
              : confirmState.type === 'REVERSE_MERGE'
                ? 'Reverse Evidence Fusion Merge'
                : confirmState.type === 'VERIFY'
                  ? 'Confirm Civic Incident'
                  : 'Save Reviewer Assessment'
        }
        message={
          confirmState.type === 'ACCEPT_DUP'
            ? `Consolidate ${confirmState.payload?.candidateIncidentCode || ''} into this incident? All original citizen reports, images, and contributor histories remain preserved.`
            : confirmState.type === 'REVERSE_MERGE'
              ? `Restore reports from merge ${confirmState.payload?.mergeId || ''} back to their original incident?`
              : 'This reviewer action will be recorded in the permanent audit log.'
        }
        onConfirm={handleAction}
        onCancel={() => setConfirmState({ open: false, type: null, payload: null })}
      />
    </div>
  );
}
