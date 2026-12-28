import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import {
  AlertCircle,
  AlertTriangle,
  BookOpen,
  CheckCircle2,
  Cpu,
  FileText,
  Globe,
  Info,
  MessageSquareHeart,
  PhoneCall,
  Scale,
  ShieldCheck,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { usePlatform } from '../context/PlatformContext';
import {
  fetchCities,
  fetchCityStats,
  fetchIntegrationStatus,
  fetchMyPrivacyRequests,
  submitPrivacyRequest,
} from '../services/publicService';
import { formatLocalizedDate, formatLocalizedNumber } from '../utils/formatters';
import LoadingSkeleton from '../components/LoadingSkeleton';
import ErrorState from '../components/ErrorState';

export default function TransparencyPage() {
  const { isAuthenticated } = useAuth();
  const { language } = usePlatform();

  const [cities, setCities] = useState([]);
  const [selectedCityId, setSelectedCityId] = useState(
    () => localStorage.getItem('groundtruth_city_id') || 'hyd-in'
  );
  const [stats, setStats] = useState(null);
  const [integrationStatus, setIntegrationStatus] = useState(null);
  const [myRequests, setMyRequests] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  const [reqForm, setReqForm] = useState({
    requestType: 'CORRECTION',
    targetRecordId: '',
    details: '',
  });
  const [submitting, setSubmitting] = useState(false);
  const [submitMsg, setSubmitMsg] = useState('');
  const [submitErr, setSubmitErr] = useState('');

  useEffect(() => {
    let active = true;
    async function load() {
      setLoading(true);
      setError('');
      try {
        const [cityList, cityStats, integ] = await Promise.all([
          fetchCities(),
          fetchCityStats(selectedCityId),
          fetchIntegrationStatus(),
        ]);
        if (!active) return;
        setCities(Array.isArray(cityList) ? cityList : []);
        setStats(cityStats);
        setIntegrationStatus(integ);

        if (isAuthenticated) {
          const reqs = await fetchMyPrivacyRequests();
          if (active) setMyRequests(Array.isArray(reqs) ? reqs : []);
        }
      } catch (err) {
        if (active) {
          setError(err?.response?.data?.message || 'Could not load public transparency data.');
        }
      } finally {
        if (active) setLoading(false);
      }
    }
    load();
    return () => {
      active = false;
    };
  }, [selectedCityId, isAuthenticated]);

  const handleCityChange = (cityId) => {
    setSelectedCityId(cityId);
    localStorage.setItem('groundtruth_city_id', cityId);
    window.dispatchEvent(new Event('groundtruth:city-changed'));
  };

  const handlePrivacySubmit = async (e) => {
    e.preventDefault();
    setSubmitErr('');
    setSubmitMsg('');
    if (!reqForm.details.trim()) {
      setSubmitErr('Please provide details for your privacy correction or deletion request.');
      return;
    }
    setSubmitting(true);
    try {
      const created = await submitPrivacyRequest(reqForm);
      setMyRequests((prev) => [created, ...prev]);
      setReqForm({ requestType: 'CORRECTION', targetRecordId: '', details: '' });
      setSubmitMsg('Privacy request logged for review.');
    } catch (err) {
      setSubmitErr(err?.response?.data?.message || 'Failed to submit privacy request.');
    } finally {
      setSubmitting(false);
    }
  };

  if (loading) return <LoadingSkeleton cards={3} />;
  if (error) return <ErrorState message={error} />;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="font-display text-2xl font-bold text-white">
            Public Transparency &amp; Citizen Trust
          </h1>
          <p className="text-sm text-slate-400 mt-1">
            City-scoped anonymized civic statistics, status definitions, data retention policy, and privacy controls.
          </p>
        </div>

        <div className="flex items-center gap-2">
          <Globe className="w-4 h-4 text-cyan-400" />
          <select
            value={selectedCityId}
            onChange={(e) => handleCityChange(e.target.value)}
            aria-label="Select city"
            className="input-field py-2 text-sm min-w-[200px]"
          >
            {cities.length > 0 ? (
              cities.map((c) => (
                <option key={c.cityId} value={c.cityId}>
                  {c.name}, {c.state}
                </option>
              ))
            ) : (
              <option value="hyd-in">Hyderabad, Telangana</option>
            )}
          </select>
        </div>
      </div>

      <div className="glass-card p-5 border border-amber-500/30 bg-amber-500/5 flex items-start gap-3">
        <Info className="w-5 h-5 text-amber-300 shrink-0 mt-0.5" />
        <div className="text-xs text-slate-200 space-y-1">
          <p className="font-semibold text-amber-200">Platform Independence &amp; Integration Status</p>
          <p>{stats?.disclaimer || integrationStatus?.disclaimer}</p>
          <p className="font-mono text-[11px] text-slate-400">
            Municipal Gateway: {integrationStatus?.systemName || 'none'} • Authorized:{' '}
            {integrationStatus?.authorized ? 'YES' : 'NO'}
          </p>
        </div>
      </div>

      <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 xl:grid-cols-6 gap-4">
        <div className="glass-card p-5">
          <p className="text-xs text-slate-400">Submitted Reports</p>
          <p className="font-display text-2xl font-bold text-white mt-1">
            {formatLocalizedNumber(stats?.totalSubmittedReports ?? stats?.totalIncidents ?? 0, language)}
          </p>
        </div>
        <div className="glass-card p-5">
          <p className="text-xs text-slate-400">Confirmed Incidents</p>
          <p className="font-display text-2xl font-bold text-cyan-300 mt-1">
            {formatLocalizedNumber(stats?.confirmedIncidents ?? stats?.verifiedIncidents ?? 0, language)}
          </p>
        </div>
        <div className="glass-card p-5">
          <p className="text-xs text-slate-400">Under Review</p>
          <p className="font-display text-2xl font-bold text-amber-300 mt-1">
            {formatLocalizedNumber(stats?.underReviewIncidents || 0, language)}
          </p>
        </div>
        <div className="glass-card p-5">
          <p className="text-xs text-slate-400">Resolved Incidents</p>
          <p className="font-display text-2xl font-bold text-teal-300 mt-1">
            {formatLocalizedNumber(stats?.resolvedIncidents || 0, language)}
          </p>
        </div>
        <div className="glass-card p-5">
          <p className="text-xs text-slate-400">Data Retention</p>
          <p className="font-display text-2xl font-bold text-slate-200 mt-1">
            {formatLocalizedNumber(stats?.retentionDays || 365, language)} days
          </p>
        </div>
        <div className="glass-card p-5">
          <p className="text-xs text-slate-400">Last Updated</p>
          <p className="font-mono text-xs text-slate-200 mt-2">
            {stats?.lastUpdatedAt && stats.lastUpdatedAt !== 'NOT ENOUGH DATA'
              ? formatLocalizedDate(stats.lastUpdatedAt, language)
              : 'NOT ENOUGH DATA'}
          </p>
        </div>
      </div>

      {stats?.publicWardDistribution && Object.keys(stats.publicWardDistribution).length > 0 && (
        <div className="glass-card p-5 space-y-3">
          <h2 className="font-display text-base font-semibold text-white">
            Public-Safe Ward Distribution
          </h2>
          <div className="flex flex-wrap gap-3 text-xs">
            {Object.entries(stats.publicWardDistribution).map(([wardId, count]) => (
              <div key={wardId} className="px-3 py-2 rounded-xl bg-navy-900 border border-slate-800">
                <span className="font-mono text-cyan-300">{wardId}:</span>{' '}
                <span className="text-white font-semibold">{formatLocalizedNumber(count, language)}</span>
              </div>
            ))}
          </div>
        </div>
      )}

      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="glass-card p-6 space-y-4">
          <div className="flex items-center gap-2">
            <FileText className="w-5 h-5 text-cyan-400" />
            <h2 className="font-display text-lg font-semibold text-white">
              Transparent Status Definitions
            </h2>
          </div>
          <div className="space-y-2.5 text-xs">
            {Object.entries(stats?.statusDefinitions || {}).map(([status, desc]) => (
              <div key={status} className="p-3 rounded-xl bg-navy-900 border border-slate-800">
                <span className="font-mono text-cyan-300 font-semibold">{status}</span>
                <p className="text-slate-300 mt-1">{desc}</p>
              </div>
            ))}
          </div>
        </div>

        <div className="glass-card p-6 space-y-4">
          <div className="flex items-center gap-2">
            <ShieldCheck className="w-5 h-5 text-teal-400" />
            <h2 className="font-display text-lg font-semibold text-white">
              Privacy Policy &amp; Data Rights
            </h2>
          </div>
          <ul className="text-xs text-slate-300 space-y-2 list-disc pl-4">
            <li>EXIF metadata (GPS tags, camera serials) is stripped from uploaded images before storage.</li>
            <li>Public maps and feeds never expose phone numbers, email addresses, or private raw uploads.</li>
            <li>Sensitive coordinates can be flagged for approximate public display.</li>
            <li>City records are scoped to {stats?.cityName || selectedCityId} with a {stats?.retentionDays || 365}-day retention schedule.</li>
          </ul>

          {isAuthenticated ? (
            <form onSubmit={handlePrivacySubmit} className="pt-3 border-t border-slate-800 space-y-3">
              <p className="text-xs font-semibold text-white">Submit Correction or Deletion Request</p>
              {submitErr && (
                <div className="p-2.5 rounded-lg bg-rose-500/10 border border-rose-500/30 text-rose-200 text-xs flex items-center gap-2">
                  <AlertCircle className="w-4 h-4 shrink-0" />
                  <span>{submitErr}</span>
                </div>
              )}
              {submitMsg && (
                <div className="p-2.5 rounded-lg bg-teal-500/10 border border-teal-500/30 text-teal-200 text-xs flex items-center gap-2">
                  <CheckCircle2 className="w-4 h-4 shrink-0" />
                  <span>{submitMsg}</span>
                </div>
              )}
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <select
                  value={reqForm.requestType}
                  onChange={(e) => setReqForm((p) => ({ ...p, requestType: e.target.value }))}
                  className="input-field text-xs"
                >
                  <option value="CORRECTION">Data Correction</option>
                  <option value="DELETION">Data Deletion</option>
                </select>
                <input
                  type="text"
                  value={reqForm.targetRecordId}
                  onChange={(e) => setReqForm((p) => ({ ...p, targetRecordId: e.target.value }))}
                  placeholder="Optional Report/Incident ID"
                  className="input-field text-xs"
                />
              </div>
              <textarea
                rows={3}
                value={reqForm.details}
                onChange={(e) => setReqForm((p) => ({ ...p, details: e.target.value }))}
                placeholder="Describe what data needs correction or removal..."
                className="input-field text-xs"
              />
              <button
                type="submit"
                disabled={submitting}
                className="px-4 py-2 rounded-xl bg-cyan-400 hover:bg-cyan-300 text-navy-950 text-xs font-semibold disabled:opacity-50"
              >
                {submitting ? 'Submitting...' : 'Submit Privacy Request'}
              </button>

              {myRequests.length > 0 && (
                <div className="pt-3 space-y-2">
                  <p className="text-xs font-semibold text-slate-300">My Privacy Requests</p>
                  {myRequests.map((r) => (
                    <div key={r.id} className="p-2.5 rounded-lg bg-navy-900 border border-slate-800 text-xs flex justify-between gap-2">
                      <div>
                        <span className="font-mono text-cyan-300">{r.requestType}</span>
                        <span className="text-slate-400 ml-2">{r.details}</span>
                      </div>
                      <span className="text-slate-500 shrink-0">
                        {r.status} • {formatLocalizedDate(r.createdAt, language)}
                      </span>
                    </div>
                  ))}
                </div>
              )}
            </form>
          ) : (
            <p className="text-xs text-slate-400 pt-2 border-t border-slate-800">
              Sign in to submit an authenticated data correction or deletion request.
            </p>
          )}
        </div>
      </div>

      {/* Phase 15: Public Trust, Governance, AI Limitations & Legal Draft Notices */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
        <div className="glass-card p-6 space-y-4">
          <div className="flex items-center gap-2">
            <BookOpen className="w-5 h-5 text-cyan-400" />
            <h2 className="font-display text-lg font-semibold text-white">
              About GroundTruth AI &amp; How It Works
            </h2>
          </div>
          <p className="text-xs text-slate-300 leading-relaxed">
            GroundTruth AI (&ldquo;From Citizen Voices to Verified Ground Reality&rdquo;) is an independent civic intelligence web platform launching in Hyderabad, Telangana. It helps citizens document public infrastructure problems and helps authorized human reviewers verify evidence before publishing status updates.
          </p>
          <ol className="text-xs text-slate-300 space-y-1.5 list-decimal pl-4">
            <li>Citizens submit a category, description, photo (EXIF stripped), and GPS or manual pin.</li>
            <li>Optional AI triage returns advisory classification, uncertainty notes, and nearby duplicate candidates.</li>
            <li>Authorized human reviewers inspect evidence, approve or reject Evidence Fusion merges, and update status with full audit logging.</li>
          </ol>
          <div className="pt-2 border-t border-slate-800 space-y-2">
            <div className="flex items-center gap-2 text-xs font-semibold text-teal-300">
              <Cpu className="w-4 h-4" />
              <span>AI Limitations &amp; Mandatory Human Review</span>
            </div>
            <p className="text-xs text-slate-400 leading-relaxed">
              Automated vision/text triage is advisory only. Ambiguous photos return <code className="text-cyan-300">UNCERTAIN</code>, AI never fabricates hidden evidence, never auto-merges duplicate reports, and never marks any civic issue officially verified or resolved without explicit human reviewer action.
            </p>
          </div>
        </div>

        <div className="glass-card p-6 space-y-4">
          <div className="flex items-center gap-2">
            <Scale className="w-5 h-5 text-amber-400" />
            <h2 className="font-display text-lg font-semibold text-white">
              Draft Terms of Use &amp; Reporting Guidelines
            </h2>
          </div>
          <div className="p-3 rounded-xl bg-amber-500/10 border border-amber-500/30 text-xs text-amber-200 flex items-start gap-2">
            <AlertTriangle className="w-4 h-4 text-amber-300 shrink-0 mt-0.5" />
            <span>
              <strong>Legal Review Notice:</strong> Both the Privacy Policy summary and Terms of Use below are pre-launch drafts pending formal qualified legal counsel sign-off under the Indian DPDP Act and must not be represented as legally finalized until approved.
            </span>
          </div>
          <ul className="text-xs text-slate-300 space-y-1.5 list-disc pl-4">
            <li>Submit truthful photographs and locations of public infrastructure issues only (roads, waste, water, drainage, streetlights).</li>
            <li>Do not upload faces of bystanders, license plates where avoidable, private residences, or abusive/defamatory text.</li>
            <li>Repeated spam, fabricated evidence, or harassment may lead to report rejection or account suspension.</li>
            <li>Independent platform data does not guarantee official municipal action or response SLA.</li>
          </ul>
          <div className="pt-2 border-t border-slate-800 space-y-2">
            <div className="flex items-center gap-2 text-xs font-semibold text-rose-300">
              <PhoneCall className="w-4 h-4" />
              <span>Urgent Issues &amp; Official Municipal Channels</span>
            </div>
            <p className="text-xs text-slate-300 leading-relaxed">
              <strong>Important:</strong> Submitting to GroundTruth AI does <strong>not</strong> register an official GHMC or government grievance. For immediate life-safety hazards, live downed wires, medical/fire emergencies, or statutory municipal complaints in India, contact national emergency services (<strong>112</strong>) or official municipal/utility helplines directly.
            </p>
          </div>
          <div className="flex flex-wrap gap-2.5 pt-1">
            <Link
              to="/citizen/feedback"
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-navy-900 border border-slate-700 hover:border-cyan-400/50 text-xs text-cyan-300"
            >
              <MessageSquareHeart className="w-3.5 h-3.5" /> Contact &amp; Citizen Feedback
            </Link>
            <Link
              to="/onboarding"
              className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-navy-900 border border-slate-700 hover:border-teal-400/50 text-xs text-teal-300"
            >
              <Info className="w-3.5 h-3.5" /> Citizen Onboarding Guide
            </Link>
          </div>
        </div>
      </div>
    </div>
  );
}
