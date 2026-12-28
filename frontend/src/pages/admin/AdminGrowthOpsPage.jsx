import { useEffect, useState } from 'react';
import { BarChart3, Building2, CheckCircle2, Code2, HandHeart, Map, MessageSquareWarning } from 'lucide-react';
import { useAuth } from '../../context/AuthContext';
import {
  createAdminVolunteerTask,
  createDeveloperKey,
  createRoadmapItem,
  fetchAdminPartners,
  fetchAdminRoadmap,
  fetchAdminVolunteers,
  fetchDeveloperKeys,
  fetchFlaggedComments,
  fetchGrowthAnalytics,
  fetchSubscriptionPlans,
  fetchWebhooks,
  moderateFlaggedComment,
  registerWebhook,
  reviewPartnerApplication,
  revokeDeveloperKey,
  updateAdminVolunteerStatus,
} from '../../services/growthService';
import LoadingSkeleton from '../../components/LoadingSkeleton';
import ErrorState from '../../components/ErrorState';

const TABS = [
  ['partners', 'Partner Approvals', Building2],
  ['volunteers', 'Volunteers & Tasks', HandHeart],
  ['moderation', 'Comment Moderation', MessageSquareWarning],
  ['analytics', 'Product Analytics', BarChart3],
  ['developer', 'Plans & Developer API', Code2],
  ['roadmap', 'Roadmap & Releases', Map],
];

export default function AdminGrowthOpsPage() {
  const { user } = useAuth();
  const activeCityId =
    localStorage.getItem('groundtruth_city_id') || user?.cityId || 'hyd-in';

  const [tab, setTab] = useState('partners');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const [partners, setPartners] = useState([]);
  const [volunteers, setVolunteers] = useState([]);
  const [flagged, setFlagged] = useState([]);
  const [analytics, setAnalytics] = useState(null);
  const [plans, setPlans] = useState(null);
  const [keys, setKeys] = useState([]);
  const [webhooks, setWebhooks] = useState([]);
  const [roadmap, setRoadmap] = useState([]);
  const [newKeySecret, setNewKeySecret] = useState('');

  const [taskTitle, setTaskTitle] = useState('');
  const [keyLabel, setKeyLabel] = useState('');
  const [webhookUrl, setWebhookUrl] = useState('');
  const [roadForm, setRoadForm] = useState({ category: 'PLANNED', title: '', summary: '', targetVersion: '', releaseNotes: '' });

  const loadAll = async () => {
    setLoading(true);
    setError('');
    try {
      const [pRes, vRes, fRes, aRes, plRes, kRes, wRes, rRes] = await Promise.all([
        fetchAdminPartners(activeCityId).catch(() => ({ data: [] })),
        fetchAdminVolunteers(activeCityId).catch(() => ({ data: [] })),
        fetchFlaggedComments(activeCityId).catch(() => ({ data: [] })),
        fetchGrowthAnalytics(activeCityId).catch(() => ({ data: null })),
        fetchSubscriptionPlans().catch(() => ({ data: null })),
        fetchDeveloperKeys(activeCityId).catch(() => ({ data: [] })),
        fetchWebhooks(activeCityId).catch(() => ({ data: [] })),
        fetchAdminRoadmap().catch(() => ({ data: [] })),
      ]);
      setPartners(Array.isArray(pRes?.data) ? pRes.data : []);
      setVolunteers(Array.isArray(vRes?.data) ? vRes.data : []);
      setFlagged(Array.isArray(fRes?.data) ? fRes.data : []);
      setAnalytics(aRes?.data || null);
      setPlans(plRes?.data || null);
      setKeys(Array.isArray(kRes?.data) ? kRes.data : []);
      setWebhooks(Array.isArray(wRes?.data) ? wRes.data : []);
      setRoadmap(Array.isArray(rRes?.data) ? rRes.data : []);
    } catch (err) {
      setError(err?.response?.data?.message || 'Unable to load growth operations data.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadAll();
  }, [activeCityId]);

  if (loading) return <LoadingSkeleton cards={3} />;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="font-display text-2xl font-bold text-white">
          Growth, Partners &amp; Platform Operations ({activeCityId})
        </h1>
        <p className="text-sm text-slate-400 mt-1">
          Manage partner approvals, volunteer moderation, privacy-conscious product analytics, developer API access, and public roadmap.
        </p>
      </div>

      {error && <ErrorState message={error} onRetry={loadAll} />}
      {notice && (
        <div className="p-3 rounded-xl bg-teal-500/10 border border-teal-500/30 text-teal-200 text-xs flex items-center gap-2">
          <CheckCircle2 className="w-4 h-4 shrink-0" />
          <span>{notice}</span>
        </div>
      )}

      <div className="flex flex-wrap gap-2">
        {TABS.map(([id, label, Icon]) => (
          <button
            key={id}
            type="button"
            onClick={() => setTab(id)}
            className={`inline-flex items-center gap-2 px-3.5 py-2 rounded-xl text-xs font-medium border transition ${
              tab === id
                ? 'bg-cyan-500/20 border-cyan-400/40 text-cyan-200'
                : 'bg-navy-900 border-slate-800 text-slate-300 hover:text-white'
            }`}
          >
            <Icon className="w-3.5 h-3.5" />
            {label}
          </button>
        ))}
      </div>

      {tab === 'partners' && (
        <div className="glass-card p-6 space-y-3 text-xs">
          <h2 className="font-display text-base font-semibold text-white">Partner Applications &amp; Directory</h2>
          {partners.length === 0 ? (
            <p className="text-slate-400">No partner applications in {activeCityId}.</p>
          ) : (
            partners.map((p) => (
              <div key={p.id} className="p-3.5 rounded-xl bg-navy-900 border border-slate-800 flex flex-wrap items-center justify-between gap-3">
                <div>
                  <p className="font-semibold text-white">{p.name} ({p.partnerType})</p>
                  <p className="text-slate-400">Status: {p.approvalStatus} • Tier: {p.planTier}</p>
                </div>
                <div className="flex gap-2">
                  <button
                    type="button"
                    onClick={async () => {
                      await reviewPartnerApplication(p.id, { approvalStatus: 'APPROVED', planTier: 'ORGANIZATION' });
                      setNotice(`Approved partner ${p.name}.`);
                      await loadAll();
                    }}
                    className="px-3 py-1.5 rounded-lg bg-teal-500/20 border border-teal-400/30 text-teal-200"
                  >
                    Approve
                  </button>
                  <button
                    type="button"
                    onClick={async () => {
                      await reviewPartnerApplication(p.id, { approvalStatus: 'SUSPENDED' });
                      setNotice(`Suspended partner ${p.name}.`);
                      await loadAll();
                    }}
                    className="px-3 py-1.5 rounded-lg bg-rose-500/20 border border-rose-400/30 text-rose-200"
                  >
                    Suspend
                  </button>
                </div>
              </div>
            ))
          )}
        </div>
      )}

      {tab === 'volunteers' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6 text-xs">
          <form
            onSubmit={async (e) => {
              e.preventDefault();
              await createAdminVolunteerTask({ cityId: activeCityId, title: taskTitle, description: 'Optional ground observation verification' });
              setTaskTitle('');
              setNotice('Volunteer task published.');
            }}
            className="glass-card p-6 space-y-3"
          >
            <h2 className="font-display text-base font-semibold text-white">Create Volunteer Observation Task</h2>
            <input
              type="text"
              required
              value={taskTitle}
              onChange={(e) => setTaskTitle(e.target.value)}
              placeholder="Observation task title"
              className="input-field"
            />
            <button type="submit" className="px-4 py-2 rounded-xl bg-cyan-400 text-navy-950 font-semibold">
              Publish Task
            </button>
          </form>

          <div className="glass-card p-6 space-y-3">
            <h2 className="font-display text-base font-semibold text-white">Volunteers ({volunteers.length})</h2>
            {volunteers.map((v) => (
              <div key={v.id} className="p-3 rounded-xl bg-navy-900 border border-slate-800 flex justify-between items-center">
                <div>
                  <p className="font-mono text-cyan-300">{v.alias} • {v.status}</p>
                  <p className="text-slate-400">Contributions: {v.contributionsCount} • Reports: {v.misconductReportCount}</p>
                </div>
                <button
                  type="button"
                  onClick={async () => {
                    await updateAdminVolunteerStatus(v.id, {
                      status: v.status === 'ACTIVE' ? 'SUSPENDED' : 'ACTIVE',
                      reason: 'Admin moderation action',
                    });
                    await loadAll();
                  }}
                  className="px-2.5 py-1 rounded bg-navy-800 border border-slate-700 text-slate-200"
                >
                  {v.status === 'ACTIVE' ? 'Suspend' : 'Reinstate'}
                </button>
              </div>
            ))}
          </div>
        </div>
      )}

      {tab === 'moderation' && (
        <div className="glass-card p-6 space-y-3 text-xs">
          <h2 className="font-display text-base font-semibold text-white">Flagged Community Comments ({flagged.length})</h2>
          {flagged.length === 0 ? (
            <p className="text-slate-400">No flagged comments pending moderation.</p>
          ) : (
            flagged.map((c) => (
              <div key={c.id} className="p-3 rounded-xl bg-navy-900 border border-slate-800 flex justify-between gap-3">
                <div>
                  <p className="font-mono text-cyan-300">{c.authorDisplayLabel} • Flags: {c.spamReportCount}</p>
                  <p className="text-slate-200 mt-1">{c.content}</p>
                </div>
                <div className="flex gap-2 shrink-0">
                  <button
                    type="button"
                    onClick={async () => {
                      await moderateFlaggedComment(c.id, { moderationStatus: 'VISIBLE', note: 'Cleared' });
                      await loadAll();
                    }}
                    className="px-2.5 py-1 rounded bg-teal-500/20 text-teal-200"
                  >
                    Restore
                  </button>
                  <button
                    type="button"
                    onClick={async () => {
                      await moderateFlaggedComment(c.id, { moderationStatus: 'HIDDEN', note: 'Removed for violation' });
                      await loadAll();
                    }}
                    className="px-2.5 py-1 rounded bg-rose-500/20 text-rose-200"
                  >
                    Hide
                  </button>
                </div>
              </div>
            ))
          )}
        </div>
      )}

      {tab === 'analytics' && analytics && (
        <div className="space-y-4">
          <div className="p-3 rounded-xl bg-teal-500/10 border border-teal-500/25 text-teal-200 text-xs">
            {analytics.privacyNotice}
          </div>
          <div className="grid grid-cols-2 sm:grid-cols-4 gap-4 text-xs">
            {[
              ['Active Citizens', analytics.activeCitizens],
              ['New Registrations (30d)', analytics.newRegistrationsLast30Days],
              ['Returning Users', analytics.returningUsers],
              ['Submission Completion %', analytics.reportSubmissionCompletionRate],
              ['Report Quality %', analytics.reportQualityPercentage],
              ['AI Correction Rate %', analytics.aiCorrectionRate],
              ['Duplicate Acceptance %', analytics.duplicateAcceptanceRate],
              ['Active Reviewers', analytics.activeReviewersCount],
            ].map(([label, val]) => (
              <div key={label} className="glass-card p-4">
                <p className="text-slate-400">{label}</p>
                <p className="font-display text-xl font-bold text-white mt-1">{String(val)}</p>
              </div>
            ))}
          </div>
        </div>
      )}

      {tab === 'developer' && (
        <div className="space-y-6 text-xs">
          {plans && (
            <div className="glass-card p-5 space-y-3">
              <p className="font-semibold text-white">
                Subscription Plans (Payment Configured: {plans.paymentConfigured ? 'YES' : 'NO — Disabled'})
              </p>
              <p className="text-teal-300">{plans.citizenReportingPolicy}</p>
              <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
                {plans.plans?.map((p) => (
                  <div key={p.tier} className="p-3 rounded-xl bg-navy-900 border border-slate-800 space-y-1">
                    <p className="font-mono text-cyan-300 font-semibold">{p.tier}</p>
                    <p className="text-slate-400">Monthly Quota: {p.monthlyApiQuota}</p>
                    <p className="text-slate-300">{p.features}</p>
                  </div>
                ))}
              </div>
            </div>
          )}

          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
            <div className="glass-card p-6 space-y-3">
              <h2 className="font-display text-base font-semibold text-white">Developer API Keys</h2>
              <div className="flex gap-2">
                <input
                  type="text"
                  value={keyLabel}
                  onChange={(e) => setKeyLabel(e.target.value)}
                  placeholder="Key label"
                  className="input-field"
                />
                <button
                  type="button"
                  onClick={async () => {
                    const res = await createDeveloperKey({ cityId: activeCityId, label: keyLabel || 'city-reader' });
                    setNewKeySecret(res?.data?.secretOneTime || '');
                    setKeyLabel('');
                    await loadAll();
                  }}
                  className="px-3 py-2 rounded-xl bg-cyan-400 text-navy-950 font-semibold shrink-0"
                >
                  Generate Key
                </button>
              </div>
              {newKeySecret && (
                <div className="p-2.5 rounded-lg bg-amber-500/15 border border-amber-400/30 font-mono text-amber-200 break-all">
                  One-time secret: {newKeySecret}
                </div>
              )}
              {keys.map((k) => (
                <div key={k.id} className="p-2.5 rounded-lg bg-navy-900 border border-slate-800 flex justify-between">
                  <span className="font-mono">{k.keyPrefix}... ({k.label})</span>
                  {k.active && (
                    <button
                      type="button"
                      onClick={async () => {
                        await revokeDeveloperKey(k.id);
                        await loadAll();
                      }}
                      className="text-rose-300"
                    >
                      Revoke
                    </button>
                  )}
                </div>
              ))}
            </div>

            <div className="glass-card p-6 space-y-3">
              <h2 className="font-display text-base font-semibold text-white">Webhook Endpoints</h2>
              <div className="flex gap-2">
                <input
                  type="url"
                  value={webhookUrl}
                  onChange={(e) => setWebhookUrl(e.target.value)}
                  placeholder="https://example.org/groundtruth-webhook"
                  className="input-field"
                />
                <button
                  type="button"
                  onClick={async () => {
                    await registerWebhook({ cityId: activeCityId, targetUrl: webhookUrl, events: ['INCIDENT_VERIFIED'] });
                    setWebhookUrl('');
                    await loadAll();
                  }}
                  className="px-3 py-2 rounded-xl bg-navy-800 border border-slate-700 text-cyan-200 shrink-0"
                >
                  Register
                </button>
              </div>
              {webhooks.map((w) => (
                <div key={w.id} className="p-2.5 rounded-lg bg-navy-900 border border-slate-800 flex justify-between">
                  <span className="truncate">{w.targetUrl}</span>
                  <span className="font-mono text-amber-300">{w.status}</span>
                </div>
              ))}
            </div>
          </div>
        </div>
      )}

      {tab === 'roadmap' && (
        <div className="grid grid-cols-1 lg:grid-cols-2 gap-6 text-xs">
          <form
            onSubmit={async (e) => {
              e.preventDefault();
              await createRoadmapItem({ ...roadForm, publicVisible: true });
              setRoadForm({ category: 'PLANNED', title: '', summary: '', targetVersion: '', releaseNotes: '' });
              setNotice('Roadmap item published.');
              await loadAll();
            }}
            className="glass-card p-6 space-y-3"
          >
            <h2 className="font-display text-base font-semibold text-white">Add Roadmap / Release Entry</h2>
            <select
              value={roadForm.category}
              onChange={(e) => setRoadForm((p) => ({ ...p, category: e.target.value }))}
              className="input-field"
            >
              <option value="PLANNED">Planned Feature</option>
              <option value="IN_PROGRESS">In Progress</option>
              <option value="COMPLETED">Completed Improvement</option>
              <option value="BUG">Reported Bug</option>
              <option value="COMMUNITY_REQUEST">Community Request</option>
              <option value="RELEASE_NOTE">Release Note</option>
            </select>
            <input
              type="text"
              required
              value={roadForm.title}
              onChange={(e) => setRoadForm((p) => ({ ...p, title: e.target.value }))}
              placeholder="Title"
              className="input-field"
            />
            <input
              type="text"
              value={roadForm.targetVersion}
              onChange={(e) => setRoadForm((p) => ({ ...p, targetVersion: e.target.value }))}
              placeholder="Version (e.g., v1.2.0)"
              className="input-field"
            />
            <textarea
              rows={2}
              value={roadForm.summary}
              onChange={(e) => setRoadForm((p) => ({ ...p, summary: e.target.value }))}
              placeholder="Summary / release notes"
              className="input-field"
            />
            <button type="submit" className="px-4 py-2 rounded-xl bg-cyan-400 text-navy-950 font-semibold">
              Publish Item
            </button>
          </form>

          <div className="glass-card p-6 space-y-2.5">
            <h2 className="font-display text-base font-semibold text-white">Roadmap Items ({roadmap.length})</h2>
            {roadmap.map((r) => (
              <div key={r.id} className="p-3 rounded-xl bg-navy-900 border border-slate-800">
                <p className="font-mono text-cyan-300">{r.category} {r.targetVersion || ''}</p>
                <p className="font-semibold text-white">{r.title}</p>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}
