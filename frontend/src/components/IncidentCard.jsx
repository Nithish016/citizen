import { Link } from 'react-router-dom';
import { ArrowRight, MapPin, Users } from 'lucide-react';
import PriorityBadge from './PriorityBadge';

export default function IncidentCard({ incident, linkPrefix = '/incidents' }) {
  const coords = incident?.location?.coordinates;
  const lat = Array.isArray(coords) ? coords[1] : incident?.lat;
  const lng = Array.isArray(coords) ? coords[0] : incident?.lng;

  return (
    <div className="glass-card p-5 flex flex-col justify-between gap-4 hover:border-cyan-400/35 transition">
      <div className="space-y-2.5">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <span className="text-xs font-mono text-cyan-300">
            {incident.incidentCode || incident.referenceCode || incident.id}
          </span>
          <PriorityBadge priority={incident.priority || 'MEDIUM'} />
        </div>

        <h3 className="font-display text-base font-semibold text-white line-clamp-2">
          {incident.title || incident.category || 'Civic Infrastructure Issue'}
        </h3>

        {incident.summary || incident.description ? (
          <p className="text-xs text-slate-400 line-clamp-2">
            {incident.summary || incident.description}
          </p>
        ) : null}
      </div>

      <div className="pt-3 border-t border-slate-800/80 flex items-center justify-between gap-2 text-xs text-slate-400">
        <div className="flex items-center gap-3">
          {typeof lat === 'number' && typeof lng === 'number' && (
            <span className="inline-flex items-center gap-1 font-mono">
              <MapPin className="w-3.5 h-3.5 text-teal-400" />
              {lat.toFixed(3)}, {lng.toFixed(3)}
            </span>
          )}
          {typeof incident.reportCount === 'number' && (
            <span className="inline-flex items-center gap-1">
              <Users className="w-3.5 h-3.5 text-cyan-400" />
              {incident.reportCount}
            </span>
          )}
        </div>

        <Link
          to={`${linkPrefix}/${incident.incidentId || incident.id}`}
          className="inline-flex items-center gap-1 text-cyan-300 hover:text-cyan-200 font-medium"
        >
          Details <ArrowRight className="w-3.5 h-3.5" />
        </Link>
      </div>
    </div>
  );
}
