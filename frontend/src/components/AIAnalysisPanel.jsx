import {
  AlertCircle,
  CheckCircle2,
  GitMerge,
  RefreshCw,
  SlidersHorizontal,
  Sparkles,
  XCircle,
} from 'lucide-react';
import PriorityBadge from './PriorityBadge';

export default function AIAnalysisPanel({
  analysis,
  priorityBreakdown,
  duplicates = [],
  analyzing = false,
  aiError = '',
  onRetryAnalyze,
  onAcceptDuplicate,
  onRejectDuplicate,
}) {
  const isUnavailable =
    Boolean(aiError) ||
    analysis?.status === 'UNAVAILABLE' ||
    analysis?.status === 'FAILED';

  const confidencePct =
    typeof analysis?.confidence === 'number'
      ? Math.round(analysis.confidence * 100)
      : null;

  return (
    <div className="glass-card p-6 space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div className="flex items-center gap-2">
          <Sparkles className="w-5 h-5 text-cyan-400" />
          <h3 className="font-display text-base font-semibold text-white">
            AI Evidence Intelligence
          </h3>
        </div>
        <div className="flex items-center gap-2">
          <span className="px-2.5 py-1 rounded-full text-[11px] font-medium bg-amber-500/10 text-amber-300 border border-amber-400/25">
            Advisory Only — Not Official Verification
          </span>
          {onRetryAnalyze && (
            <button
              type="button"
              onClick={onRetryAnalyze}
              disabled={analyzing}
              className="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-lg bg-cyan-500/15 hover:bg-cyan-500/25 border border-cyan-400/30 text-cyan-200 text-xs font-medium transition disabled:opacity-50"
            >
              <RefreshCw className={`w-3.5 h-3.5 ${analyzing ? 'animate-spin' : ''}`} />
              {analyzing ? 'Analyzing...' : 'Run / Retry AI'}
            </button>
          )}
        </div>
      </div>

      {analyzing && (
        <div className="p-4 rounded-xl bg-cyan-500/10 border border-cyan-400/25 text-xs text-cyan-200 flex items-center gap-2">
          <RefreshCw className="w-4 h-4 animate-spin" />
          <span>Running vision &amp; text analysis on submitted evidence...</span>
        </div>
      )}

      {isUnavailable && !analyzing && (
        <div className="p-4 rounded-xl bg-rose-500/10 border border-rose-500/30 text-xs text-rose-200 space-y-2">
          <div className="flex items-start gap-2">
            <AlertCircle className="w-4 h-4 text-rose-400 shrink-0 mt-0.5" />
            <div>
              <p className="font-semibold">AI Analysis Unavailable</p>
              <p className="text-rose-200/85 mt-0.5">
                {aiError || analysis?.errorMessage || 'Configured AI provider could not complete analysis.'}
              </p>
            </div>
          </div>
          {onRetryAnalyze && (
            <button
              type="button"
              onClick={onRetryAnalyze}
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-rose-500/20 hover:bg-rose-500/30 border border-rose-400/30 text-rose-100 font-medium"
            >
              <RefreshCw className="w-3.5 h-3.5" /> Retry Analysis
            </button>
          )}
        </div>
      )}

      {!analysis && !analyzing && !aiError && (
        <p className="text-sm text-slate-400">
          AI analysis has not been run for this submission yet. Trigger analysis or configure a vision AI provider in the backend environment.
        </p>
      )}

      {analysis && !isUnavailable && (
        <>
          <div className="grid grid-cols-1 sm:grid-cols-4 gap-3">
            <div className="p-3.5 rounded-xl bg-navy-900/80 border border-slate-800">
              <p className="text-xs text-slate-400">Civic Issue?</p>
              <p className="text-sm font-semibold text-white mt-1">
                {analysis.isCivicIssue || analysis.civicIssue ? 'Yes' : 'No / Unclear'}
              </p>
            </div>
            <div className="p-3.5 rounded-xl bg-navy-900/80 border border-slate-800">
              <p className="text-xs text-slate-400">Suggested Category</p>
              <p className="text-sm font-semibold text-cyan-300 mt-1 font-mono">
                {analysis.category || 'UNCERTAIN'}
              </p>
            </div>
            <div className="p-3.5 rounded-xl bg-navy-900/80 border border-slate-800">
              <p className="text-xs text-slate-400">Suggested Severity</p>
              <div className="mt-1">
                <PriorityBadge priority={analysis.severity || 'MEDIUM'} />
              </div>
            </div>
            <div className="p-3.5 rounded-xl bg-navy-900/80 border border-slate-800">
              <p className="text-xs text-slate-400">Confidence</p>
              <p className="text-sm font-semibold text-cyan-300 mt-1 font-mono">
                {confidencePct !== null ? `${confidencePct}%` : 'N/A'}
              </p>
              {confidencePct !== null && (
                <div className="w-full h-1.5 bg-navy-950 rounded-full mt-1.5 overflow-hidden">
                  <div
                    className="h-full bg-gradient-to-r from-cyan-400 to-teal-400"
                    style={{ width: `${confidencePct}%` }}
                  />
                </div>
              )}
            </div>
          </div>

          {analysis.description && (
            <div className="p-3.5 rounded-xl bg-navy-900/70 border border-slate-800 text-sm text-slate-200">
              <p className="text-xs uppercase tracking-wider text-slate-400 mb-1">
                AI Evidence Summary
              </p>
              {analysis.description}
            </div>
          )}

          {analysis.visibleEvidence?.length > 0 && (
            <div className="p-3.5 rounded-xl bg-navy-900/70 border border-slate-800 text-xs text-slate-300 space-y-1.5">
              <p className="font-semibold uppercase tracking-wider text-teal-300">
                Visible Evidence Observed
              </p>
              <ul className="list-disc list-inside space-y-0.5">
                {analysis.visibleEvidence.map((item, idx) => (
                  <li key={idx}>{item}</li>
                ))}
              </ul>
            </div>
          )}

          {analysis.uncertainties?.length > 0 && (
            <div className="p-3.5 rounded-xl bg-amber-500/5 border border-amber-500/20 text-xs text-amber-200 space-y-1">
              <p className="font-semibold flex items-center gap-1.5">
                <AlertCircle className="w-3.5 h-3.5" /> Stated Uncertainties
              </p>
              <ul className="list-disc list-inside space-y-0.5 text-amber-200/85">
                {analysis.uncertainties.map((u, idx) => (
                  <li key={idx}>{u}</li>
                ))}
              </ul>
            </div>
          )}

          {analysis.suggestedActions?.length > 0 && (
            <div className="p-3.5 rounded-xl bg-navy-900/70 border border-slate-800 text-xs text-slate-300 space-y-1">
              <p className="font-semibold uppercase tracking-wider text-slate-400">
                Suggested Inspection Actions
              </p>
              <ul className="list-disc list-inside space-y-0.5">
                {analysis.suggestedActions.map((act, idx) => (
                  <li key={idx}>{act}</li>
                ))}
              </ul>
            </div>
          )}
        </>
      )}

      {priorityBreakdown && (
        <div className="p-4 rounded-xl bg-navy-900/80 border border-cyan-500/20 space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span className="text-xs font-semibold uppercase tracking-wider text-cyan-300 flex items-center gap-1.5">
              <SlidersHorizontal className="w-3.5 h-3.5" />
              Priority Recommendation Score
            </span>
            <span className="text-sm font-mono font-bold text-white">
              {priorityBreakdown.score ?? '—'} / 100 ({priorityBreakdown.recommendedPriority || 'MEDIUM'})
            </span>
          </div>
          {priorityBreakdown.explanation && (
            <p className="text-xs text-slate-300 leading-relaxed">
              {priorityBreakdown.explanation}
            </p>
          )}
          {priorityBreakdown.disclaimer && (
            <p className="text-[11px] text-amber-300/90">{priorityBreakdown.disclaimer}</p>
          )}
        </div>
      )}

      {duplicates.length > 0 && (
        <div className="space-y-2.5">
          <p className="text-xs font-semibold uppercase tracking-wider text-slate-400 flex items-center gap-1.5">
            <GitMerge className="w-3.5 h-3.5 text-teal-400" />
            Potential Duplicate Suggestions ({duplicates.length})
          </p>
          <div className="space-y-2.5">
            {duplicates.map((dup) => (
              <div
                key={dup.id || dup.candidateIncidentId}
                className="p-3.5 rounded-xl bg-navy-900 border border-slate-800 space-y-2 text-xs"
              >
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <p className="font-semibold text-white">
                      {dup.candidateIncidentCode || dup.candidateIncidentId}
                      <span className="ml-2 px-2 py-0.5 rounded-full text-[10px] font-mono bg-navy-800 border border-slate-700 text-cyan-300">
                        {dup.status || 'PENDING'}
                      </span>
                    </p>
                    <p className="text-slate-400 mt-0.5">
                      Similarity: {Math.round((dup.similarityScore || 0) * 100)}% • Distance:{' '}
                      {typeof dup.distanceMeters === 'number'
                        ? `${Math.round(dup.distanceMeters)}m`
                        : 'N/A'}{' '}
                      • Matching Category: {dup.matchingCategory ? 'Yes' : 'No'}
                    </p>
                  </div>

                  {dup.status === 'PENDING' && (onAcceptDuplicate || onRejectDuplicate) && (
                    <div className="flex items-center gap-2">
                      {onAcceptDuplicate && (
                        <button
                          type="button"
                          onClick={() => onAcceptDuplicate(dup)}
                          className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg bg-teal-500/20 hover:bg-teal-500/30 border border-teal-400/35 text-teal-200 font-medium transition"
                        >
                          <CheckCircle2 className="w-3.5 h-3.5" /> Accept &amp; Merge
                        </button>
                      )}
                      {onRejectDuplicate && (
                        <button
                          type="button"
                          onClick={() => onRejectDuplicate(dup)}
                          className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg bg-rose-500/15 hover:bg-rose-500/25 border border-rose-500/30 text-rose-200 font-medium transition"
                        >
                          <XCircle className="w-3.5 h-3.5" /> Reject
                        </button>
                      )}
                    </div>
                  )}
                </div>

                {dup.similarityReasons?.length > 0 && (
                  <ul className="list-disc list-inside text-slate-300/90 space-y-0.5">
                    {dup.similarityReasons.map((reason, idx) => (
                      <li key={idx}>{reason}</li>
                    ))}
                  </ul>
                )}

                {dup.originalReportReferences?.length > 0 && (
                  <p className="text-[11px] font-mono text-slate-400">
                    Reports: {dup.originalReportReferences.join(', ')}
                  </p>
                )}
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}
