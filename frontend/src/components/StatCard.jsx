export default function StatCard({ title, value, subtitle, icon: Icon, badge }) {
  return (
    <div className="glass-card p-5 flex flex-col justify-between gap-4">
      <div className="flex items-center justify-between">
        <span className="text-xs font-semibold uppercase tracking-wider text-slate-400">
          {title}
        </span>
        {Icon && (
          <div className="w-9 h-9 rounded-xl bg-cyan-500/10 border border-cyan-400/20 flex items-center justify-center">
            <Icon className="w-4 h-4 text-cyan-400" />
          </div>
        )}
      </div>

      <div className="flex items-baseline justify-between gap-2">
        <p className="text-2xl font-display font-bold text-white">{value}</p>
        {badge}
      </div>

      {subtitle && <p className="text-xs text-slate-400">{subtitle}</p>}
    </div>
  );
}
