import React from 'react';
import ReactDOM from 'react-dom/client';
import App from './App';
import './index.css';
import 'leaflet/dist/leaflet.css';

if ('serviceWorker' in navigator && import.meta.env.PROD) {
  window.addEventListener('load', () => {
    navigator.serviceWorker.register('/sw.js').catch(() => {});
  });
}

if (typeof window !== 'undefined' && import.meta.env.PROD) {
  window.addEventListener('error', (event) => {
    const base = import.meta.env.VITE_API_BASE_URL || '/api/v1';
    fetch(`${base}/monitoring/client-event`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        eventType: 'FRONTEND_RUNTIME_ERROR',
        route: window.location.pathname,
        errorName: event?.error?.name || 'WindowError',
      }),
    }).catch(() => {});
  });
}

if (typeof document !== 'undefined') {
  let canonical = document.querySelector('link[rel="canonical"]');
  if (!canonical) {
    canonical = document.createElement('link');
    canonical.setAttribute('rel', 'canonical');
    document.head.appendChild(canonical);
  }
  canonical.setAttribute('href', `${window.location.origin}${window.location.pathname}`);
}

ReactDOM.createRoot(document.getElementById('root')).render(
  <React.StrictMode>
    <App />
  </React.StrictMode>
);
