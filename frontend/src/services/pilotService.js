import api from './api';

export async function fetchPublicPilotStatus(cityId) {
  const res = await api.get(`/public/cities/${encodeURIComponent(cityId)}/pilot-status`);
  return res.data;
}

export async function reportMapTileFailure() {
  try {
    await api.post('/monitoring/client-event', { eventType: 'MAP_TILE_FAILURE' });
  } catch {
    // Telemetry should never disrupt user navigation
  }
}

export async function submitStructuredFeedback(payload) {
  const res = await api.post('/feedback', payload);
  return res.data;
}

export async function fetchMyFeedback() {
  const res = await api.get('/feedback/my');
  return res.data;
}

export async function deleteOwnAccount() {
  const res = await api.delete('/privacy/account');
  return res.data;
}

export async function fetchPilots(cityId) {
  const res = await api.get('/admin/pilots', { params: { cityId: cityId || undefined } });
  return res.data;
}

export async function createPilot(payload) {
  const res = await api.post('/admin/pilots', payload);
  return res.data;
}

export async function updatePilot(id, payload) {
  const res = await api.patch(`/admin/pilots/${encodeURIComponent(id)}`, payload);
  return res.data;
}

export async function fetchPilotEvaluation(id) {
  const res = await api.get(`/admin/pilots/${encodeURIComponent(id)}/evaluation`);
  return res.data;
}

export async function fetchReportQualityMetrics(cityId, filters = {}) {
  const res = await api.get('/admin/pilots/quality-metrics', {
    params: { cityId: cityId || undefined, ...filters },
  });
  return res.data;
}

export async function fetchReviewerAnalytics(cityId, filters = {}) {
  const res = await api.get('/admin/pilots/reviewer-analytics', {
    params: { cityId: cityId || undefined, ...filters },
  });
  return res.data;
}

export async function fetchPilotEvaluationSummary(params = {}) {
  const res = await api.get('/admin/pilot-evaluation/summary', { params });
  return res.data;
}

export async function exportPilotEvaluationSummary(params = {}) {
  const res = await api.get('/admin/pilot-evaluation/export', { params });
  return res.data;
}

export async function fetchAdminFeedback(cityId) {
  const res = await api.get('/admin/feedback', { params: { cityId: cityId || undefined } });
  return res.data;
}

export async function respondToFeedback(id, payload) {
  const res = await api.patch(`/admin/feedback/${encodeURIComponent(id)}/respond`, payload);
  return res.data;
}

export async function fetchImprovements(cityId) {
  const res = await api.get('/admin/improvements', { params: { cityId: cityId || undefined } });
  return res.data;
}

export async function createImprovement(payload) {
  const res = await api.post('/admin/improvements', payload);
  return res.data;
}

export async function updateImprovement(id, payload) {
  const res = await api.patch(`/admin/improvements/${encodeURIComponent(id)}`, payload);
  return res.data;
}

export async function fetchMonitoringSnapshot() {
  const res = await api.get('/admin/monitoring');
  return res.data;
}

export async function exportAnonymizedCityData(cityId) {
  const res = await api.get('/admin/data/export', { params: { cityId: cityId || undefined } });
  return res.data;
}

export async function recordBackupVerification(payload) {
  const res = await api.post('/admin/data/backup-verification', payload);
  return res.data;
}

export async function updateCityRetention(cityId, retentionDays) {
  const res = await api.patch(`/cities/${encodeURIComponent(cityId)}/retention`, { retentionDays });
  return res.data;
}
