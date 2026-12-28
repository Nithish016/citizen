import { Link } from 'react-router-dom';
import {
  BookOpen,
  CheckCircle2,
  Compass,
  FilePlus2,
  Globe,
  Lock,
  MapPin,
  ShieldCheck,
} from 'lucide-react';
import { usePlatform } from '../context/PlatformContext';

export default function OnboardingPage() {
  const { language, setLanguage } = usePlatform();

  return (
    <div className="max-w-4xl mx-auto space-y-6">
      <div className="glass-card p-6 sm:p-8 space-y-4">
        <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-cyan-500/10 border border-cyan-400/25 text-cyan-300 text-xs font-medium">
          <BookOpen className="w-3.5 h-3.5" />
          Hyderabad Pilot Onboarding Guide
        </div>
        <h1 className="font-display text-2xl sm:text-3xl font-bold text-white">
          Welcome to GroundTruth AI
        </h1>
        <p className="text-sm text-slate-300 leading-relaxed">
          Learn how to submit clear civic evidence, choose your preferred language, manage location privacy, and track reports transparently.
        </p>

        <div className="flex flex-wrap items-center gap-3 pt-1">
          <span className="text-xs text-slate-400 flex items-center gap-1.5">
            <Globe className="w-4 h-4 text-cyan-400" /> Choose Language:
          </span>
          <button
            type="button"
            onClick={() => setLanguage('en')}
            className={`px-3 py-1.5 rounded-xl text-xs font-medium border ${
              language === 'en'
                ? 'bg-cyan-500/20 border-cyan-400/40 text-cyan-200'
                : 'bg-navy-900 border-slate-800 text-slate-300'
            }`}
          >
            English (EN)
          </button>
          <button
            type="button"
            onClick={() => setLanguage('te')}
            className={`px-3 py-1.5 rounded-xl text-xs font-medium border ${
              language === 'te'
                ? 'bg-cyan-500/20 border-cyan-400/40 text-cyan-200'
                : 'bg-navy-900 border-slate-800 text-slate-300'
            }`}
          >
            తెలుగు (TE)
          </button>
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
        <div className="glass-card p-6 space-y-3">
          <div className="flex items-center gap-2 text-cyan-300">
            <MapPin className="w-5 h-5" />
            <h2 className="font-display text-lg font-semibold text-white">
              Location Permission &amp; Manual Pin
            </h2>
          </div>
          <p className="text-xs sm:text-sm text-slate-300 leading-relaxed">
            GPS helps auto-center your report on Hyderabad streets. If you prefer not to share browser GPS or deny permission, simply click or drag the marker directly on the interactive OpenStreetMap picker.
          </p>
        </div>

        <div className="glass-card p-6 space-y-3">
          <div className="flex items-center gap-2 text-teal-300">
            <Lock className="w-5 h-5" />
            <h2 className="font-display text-lg font-semibold text-white">
              Privacy Notice &amp; Data Minimization
            </h2>
          </div>
          <p className="text-xs sm:text-sm text-slate-300 leading-relaxed">
            No government ID documents are required. Uploaded images are automatically re-encoded to strip EXIF/GPS camera metadata, original uploads stay in private storage, and public maps never show your email or phone number.
          </p>
        </div>
      </div>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-5">
        <div className="glass-card p-6 space-y-3">
          <h2 className="font-display text-base font-semibold text-white flex items-center gap-2">
            <FilePlus2 className="w-4 h-4 text-cyan-400" />
            Tutorial 1: Submitting Your First Report
          </h2>
          <ol className="list-decimal list-inside space-y-2 text-xs sm:text-sm text-slate-300">
            <li>Register with just your name, email, and city (no ID documents needed).</li>
            <li>Open <strong>Report Issue</strong>, pick a civic category, and add a clear description.</li>
            <li>Upload a crisp daytime photo and place the pin using GPS or manual map click.</li>
            <li>Save your unique reference ID (e.g., <code className="text-cyan-300">HYD-RPT-...</code>).</li>
          </ol>
        </div>

        <div className="glass-card p-6 space-y-3">
          <h2 className="font-display text-base font-semibold text-white flex items-center gap-2">
            <CheckCircle2 className="w-4 h-4 text-teal-400" />
            Tutorial 2: Tracking &amp; Adding Evidence
          </h2>
          <ol className="list-decimal list-inside space-y-2 text-xs sm:text-sm text-slate-300">
            <li>Visit <strong>My Reports</strong> to filter submissions by lifecycle status.</li>
            <li>Open an incident to view its status timeline (<code className="text-cyan-300">SUBMITTED → UNDER_REVIEW → CONFIRMED → ASSIGNED → IN_PROGRESS → RESOLVED</code>).</li>
            <li>Attach additional follow-up photos if conditions change.</li>
            <li>Check <strong>Notifications</strong> for reviewer updates.</li>
          </ol>
        </div>
      </div>

      <div className="p-4 rounded-xl bg-amber-500/10 border border-amber-500/25 text-xs text-amber-200 flex items-start gap-2.5">
        <ShieldCheck className="w-4 h-4 text-amber-300 shrink-0 mt-0.5" />
        <span>
          <strong>Pilot Notice:</strong> Submitting an issue to GroundTruth AI creates verifiable civic intelligence for pilot review and does not automatically file an official municipal complaint.
        </span>
      </div>

      <div className="flex flex-wrap gap-3">
        <Link
          to="/register"
          className="px-4 py-2.5 rounded-xl bg-cyan-400 hover:bg-cyan-300 text-navy-950 text-sm font-semibold transition"
        >
          Create Citizen Account
        </Link>
        <Link
          to="/nearby"
          className="inline-flex items-center gap-2 px-4 py-2.5 rounded-xl bg-navy-900 border border-slate-700 text-slate-200 text-sm font-medium"
        >
          <Compass className="w-4 h-4 text-cyan-400" /> Explore Public Incident Map
        </Link>
      </div>
    </div>
  );
}
