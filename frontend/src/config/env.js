function normalizeApiBaseUrl(rawUrl) {
  const trimmed = rawUrl?.trim().replace(/\/+$/, '');
  if (!trimmed) return '';
  if ((trimmed.startsWith('http://') || trimmed.startsWith('https://')) && !trimmed.includes('/api/')) {
    return `${trimmed}/api/v1`;
  }
  return trimmed;
}

const configuredApiUrl = normalizeApiBaseUrl(import.meta.env.VITE_API_BASE_URL);

if (import.meta.env.PROD && !configuredApiUrl) {
  console.error(
    'VITE_API_BASE_URL is not configured for production. Set it in Vercel Environment Variables.'
  );
}

export const env = {
  apiBaseUrl: configuredApiUrl || (import.meta.env.DEV ? 'http://localhost:8080/api/v1' : '/api/v1'),
  mapTileUrl:
    import.meta.env.VITE_MAP_TILE_URL || 'https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png',
  mapAttribution:
    import.meta.env.VITE_MAP_ATTRIBUTION || '&copy; OpenStreetMap contributors',
  defaultCity: {
    lat: Number(import.meta.env.VITE_DEFAULT_CITY_LAT || 17.385),
    lng: Number(import.meta.env.VITE_DEFAULT_CITY_LNG || 78.4867),
    zoom: Number(import.meta.env.VITE_DEFAULT_CITY_ZOOM || 12),
  },
};
