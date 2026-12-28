import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { AlertCircle, CheckCircle2, MessageSquarePlus, Star } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { usePlatform } from '../context/PlatformContext';
import { fetchMyFeedback, submitStructuredFeedback } from '../services/pilotService';
import { formatLocalizedDate } from '../utils/formatters';

const FEEDBACK_TYPES = [
  { value: 'EXPERIENCE_RATING', label: 'Report Experience Rating' },
  { value: 'STATUS_UPDATE_FEEDBACK', label: 'Status Update Feedback' },
  { value: 'USABILITY_FEEDBACK', label: 'Platform Usability Feedback' },
  { value: 'INCORRECT_AI', label: 'Report Incorrect AI Classification' },
  { value: 'INCORRECT_LOCATION', label: 'Report Incorrect Incident Location' },
  { value: 'DUPLICATE_REPORT', label: 'Report Duplicate Incident' },
  { value: 'SUGGESTION', label: 'Share Platform Suggestion' },
  { value: 'INAPPROPRIATE_CONTENT', label: 'Flag Inappropriate Content' },
];

export default function CitizenFeedbackPage() {
  const { user } = useAuth();
  const { language } = usePlatform();

  const [feedbackType, setFeedbackType] = useState('EXPERIENCE_RATING');
  const [rating, setRating] = useState(5);
  const [incidentId, setIncidentId] = useState('');
  const [reportId, setReportId] = useState('');
  const [comment, setComment] = useState('');
  const [items, setItems] = useState([]);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  useEffect(() => {
    fetchMyFeedback()
      .then((res) => setItems(Array.isArray(res?.data) ? res.data : []))
      .catch(() => {});
  }, []);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    if (!comment.trim() && feedbackType !== 'EXPERIENCE_RATING') {
      setError('Please describe details for this feedback submission.');
      return;
    }
    setSubmitting(true);
    try {
      const cityId = localStorage.getItem('groundtruth_city_id') || user?.cityId || 'hyd-in';
      const res = await submitStructuredFeedback({
        cityId,
        feedbackType,
        rating: Number(rating),
        incidentId: incidentId.trim() || undefined,
        reportId: reportId.trim() || undefined,
        comment: comment.trim(),
      });
      const created = res?.data;
      if (created) {
        setItems((prev) => [created, ...prev]);
      }
      setComment('');
      setIncidentId('');
      setReportId('');
      setSuccess('Feedback recorded for pilot operations review.');
    } catch (err) {
      setError(err?.response?.data?.message || 'Unable to submit feedback.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="max-w-4xl space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h1 className="font-display text-2xl font-bold text-white">
            Pilot Feedback &amp; Issue Reporting
          </h1>
          <p className="text-sm text-slate-400 mt-1">
            Help improve GroundTruth AI by reporting AI errors, location mismatches, duplicates, or suggestions.
          </p>
        </div>
        <Link
          to="/citizen/reports"
          className="px-3.5 py-2 rounded-xl bg-navy-800 border border-slate-700 text-xs text-cyan-300 hover:text-cyan-200"
        >
          Add Supporting Evidence on Reports
        </Link>
      </div>

      <form onSubmit={handleSubmit} className="glass-card p-6 space-y-4">
        <h2 className="font-display text-base font-semibold text-white inline-flex items-center gap-2">
          <MessageSquarePlus className="w-4 h-4 text-cyan-400" /> Submit Citizen Feedback
        </h2>

        {error && (
          <div className="p-3 rounded-xl bg-rose-500/10 border border-rose-500/30 text-rose-200 text-xs flex items-center gap-2">
            <AlertCircle className="w-4 h-4 shrink-0" />
            <span>{error}</span>
          </div>
        )}
        {success && (
          <div className="p-3 rounded-xl bg-teal-500/10 border border-teal-500/30 text-teal-200 text-xs flex items-center gap-2">
            <CheckCircle2 className="w-4 h-4 shrink-0" />
            <span>{success}</span>
          </div>
        )}

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <div className="space-y-1.5">
            <label className="text-xs font-medium text-slate-300">Feedback Category</label>
            <select
              value={feedbackType}
              onChange={(e) => setFeedbackType(e.target.value)}
              className="input-field text-xs"
            >
              {FEEDBACK_TYPES.map((opt) => (
                <option key={opt.value} value={opt.value}>{opt.label}</option>
              ))}
            </select>
          </div>

          <div className="space-y-1.5">
            <label className="text-xs font-medium text-slate-300 inline-flex items-center gap-1">
              <Star className="w-3.5 h-3.5 text-amber-400" /> Experience Rating (1–5)
            </label>
            <select
              value={rating}
              onChange={(e) => setRating(e.target.value)}
              className="input-field text-xs"
            >
              {[5, 4, 3, 2, 1].map((n) => (
                <option key={n} value={n}>{n} / 5</option>
              ))}
            </select>
          </div>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
          <input
            type="text"
            value={incidentId}
            onChange={(e) => setIncidentId(e.target.value)}
            placeholder="Optional Incident ID"
            className="input-field text-xs"
          />
          <input
            type="text"
            value={reportId}
            onChange={(e) => setReportId(e.target.value)}
            placeholder="Optional Report ID"
            className="input-field text-xs"
          />
        </div>

        <textarea
          rows={3}
          value={comment}
          onChange={(e) => setComment(e.target.value)}
          placeholder="Describe AI correction, wrong location pin, duplicate reference, or platform suggestion..."
          className="input-field text-xs"
        />

        <button
          type="submit"
          disabled={submitting}
          className="px-4 py-2 rounded-xl bg-cyan-400 hover:bg-cyan-300 text-navy-950 text-xs font-semibold disabled:opacity-50"
        >
          {submitting ? 'Submitting...' : 'Submit Feedback'}
        </button>
      </form>

      <div className="glass-card p-6 space-y-3">
        <h2 className="font-display text-base font-semibold text-white">My Feedback History</h2>
        {items.length === 0 ? (
          <p className="text-xs text-slate-400">No feedback submitted yet.</p>
        ) : (
          <div className="space-y-3">
            {items.map((f) => (
              <div key={f.id} className="p-3.5 rounded-xl bg-navy-900 border border-slate-800 space-y-1.5 text-xs">
                <div className="flex flex-wrap justify-between gap-2">
                  <span className="font-mono text-cyan-300">{f.feedbackType}</span>
                  <span className="text-slate-400">
                    Status: {f.adminStatus || 'OPEN'} • {formatLocalizedDate(f.createdAt, language)}
                  </span>
                </div>
                {f.comment && <p className="text-slate-200">{f.comment}</p>}
                {f.adminResponse && (
                  <p className="text-teal-300 bg-teal-500/10 border border-teal-500/20 rounded-lg p-2 mt-1">
                    Admin Response: {f.adminResponse}
                  </p>
                )}
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
