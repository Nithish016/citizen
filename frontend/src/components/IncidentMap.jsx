import { useEffect, useRef, useState } from 'react';
import L from 'leaflet';
import 'leaflet.markercluster';
import 'leaflet.markercluster/dist/MarkerCluster.css';
import 'leaflet.markercluster/dist/MarkerCluster.Default.css';
import { Circle, GeoJSON, MapContainer, Marker, TileLayer, Tooltip, useMap, useMapEvents } from 'react-leaflet';
import { env } from '../config/env';
import { searchLocationGeocode } from '../services/publicService';
import { reportMapTileFailure } from '../services/pilotService';

const PRIORITY_COLORS = {
  CRITICAL: '#F43F5E',
  HIGH: '#F59E0B',
  MEDIUM: '#22D3EE',
  LOW: '#14B8A6',
};

const CATEGORY_LETTERS = {
  POTHOLE_ROAD: 'R',
  GARBAGE: 'G',
  WATER_LEAKAGE: 'W',
  BLOCKED_DRAINAGE: 'D',
  BROKEN_STREETLIGHT: 'L',
  OTHER_INFRASTRUCTURE: 'I',
};

function createIncidentIcon(category, priority) {
  const color = PRIORITY_COLORS[String(priority || 'MEDIUM').toUpperCase()] || '#22D3EE';
  const letter = CATEGORY_LETTERS[category] || '•';
  return L.divIcon({
    className: '',
    iconSize: [30, 30],
    iconAnchor: [15, 15],
    html: `<div style="width:30px;height:30px;border-radius:9999px;background:#080D19;border:2.5px solid ${color};color:#F8FAFC;font-weight:700;font-size:12px;display:flex;align-items:center;justify-content:center;box-shadow:0 0 12px ${color}66;">${letter}</div>`,
  });
}

function createPickerIcon() {
  return L.divIcon({
    className: '',
    iconSize: [28, 28],
    iconAnchor: [14, 14],
    html: `<div style="width:28px;height:28px;border-radius:9999px;background:#22D3EE;border:3px solid #080D19;box-shadow:0 0 16px rgba(34,211,238,0.75);"></div>`,
  });
}

function MapCenterUpdater({ center }) {
  const map = useMap();
  useEffect(() => {
    if (center && typeof center.lat === 'number' && typeof center.lng === 'number') {
      map.setView([center.lat, center.lng], map.getZoom(), { animate: true });
    }
  }, [center, map]);
  return null;
}

function LocationPickerHandler({ onSelectLocation }) {
  useMapEvents({
    click(e) {
      onSelectLocation?.({
        lat: Number(e.latlng.lat.toFixed(6)),
        lng: Number(e.latlng.lng.toFixed(6)),
      });
    },
  });
  return null;
}

function IncidentClusterLayer({ incidents, onSelectIncident }) {
  const map = useMap();

  useEffect(() => {
    const clusterGroup = L.markerClusterGroup({
      chunkedLoading: true,
      maxClusterRadius: 48,
      iconCreateFunction: (cluster) =>
        L.divIcon({
          html: `<span>${cluster.getChildCount()}</span>`,
          className: 'gt-cluster-icon',
          iconSize: L.point(34, 34),
        }),
    });

    incidents.forEach((inc) => {
      const coords = inc?.location?.coordinates;
      const lat = Array.isArray(coords) ? coords[1] : inc?.lat;
      const lng = Array.isArray(coords) ? coords[0] : inc?.lng;
      if (typeof lat !== 'number' || typeof lng !== 'number') return;

      const marker = L.marker([lat, lng], {
        icon: createIncidentIcon(inc.category, inc.priority),
      });

      const title = String(inc.title || inc.category || 'Civic Incident');
      const code = String(inc.incidentCode || inc.id || '');
      const statusText = String(inc.status || 'OPEN');
      const priorityText = String(inc.priority || 'MEDIUM');

      // Construct DOM nodes via textContent to prevent Stored XSS in Leaflet popups
      const popupEl = document.createElement('div');
      popupEl.style.minWidth = '180px';

      const codeEl = document.createElement('div');
      codeEl.style.cssText = 'font-size:11px;color:#22D3EE;font-family:monospace;';
      codeEl.textContent = code;

      const titleEl = document.createElement('div');
      titleEl.style.cssText = 'font-weight:600;margin-top:2px;';
      titleEl.textContent = title;

      const metaEl = document.createElement('div');
      metaEl.style.cssText = 'font-size:11px;color:#94A3B8;margin-top:4px;';
      metaEl.textContent = `Status: ${statusText} • Priority: ${priorityText}`;

      popupEl.appendChild(codeEl);
      popupEl.appendChild(titleEl);
      popupEl.appendChild(metaEl);
      marker.bindPopup(popupEl);
      if (onSelectIncident) {
        marker.on('click', () => onSelectIncident(inc));
      }
      clusterGroup.addLayer(marker);
    });

    map.addLayer(clusterGroup);
    return () => {
      map.removeLayer(clusterGroup);
    };
  }, [incidents, map, onSelectIncident]);

  return null;
}

export default function IncidentMap({
  incidents = [],
  heatmapPoints = [],
  wardBoundaries = [],
  center,
  zoom,
  height = '440px',
  pickerMode = false,
  enableSearch = false,
  selectedLocation = null,
  onSelectLocation,
  onSelectIncident,
  showLegend = true,
}) {
  const mapCenter = center || env.defaultCity;
  const mapZoom = zoom || env.defaultCity.zoom;
  const [searchQuery, setSearchQuery] = useState('');
  const [searchError, setSearchError] = useState('');
  const [searching, setSearching] = useState(false);
  const tileErrorReportedRef = useRef(false);

  const handleTileError = () => {
    if (!tileErrorReportedRef.current) {
      tileErrorReportedRef.current = true;
      reportMapTileFailure();
    }
  };

  const handleSearch = async (e) => {
    e.preventDefault();
    if (!searchQuery.trim()) return;
    setSearching(true);
    setSearchError('');
    try {
      const cityId = localStorage.getItem('groundtruth_city_id') || 'hyd-in';
      const data = await searchLocationGeocode(searchQuery.trim(), cityId);
      const first = data?.results?.[0];
      if (first) {
        onSelectLocation?.({ lat: first.latitude, lng: first.longitude });
      } else {
        setSearchError('No matching locations found.');
      }
    } catch (err) {
      setSearchError(
        err?.response?.data?.message || 'Location search provider is not configured.'
      );
    } finally {
      setSearching(false);
    }
  };

  return (
    <div className="space-y-3">
      {(pickerMode || enableSearch) && (
        <div className="space-y-1.5">
          <form onSubmit={handleSearch} className="flex gap-2">
            <input
              type="text"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder="Search landmark or street (requires configured geocoding provider)..."
              className="input-field text-xs py-2"
            />
            <button
              type="submit"
              disabled={searching}
              className="px-3 py-2 rounded-xl bg-navy-800 hover:bg-navy-700 border border-slate-700 text-xs font-medium text-cyan-200 shrink-0"
            >
              {searching ? 'Searching...' : 'Search'}
            </button>
          </form>
          {searchError && <p className="text-[11px] text-amber-300">{searchError}</p>}
        </div>
      )}

      <div
        className="w-full rounded-2xl overflow-hidden border border-slate-800"
        style={{ height }}
      >
        <MapContainer
          center={[mapCenter.lat, mapCenter.lng]}
          zoom={mapZoom}
          className="h-full w-full"
          scrollWheelZoom
        >
          <TileLayer
            url={env.mapTileUrl}
            subdomains={env.mapSubdomains}
            attribution={env.mapAttribution}
            eventHandlers={{ tileerror: handleTileError }}
          />
          <MapCenterUpdater center={center} />

          {wardBoundaries
            .filter((b) => b && b.boundaryGeoJson)
            .map((ward) => (
              <GeoJSON
                key={ward.id || ward.code}
                data={ward.boundaryGeoJson}
                style={{ color: '#14B8A6', weight: 1.5, fillOpacity: 0.06 }}
              />
            ))}

          {!pickerMode &&
            heatmapPoints.map((cell, idx) => {
              const color = PRIORITY_COLORS[String(cell.maxSeverity || 'MEDIUM').toUpperCase()] || '#22D3EE';
              const radius = Math.max(180, Math.min(750, 220 + (cell.densityCount || 1) * 55));
              return (
                <Circle
                  key={`heat-${idx}`}
                  center={[cell.lat, cell.lng]}
                  radius={radius}
                  pathOptions={{
                    color,
                    weight: 1,
                    fillColor: color,
                    fillOpacity: Math.max(0.18, Math.min(0.65, cell.intensity || 0.35)),
                  }}
                >
                  <Tooltip>
                    {cell.dominantCategory}: {cell.densityCount} incident(s) ({cell.maxSeverity})
                  </Tooltip>
                </Circle>
              );
            })}

          {pickerMode && <LocationPickerHandler onSelectLocation={onSelectLocation} />}
          {pickerMode && selectedLocation && (
            <Marker
              position={[selectedLocation.lat, selectedLocation.lng]}
              icon={createPickerIcon()}
              draggable
              eventHandlers={{
                dragend: (e) => {
                  const pos = e.target.getLatLng();
                  onSelectLocation?.({
                    lat: Number(pos.lat.toFixed(6)),
                    lng: Number(pos.lng.toFixed(6)),
                  });
                },
              }}
            />
          )}

          {!pickerMode && (
            <IncidentClusterLayer
              incidents={incidents}
              onSelectIncident={onSelectIncident}
            />
          )}
        </MapContainer>
      </div>

      {showLegend && !pickerMode && (
        <div className="flex flex-wrap items-center justify-between gap-3 px-4 py-2.5 rounded-xl bg-navy-900/75 border border-slate-800 text-xs text-slate-300">
          <div className="flex flex-wrap items-center gap-4">
            <span className="font-semibold text-slate-400">Priority:</span>
            {Object.entries(PRIORITY_COLORS).map(([level, color]) => (
              <span key={level} className="inline-flex items-center gap-1.5">
                <span
                  className="w-2.5 h-2.5 rounded-full"
                  style={{ backgroundColor: color }}
                />
                {level}
              </span>
            ))}
          </div>
          <div className="flex flex-wrap items-center gap-3 text-slate-400 font-mono">
            <span>R:Road</span>
            <span>G:Garbage</span>
            <span>W:Water</span>
            <span>D:Drainage</span>
            <span>L:Light</span>
          </div>
        </div>
      )}
    </div>
  );
}
