import api from './api';

let cachedCities = null;
let cachedCitiesAt = 0;

export async function fetchCities() {
  // Public, non-sensitive Indian city directory cached safely for 60 seconds
  if (cachedCities && Date.now() - cachedCitiesAt < 60_000) {
    return cachedCities;
  }
  const response = await api.get('/cities');
  cachedCities = response.data;
  cachedCitiesAt = Date.now();
  return response.data;
}

export async function fetchCityStats(cityId) {
  const response = await api.get(`/public/cities/${encodeURIComponent(cityId)}/stats`);
  return response.data;
}

export async function fetchIntegrationStatus() {
  const response = await api.get('/public/integrations/status');
  return response.data;
}

export async function fetchIncidentFeedback(incidentId) {
  const response = await api.get(`/public/incidents/${encodeURIComponent(incidentId)}/feedback`);
  return response.data;
}

export async function submitIncidentFeedback(incidentId, payload) {
  const response = await api.post(`/public/incidents/${encodeURIComponent(incidentId)}/feedback`, payload);
  return response.data;
}

export async function submitPrivacyRequest(payload) {
  const response = await api.post('/privacy/requests', payload);
  return response.data;
}

export async function fetchMyPrivacyRequests() {
  const response = await api.get('/privacy/requests/my');
  return response.data;
}

export async function searchLocationGeocode(query, cityId) {
  const response = await api.get('/maps/geocode', {
    params: { q: query, cityId },
  });
  return response.data;
}
