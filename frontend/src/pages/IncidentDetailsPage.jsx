import { useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ArrowLeft, Bell, CheckCircle2, Flag, MapPin, MessageSquare, ShieldCheck, Star, ThumbsUp, Upload } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { fetchIncidentById } from '../services/incidentService';
import { addSupportingEvidence } from '../services/reportService';
import { fetchIncidentFeedback, submitIncidentFeedback } from '../services/publicService';
import {
  fetchIncidentDiscussion,
  flagCommentSpam,
  markCommentHelpful,
  postIncidentComment,
  subscribeToIncident,
  unsubscribeFromIncident,
} from '../services/growthService';
import PriorityBadge from '../components/PriorityBadge';
import EvidenceGallery from '../components/EvidenceGallery';
import StatusTimeline from '../components/StatusTimeline';
import AIAnalysisPanel from '../components/AIAnalysisPanel';
import IncidentMap from '../components/IncidentMap';
import ReportUpload from '../components/ReportUpload';
import LoadingSkeleton from '../components/LoadingSkeleton';
import EmptyState from '../components/EmptyState';
import ErrorState from '../components/ErrorState';

export default function IncidentDetailsPage() {
  const { id } = useParams();
  const { isAuthenticated } = useAuth();
  const [incident, setIncident] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [supportFile, setSupportFile] = useState(null);
  const [supportCaption, setSupportCaption] = useState('');
  const [uploading, setUploading] = useState(false);
  const [uploadMsg, setUploadMsg] = useState('');
  const [feedbackData, setFeedbackData] = useState({ count: 0, averageRating: 0, items: [] });
  const [rating, setRating] = useState(5);
  const [resolvedSatisfied, setResolvedSatisfied] = useState('');
  const [feedbackComment, setFeedbackComment] = useState('');
  const [feedbackSubmitting, setFeedbackSubmitting] = useState(false);
  const [feedbackNotice, setFeedbackNotice] = useState('');
  const [discussion, setDiscussion] = useState({ subscriberCount: 0, subscribed: false, guidelines: [], comments: [] });
  const [commentText, setCommentText] = useState('');
  const [commentError, setCommentError] = useState('');

  const loadIncident = async () => {
    setLoading(true);
    setError('');
    try {
      const res = await fetchIncidentById(id);
      setIncident(res?.data || res || null);
      fetchIncidentFeedback(id)
        .then((fb) => setFeedbackData(fb || { count: 0, averageRating: 0, items: [] }))
        .catch(() => {});
      fetchIncidentDiscussion(id)
        .then((disc) => setDiscussion(disc?.data || { subscriberCount: 0, subscribed: false, guidelines: [], comments: [] }))
        .catch(() => {});
    } catch (err) {
      if (err?.response?.status === 404) {
        setIncident(null);
      } else {
        setError(err?.response?.data?.message || 'Unable to load incident details.');
      }
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadIncident();
  }, [id]);

  const handleAddEvidence = async (e) => {
    e.preventDefault();
    const targetReportId = incident?.myReportIds?.[0];
    if (!targetReportId || !supportFile) return;

    setUploading(true);
    setUploadMsg('');
    setError('');
    try {
      const fd = new FormData();
      fd.append('photo', supportFile);
      if (supportCaption.trim()) {
        fd.append('caption', supportCaption.trim());
      }
      await addSupportingEvidence(targetReportId, fd);
      setSupportFile(null);
      setSupportCaption('');
      setUploadMsg('Additional supporting evidence uploaded.');
      await loadIncident();
    } catch (err) {
      setError(err?.response?.data?.message || 'Failed to upload supporting evidence.');
    } finally {
      setUploading(false);
    }
  };

  const handleFeedbackSubmit = async (e) => {
    e.preventDefault();
    if (resolvedSatisfied === '') {
      setFeedbackNotice('Please choose whether the issue is actually resolved at the location.');
      return;
    }
    setFeedbackSubmitting(true);
    setFeedbackNotice('');
    setError('');
    try {
      await submitIncidentFeedback(id, {
        rating: Number(rating),
        resolvedToSatisfaction: resolvedSatisfied === 'true',
        comment: feedbackComment.trim(),
      });
      setFeedbackComment('');
      setFeedbackNotice('Community feedback recorded.');
      const fb = await fetchIncidentFeedback(id);
      setFeedbackData(fb || { count: 0, averageRating: 0, items: [] });
    } catch (err) {
      setError(err?.response?.data?.message || 'Failed to submit feedback.');
    } finally {
      setFeedbackSubmitting(false);
    }
  };

  if (loading) {
    return <LoadingSkeleton lines={6} />;
  }

  if (error && !incident) {
    return <ErrorState message={error} onRetry={loadIncident} />;
  }

  if (!incident) {
    return (
      <EmptyState
        title="Incident Not Found"
        description={`No incident record found for identifier "${id}".`}
        action={
          <Link
            to="/nearby"
            className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-cyan-500/15 border border-cyan-400/30 text-cyan-200 text-sm"
          >
            <ArrowLeft className="w-4 h-4" /> Back to Nearby Incidents
          </Link>
        }
      />
    );
  }

  const coords = incident?.location?.coordinates;
  const point = Array.isArray(coords) ? { lat: coords[1], lng: coords[0] } : null;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <Link
          to="/nearby"
          className="inline-flex items-center gap-1.5 text-xs font-medium text-cyan-300 hover:text-cyan-200"
        >
          <ArrowLeft className="w-3.5 h-3.5" /> Back to Incidents
        </Link>

        {isAuthenticated && (
          <button
            type="button"
            onClick={async () => {
              const res = discussion.subscribed
                ? await unsubscribeFromIncident(id)
                : await subscribeToIncident(id);
              const next = res?.data;
              if (next) setDiscussion((prev) => ({ ...prev, ...next }));
            }}
            className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl bg-navy-800 border border-slate-700 text-xs text-cyan-200"
          >
            <Bell className="w-3.5 h-3.5" />
            {discussion.subscribed ? 'Subscribed' : 'Subscribe to Updates'} ({discussion.subscriberCount || 0})
          </button>
        )}
      </div>

      {error && <ErrorState message={error} />}
      {uploadMsg && (
        <div className="p-3.5 rounded-xl bg-teal-500/10 border border-teal-500/30 text-teal-200 text-xs flex items-center gap-2">
          <CheckCircle2 className="w-4 h-4 text-teal-400" />
          <span>{uploadMsg}</span>
        </div>
      )}

      <div className="glass-card p-6 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="space-y-1">
            <div className="flex items-center gap-2">
              <span className="text-xs font-mono text-cyan-300">
                {incident.incidentCode || incident.id}
              </span>
              {incident.verified && (
                <span className="inline-flex items-center gap-1 px-2 py-0.5 rounded-full text-[11px] bg-teal-500/15 text-teal-300 border border-teal-400/30">
                  <ShieldCheck className="w-3 h-3" /> Confirmed
                </span>
              )}
            </div>
            <h1 className="font-display text-2xl font-bold text-white">
              {incident.title || incident.category}
            </h1>
          </div>

          <div className="flex items-center gap-2.5">
            <span className="px-3 py-1 rounded-full text-xs font-medium bg-navy-900 border border-slate-700 text-slate-200">
              {incident.status || 'SUBMITTED'}
            </span>
            <PriorityBadge priority={incident.priority || 'MEDIUM'} />
          </div>
        </div>

        {incident.summary && (
          <p className="text-sm text-slate-300 leading-relaxed">{incident.summary}</p>
        )}

        {point && (
          <p className="text-xs font-mono text-slate-400 inline-flex items-center gap-1.5">
            <MapPin className="w-3.5 h-3.5 text-teal-400" />
            {point.lat}, {point.lng}
            {incident.approximateLocation ? ' (Approximate public location)' : ''}
          </p>
        )}
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
        <div className="lg:col-span-7 space-y-6">
          <div className="glass-card p-6 space-y-4">
            <h2 className="font-display text-lg font-semibold text-white">
              Evidence Gallery
            </h2>
            <EvidenceGallery items={incident.evidence || []} />
          </div>

          {incident.myReportIds?.length > 0 && (
            <form onSubmit={handleAddEvidence} className="glass-card p-6 space-y-4">
              <h2 className="font-display text-base font-semibold text-white">
                Upload Follow-up / After-Repair Evidence
              </h2>
              <p className="text-xs text-slate-400">Add a recent photo showing the current condition. Authorities and other citizens can review the evidence alongside the original report.</p>
              <ReportUpload file={supportFile} onFileChange={setSupportFile} />
              <input
                type="text"
                value={supportCaption}
                onChange={(e) => setSupportCaption(e.target.value)}
                placeholder="e.g. After-repair photo — road surface restored..."
                className="input-field"
              />
              <button
                type="submit"
                disabled={!supportFile || uploading}
                className="inline-flex items-center gap-2 px-4 py-2 rounded-xl bg-cyan-400 hover:bg-cyan-300 text-navy-950 text-xs font-semibold disabled:opacity-50"
              >
                <Upload className="w-3.5 h-3.5" />
                {uploading ? 'Uploading...' : 'Upload Supporting Evidence'}
              </button>
            </form>
          )}

          <div className="glass-card p-6 space-y-4">
            <h2 className="font-display text-lg font-semibold text-white">
              Status Timeline
            </h2>
            <StatusTimeline updates={incident.updates || []} />
          </div>

          <div className="glass-card p-6 space-y-4">
            <div className="flex items-center justify-between gap-2">
              <h2 className="font-display text-lg font-semibold text-white inline-flex items-center gap-2">
                <ShieldCheck className="w-4 h-4 text-cyan-400" /> Citizen Resolution Verification
              </h2>
              <span className="text-xs text-slate-300 inline-flex items-center gap-1">
                <Star className="w-3.5 h-3.5 text-amber-400" />
                {feedbackData.averageRating || 0} / 5 ({feedbackData.count || 0})
              </span>
            </div>

            {feedbackNotice && (
              <div className="p-2.5 rounded-lg bg-teal-500/10 border border-teal-500/30 text-teal-200 text-xs">
                {feedbackNotice}
              </div>
            )}

            <form onSubmit={handleFeedbackSubmit} className="space-y-3">
              <div className="flex flex-wrap items-center gap-3 text-xs">
                <select
                  value={rating}
                  onChange={(e) => setRating(e.target.value)}
                  className="input-field w-36 text-xs"
                >
                  {[5, 4, 3, 2, 1].map((n) => (
                    <option key={n} value={n}>{n} Stars</option>
                  ))}
                </select>
                <label htmlFor="resolution-check" className="text-slate-300">Does the real-world condition match the displayed status?</label>
                <select
                  id="resolution-check"
                  value={resolvedSatisfied}
                  onChange={(e) => setResolvedSatisfied(e.target.value)}
                  required
                  className="input-field w-full text-xs"
                >
                  <option value="">Choose a verification result</option>
                  <option value="true">Yes — the issue is resolved as shown</option>
                  <option value="false">No — the issue still needs attention</option>
                </select>
              </div>
              <input
                type="text"
                value={feedbackComment}
                onChange={(e) => setFeedbackComment(e.target.value)}
                placeholder="Share field verification notes or resolution feedback..."
                className="input-field text-xs"
              />
              <button
                type="submit"
                disabled={feedbackSubmitting}
                className="px-4 py-2 rounded-xl bg-navy-800 hover:bg-navy-700 border border-slate-700 text-xs font-medium text-cyan-200"
              >
                {feedbackSubmitting ? 'Saving...' : 'Submit Community Feedback'}
              </button>
            </form>

            {feedbackData.items?.length > 0 && (
              <div className="space-y-2 pt-2 border-t border-slate-800">
                {feedbackData.items.slice(0, 5).map((item) => (
                  <div key={item.id} className="p-2.5 rounded-lg bg-navy-900 border border-slate-800 text-xs">
                    <div className="flex justify-between text-slate-400">
                      <span className="text-amber-300 font-semibold">{item.rating} / 5</span>
                      <span>{item.resolvedToSatisfaction ? 'Satisfied' : 'Needs follow-up'}</span>
                    </div>
                    {item.comment && <p className="text-slate-200 mt-1">{item.comment}</p>}
                  </div>
                ))}
              </div>
            )}
          </div>

          <div className="glass-card p-6 space-y-4">
            <h2 className="font-display text-lg font-semibold text-white">
              Community Discussion
            </h2>
            {discussion.guidelines?.length > 0 && (
              <ul className="text-[11px] text-slate-400 list-disc pl-4 space-y-0.5">
                {discussion.guidelines.map((g, i) => (
                  <li key={i}>{g}</li>
                ))}
              </ul>
            )}

            {isAuthenticated && (
              <form
                onSubmit={async (e) => {
                  e.preventDefault();
                  setCommentError('');
                  try {
                    await postIncidentComment(id, commentText);
                    setCommentText('');
                    const disc = await fetchIncidentDiscussion(id);
                    setDiscussion(disc?.data || discussion);
                  } catch (err) {
                    setCommentError(err?.response?.data?.message || 'Unable to post comment.');
                  }
                }}
                className="space-y-2"
              >
                {commentError && <p className="text-xs text-rose-300">{commentError}</p>}
                <div className="flex gap-2">
                  <input
                    type="text"
                    value={commentText}
                    onChange={(e) => setCommentText(e.target.value)}
                    placeholder="Add respectful ground observation (no PII or accusations)..."
                    className="input-field text-xs"
                  />
                  <button
                    type="submit"
                    className="px-3.5 py-2 rounded-xl bg-cyan-400 text-navy-950 text-xs font-semibold shrink-0"
                  >
                    Post
                  </button>
                </div>
              </form>
            )}

            {discussion.comments?.length === 0 ? (
              <p className="text-xs text-slate-400">No community discussion comments yet.</p>
            ) : (
              <div className="space-y-2.5">
                {discussion.comments.map((c) => (
                  <div key={c.id} className="p-3 rounded-xl bg-navy-900 border border-slate-800 text-xs space-y-1.5">
                    <div className="flex justify-between text-slate-400">
                      <span className="font-mono text-cyan-300">{c.authorDisplayLabel}</span>
                      <span>{c.createdAt ? new Date(c.createdAt).toLocaleString() : ''}</span>
                    </div>
                    <p className="text-slate-200">{c.content}</p>
                    {isAuthenticated && (
                      <div className="flex gap-3 text-[11px] text-slate-400 pt-1">
                        <button
                          type="button"
                          onClick={async () => {
                            await markCommentHelpful(id, c.id);
                            const disc = await fetchIncidentDiscussion(id);
                            setDiscussion(disc?.data || discussion);
                          }}
                          className="inline-flex items-center gap-1 hover:text-cyan-300"
                        >
                          <ThumbsUp className="w-3 h-3" /> Helpful ({c.helpfulCount || 0})
                        </button>
                        <button
                          type="button"
                          onClick={async () => {
                            await flagCommentSpam(id, c.id);
                            const disc = await fetchIncidentDiscussion(id);
                            setDiscussion(disc?.data || discussion);
                          }}
                          className="inline-flex items-center gap-1 hover:text-rose-300"
                        >
                          <Flag className="w-3 h-3" /> Report Spam ({c.spamReportCount || 0})
                        </button>
                      </div>
                    )}
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>

        <div className="lg:col-span-5 space-y-6">
          {point && (
            <div className="glass-card p-4">
              <IncidentMap
                incidents={[incident]}
                center={point}
                zoom={15}
                height="260px"
                showLegend={false}
              />
            </div>
          )}
          <AIAnalysisPanel
            analysis={incident.aiAnalysis}
            priorityBreakdown={incident.priorityBreakdown}
            duplicates={incident.duplicateSuggestions || []}
          />
        </div>
      </div>
    </div>
  );
}
