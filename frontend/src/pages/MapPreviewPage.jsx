import { MapContainer, TileLayer } from 'react-leaflet';
import { env } from '../config/env';

export default function MapPreviewPage() {
  const { lat, lng, zoom } = env.defaultCity;

  return (
    <div className="space-y-6">
      <div>
        <h1 className="font-display text-2xl font-bold text-white">
          Hyderabad Map Foundation
        </h1>
        <p className="text-sm text-slate-400 mt-1">
          Leaflet + configurable OSM-compatible tile provider centered on Hyderabad ({lat}, {lng}). Live incident markers will populate in Phase 4.
        </p>
      </div>

      <div className="glass-card p-3 overflow-hidden">
        <div className="h-[460px] w-full rounded-xl overflow-hidden border border-slate-800">
          <MapContainer
            center={[lat, lng]}
            zoom={zoom}
            className="h-full w-full"
            scrollWheelZoom
          >
            <TileLayer url={env.mapTileUrl} subdomains={env.mapSubdomains} attribution={env.mapAttribution} />
          </MapContainer>
        </div>
      </div>
    </div>
  );
}
