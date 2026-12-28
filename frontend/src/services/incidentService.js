import api from './api';

export async function fetchIncidents(params = {}) {
  const response = await api.get('/incidents', { params });
  return response.data;
}

export async function fetchIncidentById(id) {
  const response = await api.get(`/incidents/${id}`);
  return response.data;
}

export async function fetchMapIncidents(params = {}) {
  const response = await api.get('/incidents/map', { params });
  return response.data;
}

export async function fetchNearbyIncidents({
  cityId,
  lat,
  lng,
  radiusMeters = 3000,
  category,
  status,
  priority,
  q,
  fromDate,
  toDate,
}) {
  const response = await api.get('/incidents/nearby', {
    params: {
      cityId: cityId || undefined,
      lat,
      lng,
      radiusMeters,
      category: category || undefined,
      status: status || undefined,
      priority: priority || undefined,
      q: q || undefined,
      fromDate: fromDate || undefined,
      toDate: toDate || undefined,
    },
  });
  return response.data;
}

export async function fetchDuplicateSuggestions(incidentId) {
  const response = await api.get(`/incidents/${incidentId}/duplicate-suggestions`);
  return response.data;
}

export async function reviewDuplicateSuggestion(incidentId, suggestionId, payload) {
  const response = await api.post(
    `/incidents/${incidentId}/duplicate-suggestions/${suggestionId}/review`,
    payload
  );
  return response.data;
}

export async function reverseIncidentMerge(incidentId, mergeId, payload = {}) {
  const response = await api.post(`/incidents/${incidentId}/merges/${mergeId}/reverse`, payload);
  return response.data;
}

export async function verifyIncident(id, payload) {
  const response = await api.post(`/incidents/${id}/verify`, payload);
  return response.data;
}

export async function overrideIncidentReview(id, payload) {
  const response = await api.patch(`/incidents/${id}/review`, payload);
  return response.data;
}
