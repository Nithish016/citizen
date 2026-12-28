const PRIORITY_STYLES = {
  CRITICAL: 'bg-rose-500/15 text-rose-300 border-rose-500/35',
  HIGH: 'bg-amber-500/15 text-amber-300 border-amber-500/35',
  MEDIUM: 'bg-cyan-500/15 text-cyan-300 border-cyan-500/35',
  LOW: 'bg-teal-500/15 text-teal-300 border-teal-500/35',
};

export default function PriorityBadge({ priority = 'MEDIUM' }) {
  const normalized = String(priority || 'MEDIUM').toUpperCase();
  const style = PRIORITY_STYLES[normalized] || PRIORITY_STYLES.MEDIUM;

  return (
    <span
      className={`inline-flex items-center px-2.5 py-0.5 rounded-full text-[11px] font-semibold tracking-wide uppercase border ${style}`}
    >
      {normalized}
    </span>
  );
}
