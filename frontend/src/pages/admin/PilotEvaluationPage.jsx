import { useEffect, useState } from 'react';
import {
  Activity,
  AlertTriangle,
  Award,
  CheckCircle2,
  ClipboardCheck,
  Cpu,
  Download,
  Filter,
  GitMerge,
  Info,
  ShieldCheck,
  Users,
} from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import {
  exportPilotEvaluationSummary,
  fetchPilotEvaluationSummary,
} from '../../services/pilotService';
import { fetchCityWards } from '../../services/adminService';
import DataChart from '../../components/DataChart';
import LoadingSkeleton from '../../components/LoadingSkeleton';
import ErrorState from '../../components/ErrorState';

const CATEGORIES = [
  '',
  'POTHOLE_ROAD',
  'GARBAGE',
  'WATER_LEAKAGE',
  'BLOCKED_DRAINAGE',
  'BROKEN_STREETLIGHT',
  'OTHER_INFRASTRUCTURE',
];

const STATUSES = [
  '',
  'SUBMITTED',
  'UNDER_REVIEW',
  'CONFIRMED',
  'ASSIGNED',
  'IN_PROGRESS',
  'RESOLVED',
  'REJECTED',
];

export default function PilotEvaluationPage() {
  const { user } = useAuth();
  const activeCityId =
    localStorage.getItem('groundtruth_city_id') || user?.cityId || 'hyd-in';

  const [wards, setWards] = useState([]);
  const [filters, setFilters] = useState({
    fromDate: '',
    toDate: '',
    category: '',
    wardId: '',
    status: '',
  });
  const [summary, setSummary] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const buildParams = () => ({
    cityId: activeCityId,
    fromDate: filters.fromDate ? `${filters.fromDate}T00:00:00Z` : undefined,
    toDate: filters.toDate ? `${filters.toDate}T23:59:59Z` : undefined,
    category: filters.category || undefined,
    wardId: filters.wardId || undefined,
    status: filters.status || undefined,
  });

  const loadEvaluation = async () => {
    setLoading(true);
    setError('');
    try {
      const [sumRes, wardRes] = await Promise.all([
        fetchPilotEvaluationSummary(buildParams()),
        fetchCityWards(activeCityId).catch(() => ({ data: [] })),
      ]);
      setSummary(sumRes?.data || null);
      setWards(Array.isArray(wardRes?.data) ? wardRes.data : []);
    } catch (err) {
      setError(err?.response?.data?.message || 'Unable to load pilot evaluation metrics.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadEvaluation();
  }, [activeCityId]);

  const handleExport = async () => {
    try {
      const res = await exportPilotEvaluationSummary(buildParams());
      const payload = res?.data || summary || {};
      const blob = new Blob([JSON.stringify(payload, null, 2)], { type: 'application/json' });
      const url = URL.createObjectURL(blob);
      const a = document.createElement('a');
      a.href = url;
      a.download = `groundtruth-${activeCityId}-phase16-pilot-evaluation.json`;
      a.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      setError(err?.response?.data?.message || 'Export failed.');
    }
  };

  const overview = summary?.pilotOverview || {};
  const quality = summary?.reportQuality || {};
  const ai = summary?.aiEvaluation || {};
  const fusion = summary?.evidenceFusionEvaluation || {};
  const reviewers = summary?.reviewerOperations || {};
  const impact = summary?.civicImpact || {};
  const hygiene = summary?.dataHygiene || {};
  const defs = summary?.metricDefinitions || {};

  const categoryChartData = (overview.reportsByCategory || []).map((c) => ({
    name: c.category,
    count: c.count,
  }));
  const wardChartData = (overview.reportsByWard || []).map((w) => ({
    name: w.ward,
    count: w.count,
  }));

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl font-bold text-white flex items-center gap-2">
            <Award className="w-6 h-6 text-cyan-400" /> Pilot Evaluation &amp; Civic Impact ({activeCityId})
          </h1>
          <p className="text-sm text-slate-400 mt-1">
            Phase 16 genuine-data evaluation for report quality, AI accuracy gating, Evidence Fusion, reviewer queue capacity, and verified impact.
          </p>
        </div>

        <button
          type="button"
          onClick={handleExport}
          className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-cyan-400 hover:bg-cyan-300 text-navy-950 text-xs font-semibold"
        >
          <Download className="w-4 h-4" /> Export Anonymized Evaluation
        </button>
      </div>

      {/* Filters */}
      <form
        onSubmit={(e) => {
          e.preventDefault();
          loadEvaluation();
        }}
        className="glass-card p-4 grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-6 gap-3 items-end text-xs"
      >
        <div>
          <label className="text-slate-400 block mb-1">From Date</label>
          <input
            type="date"
            value={filters.fromDate}
            onChange={(e) => setFilters((p) => ({ ...p, fromDate: e.target.value }))}
            className="input-field text-xs"
          />
        </div>
        <div>
          <label className="text-slate-400 block mb-1">To Date</label>
          <input
            type="date"
            value={filters.toDate}
            onChange={(e) => setFilters((p) => ({ ...p, toDate: e.target.value }))}
            className="input-field text-xs"
          />
        </div>
        <div>
          <label className="text-slate-400 block mb-1">Category</label>
          <select
            value={filters.category}
            onChange={(e) => setFilters((p) => ({ ...p, category: e.target.value }))}
            className="input-field text-xs"
          >
            <option value="">All Categories</option>
            {CATEGORIES.filter(Boolean).map((c) => (
              <option key={c} value={c}>{c}</option>
            ))}
          </select>
        </div>
        <div>
          <label className="text-slate-400 block mb-1">Verified Ward</label>
          <select
            value={filters.wardId}
            onChange={(e) => setFilters((p) => ({ ...p, wardId: e.target.value }))}
            className="input-field text-xs"
          >
            <option value="">All Wards</option>
            {wards.map((w) => (
              <option key={w.id || w.code} value={w.id || w.code}>
                {w.name || w.code}
              </option>
            ))}
          </select>
        </div>
        <div>
          <label className="text-slate-400 block mb-1">Status</label>
          <select
            value={filters.status}
            onChange={(e) => setFilters((p) => ({ ...p, status: e.target.value }))}
            className="input-field text-xs"
          >
            <option value="">All Statuses</option>
            {STATUSES.filter(Boolean).map((s) => (
              <option key={s} value={s}>{s}</option>
            ))}
          </select>
        </div>
        <div className="flex gap-2">
          <button
            type="submit"
            className="flex-1 inline-flex items-center justify-center gap-1.5 px-3 py-2 rounded-xl bg-teal-500/20 border border-teal-400/40 text-teal-200 font-semibold"
          >
            <Filter className="w-3.5 h-3.5" /> Apply
          </button>
          <button
            type="button"
            onClick={() => setFilters({ fromDate: '', toDate: '', category: '', wardId: '', status: '' })}
            className="px-3 py-2 rounded-xl bg-navy-900 border border-slate-700 text-slate-300"
          >
            Reset
          </button>
        </div>
      </form>

      {/* Independence & Period Disclosure */}
      <div className="p-4 rounded-xl bg-amber-500/10 border border-amber-500/30 text-xs text-amber-200 flex items-start gap-2.5">
        <AlertTriangle className="w-4 h-4 text-amber-300 shrink-0 mt-0.5" />
        <div className="space-y-1">
          <p>
            <strong>Platform Review vs Official Municipal Action:</strong>{' '}
            {summary?.independenceDisclaimer ||
              'GroundTruth AI evaluates independent citizen evidence and human reviewer decisions only. No GHMC or external municipal integration is claimed.'}
          </p>
          <p className="text-amber-200/80">
            Period: {summary?.reportingPeriod?.fromDate || 'ALL_TIME'} to {summary?.reportingPeriod?.toDate || 'PRESENT'} • Clean Reports Sample: {quality.sampleSizeReports ?? 0} • Canonical Incidents: {quality.sampleSizeIncidents ?? 0}
          </p>
        </div>
      </div>

      {error && <ErrorState message={error} onRetry={loadEvaluation} />}

      {loading ? (
        <LoadingSkeleton cards={6} />
      ) : (
        <div className="space-y-6">
          {/* Section 1: Pilot Measurement KPIs */}
          <section className="space-y-3">
            <h2 className="font-display text-base font-semibold text-white flex items-center gap-2">
              <Activity className="w-4 h-4 text-cyan-400" /> Pilot Measurement Overview
            </h2>
            <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-4 text-xs">
              {[
                ['Total Reports Submitted', overview.totalReportsSubmitted ?? 0],
                ['Reports Awaiting Review', overview.reportsAwaitingReview ?? 0],
                ['Reports Reviewed', overview.reportsReviewed ?? 0],
                ['Duplicate Suggestions', overview.potentialDuplicateSuggestions ?? 0],
                ['Confirmed Duplicates', overview.humanConfirmedDuplicates ?? 0],
                ['Avg Hours to First Review', overview.averageHoursToFirstReview ?? 'NOT ENOUGH DATA'],
                ['Evidence-Backed Res Rate %', overview.evidenceBackedResolutionRate ?? 'NOT ENOUGH DATA'],
                ['Evidence-Backed Resolved', overview.evidenceBackedResolvedCount ?? 0],
                ['Resolved Without Proof', overview.resolvedIncidentsWithoutProofCount ?? 0],
                ['Verified Wards Configured', overview.verifiedWardsConfigured ?? 0],
              ].map(([label, val]) => (
                <div key={label} className="glass-card p-4">
                  <p className="text-slate-400">{label}</p>
                  <p className="font-display text-xl font-bold text-white mt-1">{String(val)}</p>
                </div>
              ))}
            </div>
          </section>

          {/* Category & Verified Ward Charts */}
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <DataChart
              title="Reports by Civic Issue Category"
              subtitle="Canonical deduplicated reports within active filters"
              data={categoryChartData}
              dataKey="count"
              nameKey="name"
            />
            <div className="glass-card p-5 space-y-3">
              <h3 className="font-display text-sm font-semibold text-white">Reports by Verified Ward</h3>
              <p className="text-xs text-slate-400">{overview.wardStatusNote}</p>
              {wardChartData.length === 0 ? (
                <p className="text-xs text-slate-400 pt-4">NOT ENOUGH DATA — no verified ward-tagged reports in current selection.</p>
              ) : (
                <DataChart
                  title="Verified Ward Distribution"
                  subtitle="Calculated strictly from verified Ward documents"
                  data={wardChartData}
                  dataKey="count"
                  nameKey="name"
                />
              )}
            </div>
          </div>

          {/* Section 2 & 7: Report Quality + Civic Impact */}
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <section className="glass-card p-6 space-y-4 text-xs">
              <h2 className="font-display text-base font-semibold text-white flex items-center gap-2">
                <ClipboardCheck className="w-4 h-4 text-teal-400" /> Report Quality Evaluation
              </h2>
              <div className="grid grid-cols-2 gap-3">
                {[
                  ['Valid Civic Report %', quality.validCivicReportPercentage ?? 'NOT ENOUGH DATA'],
                  ['Incomplete Report %', quality.incompleteReportPercentage ?? 'NOT ENOUGH DATA'],
                  ['Incorrect Category Signals', quality.incorrectCategorySuggestionsCount ?? 0],
                  ['Missing / Unusable Evidence', quality.missingOrUnusableEvidenceCount ?? 0],
                  ['Location Accuracy %', quality.locationAccuracyPercentage ?? 'NOT ENOUGH DATA'],
                  ['Incorrect Location Flags', quality.incorrectLocationFeedbackCount ?? 0],
                  ['Reviewer Correction Rate %', quality.reviewerCorrectionRate ?? 'NOT ENOUGH DATA'],
                  ['Duplicate Accuracy %', quality.duplicateSuggestionAccuracyPercentage ?? 'NOT ENOUGH DATA'],
                ].map(([label, val]) => (
                  <div key={label} className="p-3 rounded-xl bg-navy-900 border border-slate-800">
                    <p className="text-slate-400">{label}</p>
                    <p className="text-base font-bold text-white mt-0.5">{String(val)}</p>
                  </div>
                ))}
              </div>
            </section>

            <section className="glass-card p-6 space-y-4 text-xs">
              <h2 className="font-display text-base font-semibold text-white flex items-center gap-2">
                <CheckCircle2 className="w-4 h-4 text-cyan-400" /> Civic Impact Measurement
              </h2>
              <p className="text-slate-400">{impact.impactDisclaimer}</p>
              <div className="grid grid-cols-2 gap-3">
                {[
                  ['Reports Acknowledged', impact.reportsAcknowledged ?? 0],
                  ['Independently Confirmed', impact.incidentsIndependentlyConfirmed ?? 0],
                  ['Fixed (With Proof Evidence)', impact.incidentsWithDocumentedResolutionEvidence ?? 0],
                  ['Resolved Without Proof', impact.resolvedWithoutProofCount ?? 0],
                  ['Awaiting External Authority', impact.incidentsAwaitingExternalAuthorityAction ?? 0],
                  ['Citizen Satisfaction Avg', impact.averageCitizenSatisfactionRating ?? 'NOT ENOUGH DATA'],
                  ['Satisfaction Ratings (n)', impact.satisfactionRatingSampleSize ?? 0],
                  ['Moderated Feedback Count', `${impact.moderatedFeedbackCount ?? 0} / ${impact.totalCitizenFeedbackCount ?? 0}`],
                ].map(([label, val]) => (
                  <div key={label} className="p-3 rounded-xl bg-navy-900 border border-slate-800">
                    <p className="text-slate-400">{label}</p>
                    <p className="text-base font-bold text-white mt-0.5">{String(val)}</p>
                  </div>
                ))}
              </div>
            </section>
          </div>

          {/* Section 3: AI Performance Evaluation */}
          <section className="glass-card p-6 space-y-4 text-xs">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="font-display text-base font-semibold text-white flex items-center gap-2">
                <Cpu className="w-4 h-4 text-cyan-400" /> AI Performance Evaluation
              </h2>
              <span className="text-slate-400">
                Human-Labelled Sample Size: <strong className="text-white">{ai.humanLabelledSampleSize ?? 0}</strong> (min {ai.minimumRequiredSampleSize ?? 5})
              </span>
            </div>
            <p className="p-3 rounded-xl bg-navy-900 border border-slate-800 text-amber-200">
              {ai.confidenceDisclaimer} — {ai.sampleLimitationNote}
            </p>
            <div className="grid grid-cols-2 sm:grid-cols-5 gap-3">
              {[
                ['Total AI Runs', ai.totalAnalyses ?? 0],
                ['Completed', ai.completedAnalyses ?? 0],
                ['Uncertain Output', ai.uncertainAnalyses ?? 0],
                ['Avg Confidence (Model)', ai.averageModelConfidence ?? 'NOT ENOUGH DATA'],
                ['Citizen Error Flags', ai.citizenReportedAiErrors ?? 0],
              ].map(([label, val]) => (
                <div key={label} className="p-3 rounded-xl bg-navy-900 border border-slate-800">
                  <p className="text-slate-400">{label}</p>
                  <p className="text-base font-bold text-white mt-0.5">{String(val)}</p>
                </div>
              ))}
            </div>

            {!ai.classificationMetricsByCategory?.length ? (
              <p className="text-slate-400">
                NOT ENOUGH DATA — no human-verified AI classification pairs recorded yet in current filter window.
              </p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-slate-300">
                  <thead className="text-slate-400 border-b border-slate-800">
                    <tr>
                      <th className="py-2 pr-4">AI Category</th>
                      <th className="py-2 pr-4">Human Support</th>
                      <th className="py-2 pr-4">TP / FP / FN</th>
                      <th className="py-2 pr-4">Precision</th>
                      <th className="py-2 pr-4">Recall</th>
                      <th className="py-2">F1</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-800/70">
                    {ai.classificationMetricsByCategory.map((row) => (
                      <tr key={row.category}>
                        <td className="py-2 pr-4 font-mono text-cyan-300">{row.category}</td>
                        <td className="py-2 pr-4">{row.support}</td>
                        <td className="py-2 pr-4">{row.truePositives} / {row.falsePositives} / {row.falseNegatives}</td>
                        <td className="py-2 pr-4">{String(row.precision)}</td>
                        <td className="py-2 pr-4">{String(row.recall)}</td>
                        <td className="py-2">{String(row.f1)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>

          {/* Section 4 & 5: Evidence Fusion + Non-Ranking Reviewer Operations */}
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <section className="glass-card p-6 space-y-4 text-xs">
              <h2 className="font-display text-base font-semibold text-white flex items-center gap-2">
                <GitMerge className="w-4 h-4 text-teal-400" /> Evidence Fusion Evaluation
              </h2>
              <div className="grid grid-cols-2 gap-3">
                {[
                  ['Suggestions Evaluated', fusion.totalSuggestionsEvaluated ?? 0],
                  ['Confirmed Duplicates (TP)', fusion.humanConfirmedDuplicatesTruePositives ?? 0],
                  ['Rejected Suggestions (FP)', fusion.falsePositiveSuggestions ?? 0],
                  ['False Positive Rate %', fusion.falsePositiveRatePercentage ?? 'NOT ENOUGH DATA'],
                  ['Citizen Missed Dup Flags (FN)', fusion.falseNegativeDuplicateFlags ?? 0],
                  ['Reversed Merges', fusion.reversedMergesCount ?? 0],
                ].map(([label, val]) => (
                  <div key={label} className="p-3 rounded-xl bg-navy-900 border border-slate-800">
                    <p className="text-slate-400">{label}</p>
                    <p className="text-base font-bold text-white mt-0.5">{String(val)}</p>
                  </div>
                ))}
              </div>
              <p className="text-slate-400">
                Signals: Geo Distance, Category Similarity, Description Similarity, Image Similarity Provider ({fusion.signalsUsed?.imageSimilarityProvider || 'none'}). Automatic merging is permanently disabled; original reports remain preserved.
              </p>
            </section>

            <section className="glass-card p-6 space-y-4 text-xs">
              <h2 className="font-display text-base font-semibold text-white flex items-center gap-2">
                <Users className="w-4 h-4 text-cyan-400" /> Reviewer Queue Operations (Non-Ranking)
              </h2>
              <p className="text-slate-400">{reviewers.fairnessNotice}</p>
              <div className="grid grid-cols-2 gap-3">
                {[
                  ['Pending Review Queue', reviewers.totalPendingQueue ?? 0],
                  ['Avg Hours to First Review', reviewers.averageHoursToFirstReview ?? 'NOT ENOUGH DATA'],
                  ['Avg Completion Hours', reviewers.averageReviewCompletionHours ?? 'NOT ENOUGH DATA'],
                  ['Reviewer Correction Rate %', reviewers.reviewerCorrectionRate ?? 'NOT ENOUGH DATA'],
                  ['Reopened Incidents', reviewers.reopenedIncidentsCount ?? 0],
                  ['Resolution Evidence Updates', reviewers.evidenceBackedStatusUpdatesCount ?? 0],
                ].map(([label, val]) => (
                  <div key={label} className="p-3 rounded-xl bg-navy-900 border border-slate-800">
                    <p className="text-slate-400">{label}</p>
                    <p className="text-base font-bold text-white mt-0.5">{String(val)}</p>
                  </div>
                ))}
              </div>
            </section>
          </div>

          {/* Section 8: Data Hygiene & Metric Definitions */}
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6 text-xs">
            <section className="glass-card p-6 space-y-3">
              <h2 className="font-display text-base font-semibold text-white flex items-center gap-2">
                <ShieldCheck className="w-4 h-4 text-teal-400" /> Data Hygiene &amp; Privacy Enforcement
              </h2>
              <ul className="space-y-1.5 text-slate-300 list-disc pl-4">
                <li>Clean reports included: <strong>{hygiene.cleanReportsCounted ?? 0}</strong>; Canonical incidents: <strong>{hygiene.canonicalIncidentsCounted ?? 0}</strong></li>
                <li>Excluded merged duplicate shadows (anti-double-counting): <strong>{hygiene.excludedMergedShadowIncidents ?? 0}</strong></li>
                <li>Excluded deleted/invalid/anonymized reports: <strong>{hygiene.excludedInvalidOrAnonymizedReports ?? 0}</strong></li>
                <li>PII stripped &amp; city isolation enforced: <strong>{String(hygiene.piiExcluded ?? true)}</strong></li>
              </ul>
            </section>

            <section className="glass-card p-6 space-y-3">
              <h2 className="font-display text-base font-semibold text-white flex items-center gap-2">
                <Info className="w-4 h-4 text-cyan-400" /> Calculation Definitions
              </h2>
              <div className="space-y-1.5 text-slate-300 max-h-48 overflow-y-auto pr-1">
                {Object.entries(defs).map(([key, formula]) => (
                  <div key={key} className="p-2 rounded-lg bg-navy-900 border border-slate-800">
                    <span className="font-mono text-cyan-300">{key}: </span>
                    <span className="text-slate-400">{formula}</span>
                  </div>
                ))}
              </div>
            </section>
          </div>
        </div>
      )}
    </div>
  );
}
