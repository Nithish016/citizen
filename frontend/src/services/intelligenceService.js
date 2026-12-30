import api from './api';

export async function fetchIntelligenceOverview(params = {}) {
  const res = await api.get('/admin/intelligence/overview', { params });
  return res.data;
}

export async function fetchAdminHotspots(params = {}) {
  const res = await api.get('/admin/intelligence/hotspots', { params });
  return res.data;
}

export async function fetchPredictiveAnalytics(params = {}) {
  const res = await api.get('/admin/intelligence/predictions', { params });
  return res.data;
}

export async function fetchModelEvaluation(params = {}) {
  const res = await api.get('/admin/intelligence/model-evaluation', { params });
  return res.data;
}

export async function exportIntelligenceBundle(params = {}) {
  const res = await api.get('/admin/intelligence/export', { params });
  return res.data;
}

export async function fetchReviewerDecisionSupport(incidentId) {
  const res = await api.get(`/admin/intelligence/decision-support/${encodeURIComponent(incidentId)}`);
  return res.data;
}

export async function fetchModelVersionStatus() {
  const res = await api.get('/admin/intelligence/model-version');
  return res.data;
}

export async function updateModelVersion(payload) {
  const res = await api.post('/admin/intelligence/model-version', payload);
  return res.data;
}

export async function fetchCityComparison() {
  const res = await api.get('/admin/intelligence/city-comparison');
  return res.data;
}

export async function fetchOperationalImpactSnapshot(params = {}) {
  const res = await api.get('/admin/intelligence/operations', { params });
  return res.data;
}
