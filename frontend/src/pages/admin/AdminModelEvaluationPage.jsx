import { useEffect, useState } from 'react';
import { Cpu, Download, RotateCcw } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import {
  fetchModelEvaluation,
  fetchModelVersionStatus,
  updateModelVersion,
} from '../../services/intelligenceService';
import LoadingSkeleton from '../../components/LoadingSkeleton';
import ErrorState from '../../components/ErrorState';

export default function AdminModelEvaluationPage() {
  const { user } = useAuth();
  const activeCityId =
    localStorage.getItem('groundtruth_city_id') || user?.cityId || 'hyd-in';
  const canChangeModel = user?.role === 'CITY_ADMIN' || user?.role === 'PLATFORM_ADMIN';

  const [evalData, setEvalData] = useState(null);
  const [modelMeta, setModelMeta] = useState(null);
  const [rollbackNotice, setRollbackNotice] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const loadData = async () => {
    setLoading(true);
    setError('');
    try {
      const [res, verRes] = await Promise.all([
        fetchModelEvaluation({ cityId: activeCityId }),
        fetchModelVersionStatus().catch(() => ({ data: null })),
      ]);
      setEvalData(res?.data || null);
      setModelMeta(verRes?.data || null);
    } catch (err) {
      setError(err?.response?.data?.message || 'Unable to load AI model evaluation.');
    } finally {
      setLoading(false);
    }
  };

  const handleModelRollback = async (targetModel) => {
    setError('');
    setRollbackNotice('');
    try {
      const res = await updateModelVersion({
        modelVersion: targetModel,
        reason: 'Operator evaluation rollback/switch',
      });
      setRollbackNotice(`Active model updated to ${res?.data?.activeModelVersion || targetModel}.`);
      loadData();
    } catch (err) {
      setError(err?.response?.data?.message || 'Unable to switch model version.');
    }
  };

  useEffect(() => {
    loadData();
  }, [activeCityId]);

  const exportEval = () => {
    const blob = new Blob([JSON.stringify(evalData || {}, null, 2)], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `groundtruth-${activeCityId}-model-evaluation.json`;
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl font-bold text-white flex items-center gap-2">
            <Cpu className="w-6 h-6 text-cyan-400" /> AI Model Evaluation ({activeCityId})
          </h1>
          <p className="text-sm text-slate-400 mt-1">
            Human-vs-AI reviewer agreement, override frequency, latency, estimated provider cost, and uncertainty rates from real AI runs.
          </p>
        </div>

        <button
          type="button"
          onClick={exportEval}
          className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-cyan-400 text-navy-950 text-xs font-semibold"
        >
          <Download className="w-4 h-4" /> Export Evaluation
        </button>
      </div>

      {error && <ErrorState message={error} onRetry={loadData} />}

      {loading ? (
        <LoadingSkeleton cards={4} />
      ) : (
        <div className="space-y-6">
          <div className="p-3.5 rounded-xl bg-amber-500/10 border border-amber-500/25 text-xs text-amber-200">
            <strong>Evaluation Guardrail:</strong>{' '}
            {evalData?.confidenceDisclaimer ||
              'AI confidence is an uncalibrated model score and is never presented as verified accuracy.'}{' '}
            • Human-Labelled Sample Size: <strong>{evalData?.humanLabelledSampleSize ?? 0}</strong> (min {evalData?.minimumRequiredSampleSize ?? 5} for Precision/Recall/F1) • Data Drift: <strong>{evalData?.dataDriftIndicator || 'INSUFFICIENT DATA'}</strong>.
          </div>

          {rollbackNotice && (
            <div className="p-3 rounded-xl bg-teal-500/10 border border-teal-500/30 text-teal-200 text-xs">
              {rollbackNotice}
            </div>
          )}

          {modelMeta && (
            <div className="glass-card p-5 space-y-3 text-xs">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <div>
                  <h2 className="font-display text-base font-semibold text-white">Model Version, Drift &amp; Rollback Control</h2>
                  <p className="text-slate-400">
                    Active Model: <strong className="font-mono text-cyan-300">{modelMeta.activeModelVersion}</strong> • Provider: <strong>{modelMeta.provider}</strong> • Confidence Distribution: Low ({evalData?.confidenceDistribution?.low ?? 0}), Med ({evalData?.confidenceDistribution?.medium ?? 0}), High ({evalData?.confidenceDistribution?.high ?? 0})
                  </p>
                </div>
                {canChangeModel && (
                  <div className="flex flex-wrap gap-2">
                    {(modelMeta.availableRollbackModels || []).map((m) => (
                      <button
                        key={m}
                        type="button"
                        onClick={() => handleModelRollback(m)}
                        className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg bg-navy-900 border border-slate-700 hover:border-cyan-400/50 text-slate-200"
                      >
                        <RotateCcw className="w-3 h-3" /> Switch / Rollback to {m}
                      </button>
                    ))}
                  </div>
                )}
              </div>
            </div>
          )}

          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-4 gap-4 text-xs">
            {[
              ['Total AI Analyses', evalData?.totalAnalyses ?? 0],
              ['Reviewer Agreement %', evalData?.reviewerAgreementPercentage ?? 'INSUFFICIENT DATA'],
              ['Reviewer Override %', evalData?.reviewerOverridePercentage ?? 'INSUFFICIENT DATA'],
              ['Duplicate Acceptance %', evalData?.duplicateAcceptancePercentage ?? 'INSUFFICIENT DATA'],
              ['Average Confidence', evalData?.averageConfidence ?? 'INSUFFICIENT DATA'],
              ['Average Latency (ms)', evalData?.averageLatencyMs ?? 'INSUFFICIENT DATA'],
              ['Uncertain Outputs', evalData?.uncertainAnalyses ?? 0],
              ['Est. Provider Cost ($)', evalData?.estimatedTotalCostUsd ?? 0],
            ].map(([label, val]) => (
              <div key={label} className="glass-card p-5">
                <p className="text-slate-400">{label}</p>
                <p className="font-display text-xl font-bold text-white mt-1">{String(val)}</p>
              </div>
            ))}
          </div>

          {evalData?.evidenceFusionEvaluation && (
            <div className="glass-card p-6 space-y-3 text-xs">
              <h2 className="font-display text-base font-semibold text-white">
                Evidence Fusion Evaluation (Human-Approved Only)
              </h2>
              <div className="grid grid-cols-2 sm:grid-cols-5 gap-3">
                {[
                  ['Total Suggestions', evalData.evidenceFusionEvaluation.totalSuggestions ?? 0],
                  ['Accepted (TP)', evalData.evidenceFusionEvaluation.acceptedTruePositives ?? 0],
                  ['Rejected (FP)', evalData.evidenceFusionEvaluation.rejectedFalsePositives ?? 0],
                  ['Reversed Merges', evalData.evidenceFusionEvaluation.reversedMerges ?? 0],
                  ['Auto-Merge Enabled', String(evalData.evidenceFusionEvaluation.autoMergeEnabled ?? false)],
                ].map(([label, val]) => (
                  <div key={label} className="p-3 rounded-xl bg-navy-900 border border-slate-800">
                    <p className="text-slate-400">{label}</p>
                    <p className="text-base font-bold text-white mt-0.5">{String(val)}</p>
                  </div>
                ))}
              </div>
            </div>
          )}

          <div className="glass-card p-6 space-y-3 text-xs">
            <h2 className="font-display text-base font-semibold text-white">
              Human-Labelled Precision, Recall &amp; F1 Matrix
            </h2>
            {!evalData?.classificationMetricsByCategory?.length ? (
              <p className="text-slate-400">
                INSUFFICIENT DATA — no human-verified AI pairs available yet for {activeCityId}.
              </p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-slate-300">
                  <thead className="text-slate-400 border-b border-slate-800">
                    <tr>
                      <th className="py-2 pr-4">Category</th>
                      <th className="py-2 pr-4">Support</th>
                      <th className="py-2 pr-4">Precision</th>
                      <th className="py-2 pr-4">Recall</th>
                      <th className="py-2">F1</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-800/70">
                    {evalData.classificationMetricsByCategory.map((row) => (
                      <tr key={row.category}>
                        <td className="py-2 pr-4 font-mono text-cyan-300">{row.category}</td>
                        <td className="py-2 pr-4">{row.support}</td>
                        <td className="py-2 pr-4">{String(row.precision)}</td>
                        <td className="py-2 pr-4">{String(row.recall)}</td>
                        <td className="py-2">{String(row.f1)}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>

          <div className="glass-card p-6 space-y-3 text-xs">
            <h2 className="font-display text-base font-semibold text-white">Category Performance Matrix</h2>
            {!evalData?.byCategory?.length ? (
              <p className="text-slate-400">INSUFFICIENT DATA — no AI classification runs recorded yet for {activeCityId}.</p>
            ) : (
              <div className="overflow-x-auto">
                <table className="w-full text-left text-slate-300">
                  <thead className="text-slate-400 border-b border-slate-800">
                    <tr>
                      <th className="py-2 pr-4">Category</th>
                      <th className="py-2 pr-4">Analyses</th>
                      <th className="py-2 pr-4">Avg Confidence</th>
                      <th className="py-2">Human Overrides</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-800/70">
                    {evalData.byCategory.map((row) => (
                      <tr key={row.category}>
                        <td className="py-2 pr-4 font-mono text-cyan-300">{row.category}</td>
                        <td className="py-2 pr-4">{row.count}</td>
                        <td className="py-2 pr-4">{row.avgConfidence}</td>
                        <td className="py-2">{row.overrideCount}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
