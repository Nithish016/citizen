export default function LoadingSkeleton({ lines = 3, cards = 0 }) {
  if (cards > 0) {
    return (
      <div className="grid grid-cols-1 md:grid-cols-3 gap-5 animate-pulse">
        {Array.from({ length: cards }).map((_, idx) => (
          <div key={idx} className="glass-card p-6 space-y-4">
            <div className="h-3 w-24 bg-slate-700/70 rounded" />
            <div className="h-8 w-20 bg-slate-700/90 rounded" />
            <div className="h-3 w-36 bg-slate-800 rounded" />
          </div>
        ))}
      </div>
    );
  }

  return (
    <div className="glass-card p-6 space-y-3 animate-pulse">
      {Array.from({ length: lines }).map((_, idx) => (
        <div
          key={idx}
          className={`h-3.5 bg-slate-700/70 rounded ${
            idx === 0 ? 'w-1/3' : idx === lines - 1 ? 'w-2/3' : 'w-full'
          }`}
        />
      ))}
    </div>
  );
}
