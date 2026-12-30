import { LANGUAGE_OPTIONS } from '../i18n/translations';
import { env } from '../config/env';

const LOCALE_MAP = Object.fromEntries(
  LANGUAGE_OPTIONS.map((item) => [item.code, item.locale])
);

export function resolveMediaUrl(url) {
  if (!url || typeof url !== 'string') return '';
  if (url.startsWith('http://') || url.startsWith('https://') || url.startsWith('data:') || url.startsWith('blob:')) {
    return url;
  }
  if (url.startsWith('/')) {
    const base = String(env.apiBaseUrl || '').replace(/\/api\/v1\/?$/, '');
    return `${base}${url}`;
  }
  return url;
}

export function formatApiError(err, fallback = 'Request failed.') {
  if (!err?.response) {
    if (import.meta.env.PROD) {
      return `Cannot reach backend API (${env.apiBaseUrl}). Verify the Render backend service is running and CORS_ALLOWED_ORIGINS includes this site.`;
    }
    return `Cannot reach backend API (${env.apiBaseUrl}). Check that the backend server is running locally.`;
  }
  const fieldErrors = err.response?.data?.data;
  if (fieldErrors && typeof fieldErrors === 'object' && !Array.isArray(fieldErrors)) {
    const details = Object.values(fieldErrors).filter(Boolean).join(' ');
    if (details) return details;
  }
  return err.response?.data?.message || fallback;
}

export function formatCoordinates(lat, lng) {
  if (typeof lat !== 'number' || typeof lng !== 'number') {
    return 'Not set';
  }
  return `${lat.toFixed(4)}° N, ${lng.toFixed(4)}° E`;
}

export function formatLocalizedDate(value, language = 'en') {
  if (!value) return 'N/A';
  const date = value instanceof Date ? value : new Date(value);
  if (Number.isNaN(date.getTime())) return String(value);
  const locale = LOCALE_MAP[language] || 'en-IN';
  return new Intl.DateTimeFormat(locale, {
    dateStyle: 'medium',
    timeStyle: 'short',
  }).format(date);
}

export function formatLocalizedNumber(value, language = 'en') {
  if (typeof value !== 'number' || Number.isNaN(value)) return '0';
  const locale = LOCALE_MAP[language] || 'en-IN';
  return new Intl.NumberFormat(locale).format(value);
}
