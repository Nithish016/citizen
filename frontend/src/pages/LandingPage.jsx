import { Link } from 'react-router-dom';
import {
  ArrowRight,
  Compass,
  FilePlus2,
  GitMerge,
  MapPin,
  ShieldCheck,
  Sparkles,
} from 'lucide-react';
import { usePlatform } from '../context/PlatformContext';

const HIGHLIGHTS = [
  {
    title: 'GPS-Pinned Evidence',
    description:
      'Citizens attach live photographs and exact coordinates on an OpenStreetMap-compatible Hyderabad map.',
    icon: MapPin,
  },
  {
    title: 'AI-Assisted Triage',
    description:
      'Vision and text analysis suggest categories, severity, and confidence while keeping human authorities in control.',
    icon: Sparkles,
  },
  {
    title: 'Evidence Fusion',
    description:
      'Multiple reports of the same pothole, leak, or outage are grouped for review without losing any original submission.',
    icon: GitMerge,
  },
];

export default function LandingPage() {
  const { t, config } = usePlatform();
  const categories = config?.categories || [
    { code: 'POTHOLE_ROAD', label: t('categories.POTHOLE_ROAD') },
    { code: 'GARBAGE', label: t('categories.GARBAGE') },
    { code: 'WATER_LEAKAGE', label: t('categories.WATER_LEAKAGE') },
    { code: 'BLOCKED_DRAINAGE', label: t('categories.BLOCKED_DRAINAGE') },
    { code: 'BROKEN_STREETLIGHT', label: t('categories.BROKEN_STREETLIGHT') },
    { code: 'OTHER_INFRASTRUCTURE', label: t('categories.OTHER_INFRASTRUCTURE') },
  ];

  return (
    <div className="space-y-10">
      <section className="glass-card p-7 sm:p-10 relative overflow-hidden">
        <div className="pointer-events-none absolute -top-24 -right-24 w-72 h-72 rounded-full bg-cyan-500/10 blur-3xl" />
        <div className="relative max-w-3xl space-y-5">
          <div className="inline-flex items-center gap-2 px-3 py-1 rounded-full bg-cyan-500/10 border border-cyan-400/25 text-cyan-300 text-xs font-medium">
            <ShieldCheck className="w-3.5 h-3.5" />
            {t('heroBadge')}
          </div>

          <h1 className="font-display text-3xl sm:text-5xl font-bold tracking-tight text-white leading-tight">
            {t('heroTitle')}
          </h1>

          <p className="text-slate-300 text-sm sm:text-base leading-relaxed">
            {t('heroSubtitle')}
          </p>

          <div className="flex flex-wrap items-center gap-3 pt-2">
            <Link
              to="/citizen/report"
              className="inline-flex items-center gap-2 px-5 py-3 rounded-xl bg-cyan-400 hover:bg-cyan-300 text-navy-950 font-semibold text-sm transition"
            >
              <FilePlus2 className="w-4 h-4" />
              {t('ctaReport')}
            </Link>

            <Link
              to="/nearby"
              className="inline-flex items-center gap-2 px-5 py-3 rounded-xl bg-navy-900 hover:bg-navy-800 border border-cyan-400/30 text-cyan-200 font-medium text-sm transition"
            >
              <Compass className="w-4 h-4" />
              {t('ctaMap')}
            </Link>

            <Link
              to="/admin/dashboard"
              className="inline-flex items-center gap-1.5 px-4 py-3 rounded-xl text-slate-300 hover:text-white text-sm font-medium transition"
            >
              {t('ctaAuthority')}
              <ArrowRight className="w-4 h-4" />
            </Link>
          </div>
        </div>
      </section>

      <section className="grid grid-cols-1 md:grid-cols-3 gap-5">
        {HIGHLIGHTS.map((item) => {
          const Icon = item.icon;
          return (
            <div key={item.title} className="glass-card p-6 space-y-3">
              <div className="w-10 h-10 rounded-xl bg-cyan-500/10 border border-cyan-400/20 flex items-center justify-center">
                <Icon className="w-5 h-5 text-cyan-400" />
              </div>
              <h2 className="font-display text-lg font-semibold text-white">
                {item.title}
              </h2>
              <p className="text-sm text-slate-400 leading-relaxed">
                {item.description}
              </p>
            </div>
          );
        })}
      </section>

      <section className="glass-card p-6 sm:p-8 space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h2 className="font-display text-xl font-semibold text-white">
              Reportable Civic Categories
            </h2>
            <p className="text-xs text-slate-400 mt-1">
              Configured for {config?.defaultCity?.name || 'Hyderabad'}, Telangana — extensible across Indian cities.
            </p>
          </div>
          <Link
            to="/register"
            className="text-xs font-medium text-cyan-300 hover:text-cyan-200 inline-flex items-center gap-1"
          >
            Join as a Citizen <ArrowRight className="w-3.5 h-3.5" />
          </Link>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
          {categories.map((cat) => (
            <div
              key={cat.code}
              className="p-4 rounded-xl bg-navy-900/75 border border-slate-800 flex items-center justify-between"
            >
              <span className="text-sm font-medium text-slate-100">
                {t(`categories.${cat.code}`) !== `categories.${cat.code}`
                  ? t(`categories.${cat.code}`)
                  : cat.label}
              </span>
              <span className="text-[11px] font-mono text-teal-300/80">{cat.code}</span>
            </div>
          ))}
        </div>
      </section>

      <footer className="rounded-2xl border border-slate-800/90 bg-navy-900/60 p-5 flex flex-col sm:flex-row sm:items-center justify-between gap-4 text-xs text-slate-400">
        <div className="space-y-1 max-w-2xl">
          <p className="text-slate-200 font-medium">
            Independent Civic Intelligence Platform — Hyderabad Launch Readiness
          </p>
          <p>
            GroundTruth AI is not affiliated with GHMC or official municipal grievance portals. For urgent safety hazards dial <strong>112</strong> or contact local municipal authorities directly. Privacy &amp; Terms notices remain drafts pending formal legal review.
          </p>
        </div>
        <div className="flex flex-wrap items-center gap-3 shrink-0">
          <Link to="/transparency" className="text-cyan-300 hover:text-cyan-200 underline-offset-4 hover:underline">
            Trust, AI &amp; Policy Drafts
          </Link>
          <Link to="/onboarding" className="text-teal-300 hover:text-teal-200 underline-offset-4 hover:underline">
            Citizen Guide
          </Link>
          <Link to="/citizen/feedback" className="text-slate-300 hover:text-white underline-offset-4 hover:underline">
            Contact &amp; Feedback
          </Link>
        </div>
      </footer>
    </div>
  );
}
