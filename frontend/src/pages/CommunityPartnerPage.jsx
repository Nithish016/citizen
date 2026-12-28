import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Building2, CheckCircle2, Compass, HandHeart, Map } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import {
  applyAsPartner,
  claimVolunteerTask,
  completeVolunteerTask,
  fetchApprovedPartners,
  fetchMyPartners,
  fetchMyVolunteerProfile,
  fetchPublicRoadmap,
  fetchVolunteerTasks,
  registerVolunteerProfile,
} from '../services/growthService';

const PARTNER_TYPES = [
  { value: 'COMMUNITY_ORG', label: 'Community Organization' },
  { value: 'RWA', label: 'Resident Welfare Association (RWA)' },
  { value: 'NGO', label: 'Non-Governmental Organization (NGO)' },
  { value: 'EDUCATIONAL_INSTITUTION', label: 'Educational Institution' },
  { value: 'AUTHORIZED_MUNICIPAL', label: 'Authorized Municipal Organization' },
  { value: 'CIVIC_VOLUNTEER_GROUP', label: 'Civic Volunteer Group' },
];

export default function CommunityPartnerPage() {
  const { isAuthenticated, user } = useAuth();
  const activeCityId =
    localStorage.getItem('groundtruth_city_id') || user?.cityId || 'hyd-in';

  const [tab, setTab] = useState('partners');
  const [partners, setPartners] = useState([]);
  const [myPartners, setMyPartners] = useState([]);
  const [volProfile, setVolProfile] = useState(null);
  const [tasks, setTasks] = useState([]);
  const [roadmap, setRoadmap] = useState([]);
  const [notice, setNotice] = useState('');
  const [error, setError] = useState('');

  const [partnerForm, setPartnerForm] = useState({
    name: '',
    partnerType: 'RWA',
    description: '',
    contactEmail: '',
    website: '',
  });
  const [volForm, setVolForm] = useState({
    interests: '',
    skills: '',
    preferredWardIds: '',
  });
  const [obsNotes, setObsNotes] = useState({});

  const loadData = async () => {
    try {
      const [appRes, roadRes] = await Promise.all([
        fetchApprovedPartners(activeCityId),
        fetchPublicRoadmap(),
      ]);
      setPartners(Array.isArray(appRes?.data) ? appRes.data : []);
      setRoadmap(Array.isArray(roadRes?.data) ? roadRes.data : []);

      if (isAuthenticated) {
        const [myOrgRes, myVolRes, taskRes] = await Promise.all([
          fetchMyPartners().catch(() => ({ data: [] })),
          fetchMyVolunteerProfile().catch(() => ({ data: null })),
          fetchVolunteerTasks(activeCityId).catch(() => ({ data: [] })),
        ]);
        setMyPartners(Array.isArray(myOrgRes?.data) ? myOrgRes.data : []);
        setVolProfile(myVolRes?.data || null);
        setTasks(Array.isArray(taskRes?.data) ? taskRes.data : []);
      }
    } catch {
      // Errors handled silently on initial directory fetch
    }
  };

  useEffect(() => {
    loadData();
  }, [activeCityId, isAuthenticated]);

  const handleApplyPartner = async (e) => {
    e.preventDefault();
    setError('');
    setNotice('');
    try {
      await applyAsPartner({ ...partnerForm, cityId: activeCityId });
      setPartnerForm({ name: '', partnerType: 'RWA', description: '', contactEmail: '', website: '' });
      setNotice('Organization application submitted for administrator approval.');
      await loadData();
    } catch (err) {
      setError(err?.response?.data?.message || 'Unable to submit partner application.');
    }
  };

  const handleVolunteerSave = async (e) => {
    e.preventDefault();
    setError('');
    setNotice('');
    try {
      await registerVolunteerProfile({
        cityId: activeCityId,
        interests: volForm.interests.split(',').map((s) => s.trim()).filter(Boolean),
        skills: volForm.skills.split(',').map((s) => s.trim()).filter(Boolean),
        preferredWardIds: volForm.preferredWardIds.split(',').map((s) => s.trim()).filter(Boolean),
      });
      setNotice('Volunteer profile updated.');
      await loadData();
    } catch (err) {
      setError(err?.response?.data?.message || 'Could not update volunteer profile.');
    }
  };

  return (
    <div className="space-y-6">
      <div>
        <h1 className="font-display text-2xl font-bold text-white">
          Community, Partners &amp; Civic Roadmap ({activeCityId})
        </h1>
        <p className="text-sm text-slate-400 mt-1">
          Verified community partners, volunteer civic observation network, and transparent platform roadmap.
        </p>
      </div>

      {error && (
        <div className="p-3 rounded-xl bg-rose-500/10 border border-rose-500/30 text-rose-200 text-xs">
          {error}
        </div>
      )}
      {notice && (
        <div className="p-3 rounded-xl bg-teal-500/10 border border-teal-500/30 text-teal-200 text-xs flex items-center gap-2">
          <CheckCircle2 className="w-4 h-4 shrink-0" />
          <span>{notice}</span>
        </div>
      )}

      <div className="flex flex-wrap gap-2">
        {[
          ['partners', 'Partner Organizations', Building2],
          ['volunteers', 'Volunteer Network', HandHeart],
          ['roadmap', 'Product Roadmap', Map],
        ].map(([id, label, Icon]) => (
          <button
            key={id}
            type="button"
            onClick={() => setTab(id)}
            className={`inline-flex items-center gap-2 px-4 py-2 rounded-xl text-xs font-medium border transition ${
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
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          <div className="lg:col-span-7 space-y-4">
            <div className="glass-card p-6 space-y-3">
              <h2 className="font-display text-base font-semibold text-white">
                Approved Civic Partners ({partners.length})
              </h2>
              {partners.length === 0 ? (
                <p className="text-xs text-slate-400">
                  No approved partner organizations listed for {activeCityId} yet. GroundTruth AI never claims unapproved partnerships.
                </p>
              ) : (
                <div className="space-y-2.5">
                  {partners.map((org) => (
                    <div key={org.id} className="p-3.5 rounded-xl bg-navy-900 border border-slate-800 text-xs space-y-1">
                      <div className="flex justify-between gap-2">
                        <span className="font-semibold text-white">{org.name}</span>
                        <span className="font-mono text-cyan-300">{org.partnerType}</span>
                      </div>
                      <p className="text-slate-400">{org.description}</p>
                    </div>
                  ))}
                </div>
              )}
            </div>

            {myPartners.length > 0 && (
              <div className="glass-card p-6 space-y-3">
                <h2 className="font-display text-base font-semibold text-white">My Partner Applications</h2>
                {myPartners.map((org) => (
                  <div key={org.id} className="p-3 rounded-xl bg-navy-900 border border-slate-800 text-xs flex items-center justify-between gap-3">
                    <div>
                      <p className="font-semibold text-white">{org.name}</p>
                      <p className="text-slate-400">Status: {org.approvalStatus} • Plan: {org.planTier}</p>
                    </div>
                    {org.approvalStatus === 'APPROVED' && (
                      <Link
                        to={`/partner/dashboard?orgId=${org.id}`}
                        className="px-3 py-1.5 rounded-lg bg-cyan-500/20 border border-cyan-400/30 text-cyan-200"
                      >
                        Open Org Dashboard
                      </Link>
                    )}
                  </div>
                ))}
              </div>
            )}
          </div>

          <div className="lg:col-span-5 glass-card p-6 space-y-4">
            <h2 className="font-display text-base font-semibold text-white">Apply as Organization Partner</h2>
            {!isAuthenticated ? (
              <p className="text-xs text-slate-400">Sign in to submit an organization partnership request for admin review.</p>
            ) : (
              <form onSubmit={handleApplyPartner} className="space-y-3 text-xs">
                <input
                  type="text"
                  required
                  value={partnerForm.name}
                  onChange={(e) => setPartnerForm((p) => ({ ...p, name: e.target.value }))}
                  placeholder="Organization / RWA / NGO name"
                  className="input-field"
                />
                <select
                  value={partnerForm.partnerType}
                  onChange={(e) => setPartnerForm((p) => ({ ...p, partnerType: e.target.value }))}
                  className="input-field"
                >
                  {PARTNER_TYPES.map((t) => (
                    <option key={t.value} value={t.value}>{t.label}</option>
                  ))}
                </select>
                <textarea
                  rows={3}
                  value={partnerForm.description}
                  onChange={(e) => setPartnerForm((p) => ({ ...p, description: e.target.value }))}
                  placeholder="Civic focus and neighborhood coverage..."
                  className="input-field"
                />
                <input
                  type="email"
                  value={partnerForm.contactEmail}
                  onChange={(e) => setPartnerForm((p) => ({ ...p, contactEmail: e.target.value }))}
                  placeholder="Official contact email (kept private)"
                  className="input-field"
                />
                <button
                  type="submit"
                  className="px-4 py-2 rounded-xl bg-cyan-400 text-navy-950 font-semibold"
                >
                  Submit Partner Request
                </button>
              </form>
            )}
          </div>
        </div>
      )}

      {tab === 'volunteers' && (
        <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
          <div className="lg:col-span-5 glass-card p-6 space-y-4">
            <h2 className="font-display text-base font-semibold text-white">Civic Volunteer Profile</h2>
            {!isAuthenticated ? (
              <p className="text-xs text-slate-400">Sign in to join the volunteer network. Personal info is never published.</p>
            ) : (
              <form onSubmit={handleVolunteerSave} className="space-y-3 text-xs">
                {volProfile && (
                  <div className="p-3 rounded-xl bg-navy-900 border border-slate-800 space-y-1">
                    <p className="font-mono text-cyan-300">{volProfile.alias} • {volProfile.status}</p>
                    <p className="text-slate-400">Contributions: {volProfile.contributionsCount}</p>
                  </div>
                )}
                <input
                  type="text"
                  value={volForm.interests}
                  onChange={(e) => setVolForm((p) => ({ ...p, interests: e.target.value }))}
                  placeholder="Interests (e.g., Drainage, Road Safety, Waste)"
                  className="input-field"
                />
                <input
                  type="text"
                  value={volForm.skills}
                  onChange={(e) => setVolForm((p) => ({ ...p, skills: e.target.value }))}
                  placeholder="Skills (e.g., Photography, Field Verification)"
                  className="input-field"
                />
                <input
                  type="text"
                  value={volForm.preferredWardIds}
                  onChange={(e) => setVolForm((p) => ({ ...p, preferredWardIds: e.target.value }))}
                  placeholder="Preferred Ward IDs (comma-separated)"
                  className="input-field"
                />
                <button
                  type="submit"
                  className="px-4 py-2 rounded-xl bg-cyan-400 text-navy-950 font-semibold"
                >
                  Save Volunteer Profile
                </button>
              </form>
            )}
          </div>

          <div className="lg:col-span-7 glass-card p-6 space-y-3">
            <h2 className="font-display text-base font-semibold text-white inline-flex items-center gap-2">
              <Compass className="w-4 h-4 text-teal-400" /> Optional Observation Tasks ({tasks.length})
            </h2>
            {!isAuthenticated ? (
              <p className="text-xs text-slate-400">Sign in to view open volunteer observation tasks.</p>
            ) : tasks.length === 0 ? (
              <p className="text-xs text-slate-400">No volunteer observation tasks open in {activeCityId} right now.</p>
            ) : (
              <div className="space-y-3">
                {tasks.map((task) => (
                  <div key={task.id} className="p-3.5 rounded-xl bg-navy-900 border border-slate-800 text-xs space-y-2">
                    <div className="flex justify-between">
                      <span className="font-semibold text-white">{task.title}</span>
                      <span className="font-mono text-cyan-300">{task.status}</span>
                    </div>
                    <p className="text-slate-400">{task.description}</p>
                    {task.status === 'OPEN' && (
                      <button
                        type="button"
                        onClick={async () => {
                          await claimVolunteerTask(task.id);
                          await loadData();
                        }}
                        className="px-3 py-1.5 rounded-lg bg-cyan-500/20 border border-cyan-400/30 text-cyan-200"
                      >
                        Claim Observation Task
                      </button>
                    )}
                    {task.status === 'CLAIMED' && volProfile?.id === task.assignedVolunteerId && (
                      <div className="flex gap-2">
                        <input
                          type="text"
                          value={obsNotes[task.id] || ''}
                          onChange={(e) => setObsNotes((p) => ({ ...p, [task.id]: e.target.value }))}
                          placeholder="Field observation summary..."
                          className="input-field py-1.5"
                        />
                        <button
                          type="button"
                          onClick={async () => {
                            await completeVolunteerTask(task.id, obsNotes[task.id] || 'Completed');
                            await loadData();
                          }}
                          className="px-3 py-1.5 rounded-lg bg-teal-500/20 border border-teal-400/30 text-teal-200 shrink-0"
                        >
                          Submit
                        </button>
                      </div>
                    )}
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      )}

      {tab === 'roadmap' && (
        <div className="glass-card p-6 space-y-4">
          <h2 className="font-display text-base font-semibold text-white">Public Product Roadmap &amp; Release Notes</h2>
          {roadmap.length === 0 ? (
            <p className="text-xs text-slate-400">No public roadmap items published yet.</p>
          ) : (
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4 text-xs">
              {roadmap.map((item) => (
                <div key={item.id} className="p-4 rounded-xl bg-navy-900 border border-slate-800 space-y-1.5">
                  <div className="flex justify-between">
                    <span className="font-mono text-cyan-300">{item.category}</span>
                    {item.targetVersion && <span className="text-slate-400">{item.targetVersion}</span>}
                  </div>
                  <p className="font-semibold text-white">{item.title}</p>
                  {item.summary && <p className="text-slate-300">{item.summary}</p>}
                  {item.releaseNotes && <p className="text-teal-300 text-[11px]">Release Notes: {item.releaseNotes}</p>}
                </div>
              ))}
            </div>
          )}
        </div>
      )}
    </div>
  );
}
