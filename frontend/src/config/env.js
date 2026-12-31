function normalizeApiBaseUrl(rawUrl) {
  const trimmed = rawUrl?.trim().replace(/\/+$/, '');
  if (!trimmed) return '';
  if (trimmed.startsWith('/')) {
    return trimmed;
  }
  const withProtocol =
    trimmed.startsWith('http://') || trimmed.startsWith('https://')
      ? trimmed
      : trimmed.startsWith('localhost') || trimmed.startsWith('127.0.0.1')
        ? `http://${trimmed}`
        : `https://${trimmed}`;
  if (!withProtocol.includes('/api/')) {
    return `${withProtocol}/api/v1`;
  }
  return withProtocol;
}

const configuredApiUrl = normalizeApiBaseUrl(import.meta.env.VITE_API_BASE_URL);

if (import.meta.env.PROD && !configuredApiUrl) {
  console.error(
    'VITE_API_BASE_URL is not configured for production. Set it in your production environment variables.'
  );
}

// OpenStreetMap's standard raster tiles are the zero-key default. A common
// deployment mistake is copying the MapTiler example URL with its placeholder
// key into environment variables; detect that and safely fall back instead of shipping a blank map.
const DEFAULT_MAP_TILE_URL = 'https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png';
const configuredMapTileUrl = import.meta.env.VITE_MAP_TILE_URL?.trim();
const mapTileUrlHasPlaceholder =
  configuredMapTileUrl && /(YOUR[_-]|YOUR%20|<[^>]+>|REPLACE_ME|CHANGE_ME)/i.test(configuredMapTileUrl);

if (mapTileUrlHasPlaceholder) {
  console.warn(
    'VITE_MAP_TILE_URL contains a placeholder value. Falling back to OpenStreetMap tiles. Remove the placeholder from your deployment environment.'
  );
}

const configuredMapAttribution = import.meta.env.VITE_MAP_ATTRIBUTION?.trim();

export const env = {
  apiBaseUrl: configuredApiUrl || (import.meta.env.DEV ? 'http://localhost:8080/api/v1' : '/api/v1'),
  mapTileUrl:
    configuredMapTileUrl && !mapTileUrlHasPlaceholder
      ? configuredMapTileUrl
      : DEFAULT_MAP_TILE_URL,
  mapAttribution:
    configuredMapTileUrl && !mapTileUrlHasPlaceholder && configuredMapAttribution
      ? configuredMapAttribution
      : '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',
  mapSubdomains: ['a', 'b', 'c'],
  defaultCity: {
    lat: Number(import.meta.env.VITE_DEFAULT_CITY_LAT || 17.385),
    lng: Number(import.meta.env.VITE_DEFAULT_CITY_LNG || 78.4867),
    zoom: Number(import.meta.env.VITE_DEFAULT_CITY_ZOOM || 12),
  },
};
