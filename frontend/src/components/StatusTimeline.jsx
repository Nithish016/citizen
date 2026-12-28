import { CheckCircle2, Clock } from 'lucide-react';

export default function StatusTimeline({ updates = [] }) {
  if (!updates.length) {
    return (
      <div className="p-4 rounded-xl bg-navy-900/70 border border-slate-800 text-sm text-slate-400">
        No status updates recorded yet.
      </div>
    );
  }

  return (
    <ol className="relative border-l border-slate-700/80 ml-3 space-y-5">
      {updates.map((item, idx) => (
        <li key={item.id || idx} className="ml-6">
          <span className="absolute -left-3 flex items-center justify-center w-6 h-6 rounded-full bg-navy-900 border border-cyan-400/50">
            {item.status === 'RESOLVED' || item.status === 'VERIFIED' ? (
              <CheckCircle2 className="w-3.5 h-3.5 text-teal-400" />
            ) : (
              <Clock className="w-3.5 h-3.5 text-cyan-400" />
            )}
          </span>
          <div className="p-3.5 rounded-xl bg-navy-900/75 border border-slate-800">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <span className="text-xs font-semibold uppercase tracking-wider text-cyan-300">
                {item.status}
              </span>
              <span className="text-xs text-slate-500 font-mono">
                {item.createdAt ? new Date(item.createdAt).toLocaleString() : ''}
              </span>
            </div>
            {item.note && <p className="text-sm text-slate-200 mt-1.5">{item.note}</p>}
            {item.actorName && (
              <p className="text-xs text-slate-400 mt-1">Updated by: {item.actorName}</p>
            )}
          </div>
        </li>
      ))}
    </ol>
  );
}
