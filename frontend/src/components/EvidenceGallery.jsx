import { ImageOff, ShieldCheck } from 'lucide-react';
import { resolveMediaUrl } from '../utils/formatters';

export default function EvidenceGallery({ items = [] }) {
  if (!items.length) {
    return (
      <div className="p-6 rounded-xl bg-navy-900/60 border border-slate-800 flex items-center gap-3 text-sm text-slate-400">
        <ImageOff className="w-5 h-5 text-slate-500" />
        <span>No photographic evidence attached to this incident yet.</span>
      </div>
    );
  }

  return (
    <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-4">
      {items.map((item, idx) => (
        <div
          key={item.id || idx}
          className="rounded-xl overflow-hidden bg-navy-900 border border-slate-800 flex flex-col"
        >
          <div className="aspect-video bg-navy-950 overflow-hidden">
            <img
              src={resolveMediaUrl(item.url)}
              alt={item.caption || `Evidence ${idx + 1}`}
              className="w-full h-full object-cover"
              loading="lazy"
            />
          </div>
          <div className="p-3 space-y-1 text-xs">
            <div className="flex items-center justify-between text-slate-300 font-medium">
              <span>{item.evidenceType || 'CITIZEN_PHOTO'}</span>
              {item.verified && (
                <span className="inline-flex items-center gap-1 text-teal-300">
                  <ShieldCheck className="w-3.5 h-3.5" /> Verified
                </span>
              )}
            </div>
            {item.caption && <p className="text-slate-400 line-clamp-2">{item.caption}</p>}
            {item.uploadedAt && (
              <p className="text-slate-500 font-mono">
                {new Date(item.uploadedAt).toLocaleString()}
              </p>
            )}
          </div>
        </div>
      ))}
    </div>
  );
}
