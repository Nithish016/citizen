import { NavLink } from 'react-router-dom';
import {
  Activity,
  BarChart3,
  Bell,
  BookOpen,
  ClipboardCheck,
  Compass,
  Cpu,
  FilePlus2,
  FileText,
  Flag,
  Flame,
  HandHeart,
  Home,
  LayoutDashboard,
  ListChecks,
  Map,
  MessageSquarePlus,
  Scale,
  ScrollText,
  ShieldCheck,
  Sparkles,
  TrendingUp,
  UserCog,
  Users,
  X,
} from 'lucide-react';
import brandLogo from '../assets/brand.svg';
import { usePlatform } from '../context/PlatformContext';
import { useAuth } from '../context/AuthContext';

function NavSection({ title, items, onClose }) {
  return (
    <div>
      <p className="px-3 mb-2 text-[11px] font-semibold uppercase tracking-wider text-slate-500">
        {title}
      </p>
      <div className="space-y-1">
        {items.map((item) => {
          const Icon = item.icon;
          return (
            <NavLink
              key={item.to}
              to={item.to}
              end={item.end}
              onClick={onClose}
              className={({ isActive }) =>
                `flex items-center gap-3 px-3 py-2 rounded-xl text-sm font-medium transition ${
                  isActive
                    ? 'bg-cyan-500/15 text-cyan-300 border border-cyan-400/25'
                    : 'text-slate-300 hover:bg-navy-800 hover:text-white border border-transparent'
                }`
              }
            >
              <Icon className="w-4 h-4 shrink-0" />
              <span className="truncate">{item.label}</span>
            </NavLink>
          );
        })}
      </div>
    </div>
  );
}

export default function Sidebar({ open, onClose }) {
  const { t } = usePlatform();
  const { user } = useAuth();
  const role = user?.role;
  const isAuthority =
    role === 'REVIEWER' || role === 'CITY_ADMIN' || role === 'PLATFORM_ADMIN';

  const publicItems = [
    { to: '/', label: t('navLanding'), icon: Home, end: true },
    { to: '/onboarding', label: t('navGuide'), icon: BookOpen },
    { to: '/cities', label: t('navCities'), icon: Compass },
    { to: '/nearby', label: t('navNearby'), icon: Compass },
    { to: '/community', label: t('navCommunity'), icon: HandHeart },
    { to: '/transparency', label: t('navTransparency'), icon: Scale },
    { to: '/system', label: t('navSystem'), icon: Activity },
  ];

  const citizenItems = [
    { to: '/citizen/dashboard', label: t('navDashboard'), icon: LayoutDashboard },
    { to: '/citizen/report', label: t('navReport'), icon: FilePlus2 },
    { to: '/citizen/reports', label: t('navMyReports'), icon: FileText },
    { to: '/citizen/feedback', label: t('navFeedback'), icon: MessageSquarePlus },
    { to: '/citizen/notifications', label: t('navNotifications'), icon: Bell },
    { to: '/citizen/profile', label: t('navProfile'), icon: UserCog },
  ];

  const adminItems = [
    { to: '/admin/dashboard', label: t('navAdminDashboard'), icon: ShieldCheck },
    { to: '/admin/pilot', label: 'Pilot Operations', icon: Flag },
    { to: '/admin/pilot-evaluation', label: 'Pilot Evaluation', icon: BarChart3 },
    { to: '/admin/expansion', label: 'India Expansion', icon: TrendingUp },
    { to: '/admin/growth', label: 'Growth & Partners', icon: TrendingUp },
    { to: '/admin/incidents', label: t('navAdminIncidents'), icon: ListChecks },
    { to: '/admin/intelligence', label: t('navAdminIntelligence'), icon: Sparkles },
    { to: '/admin/hotspots', label: 'Hotspot Heatmaps', icon: Flame },
    { to: '/admin/map', label: t('navAdminMap'), icon: Map },
    { to: '/admin/analytics', label: t('navAdminAnalytics'), icon: BarChart3 },
    { to: '/admin/data-quality', label: 'Data Quality', icon: ClipboardCheck },
    { to: '/admin/model-evaluation', label: 'Model Evaluation', icon: Cpu },
    { to: '/admin/users', label: t('navAdminUsers'), icon: Users },
    { to: '/admin/audit-logs', label: t('navAdminAudit'), icon: ScrollText },
  ];

  return (
    <>
      {open && (
        <div
          className="fixed inset-0 z-40 bg-black/60 backdrop-blur-sm lg:hidden"
          onClick={onClose}
        />
      )}

      <aside
        className={`fixed lg:static inset-y-0 left-0 z-50 w-72 bg-navy-900 border-r border-slate-800/80 flex flex-col transition-transform duration-200 ${
          open ? 'translate-x-0' : '-translate-x-full lg:translate-x-0'
        }`}
      >
        <div className="h-16 px-5 border-b border-slate-800/80 flex items-center justify-between">
          <NavLink to="/" onClick={onClose} className="flex items-center gap-3">
            <img src={brandLogo} alt="GroundTruth AI" className="w-9 h-9" />
            <div>
              <p className="font-display font-bold text-white leading-tight">
                GroundTruth <span className="text-cyan-400">AI</span>
              </p>
              <p className="text-[11px] text-slate-400">Hyderabad • Multi-City</p>
            </div>
          </NavLink>

          <button
            type="button"
            onClick={onClose}
            aria-label="Close sidebar"
            className="lg:hidden p-1.5 rounded-lg text-slate-400 hover:text-white"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        <nav className="flex-1 px-4 py-5 space-y-6 overflow-y-auto">
          <NavSection title="Public Portal" items={publicItems} onClose={onClose} />
          <NavSection title="Citizen Workspace" items={citizenItems} onClose={onClose} />
          {(!user || isAuthority) && (
            <NavSection title="Authority Command" items={adminItems} onClose={onClose} />
          )}
        </nav>

        <div className="p-4 border-t border-slate-800/80 text-xs text-slate-400">
          <p className="font-medium text-slate-300">Evidence-Driven Governance</p>
          <p className="mt-0.5 text-slate-500">AI advises • Authorities verify</p>
        </div>
      </aside>
    </>
  );
}
