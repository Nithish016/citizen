import api from './api';

export async function fetchIncidentDiscussion(incidentId) {
  const res = await api.get(`/public/incidents/${encodeURIComponent(incidentId)}/discussion`);
  return res.data;
}

export async function postIncidentComment(incidentId, content) {
  const res = await api.post(`/incidents/${encodeURIComponent(incidentId)}/comments`, { content });
  return res.data;
}

export async function markCommentHelpful(incidentId, commentId) {
  const res = await api.post(`/incidents/${encodeURIComponent(incidentId)}/comments/${encodeURIComponent(commentId)}/helpful`);
  return res.data;
}

export async function flagCommentSpam(incidentId, commentId) {
  const res = await api.post(`/incidents/${encodeURIComponent(incidentId)}/comments/${encodeURIComponent(commentId)}/flag`);
  return res.data;
}

export async function subscribeToIncident(incidentId) {
  const res = await api.post(`/incidents/${encodeURIComponent(incidentId)}/subscribe`);
  return res.data;
}

export async function unsubscribeFromIncident(incidentId) {
  const res = await api.delete(`/incidents/${encodeURIComponent(incidentId)}/subscribe`);
  return res.data;
}

export async function fetchApprovedPartners(cityId) {
  const res = await api.get('/partners/approved', { params: { cityId } });
  return res.data;
}

export async function applyAsPartner(payload) {
  const res = await api.post('/partners/apply', payload);
  return res.data;
}

export async function fetchMyPartners() {
  const res = await api.get('/partners/my');
  return res.data;
}

export async function fetchPartnerDashboard(orgId) {
  const res = await api.get(`/partners/${encodeURIComponent(orgId)}/dashboard`);
  return res.data;
}

export async function registerVolunteerProfile(payload) {
  const res = await api.post('/volunteers/register', payload);
  return res.data;
}

export async function fetchMyVolunteerProfile() {
  const res = await api.get('/volunteers/me');
  return res.data;
}

export async function fetchVolunteerTasks(cityId) {
  const res = await api.get('/volunteers/tasks', { params: { cityId } });
  return res.data;
}

export async function claimVolunteerTask(taskId) {
  const res = await api.post(`/volunteers/tasks/${encodeURIComponent(taskId)}/claim`);
  return res.data;
}

export async function completeVolunteerTask(taskId, observationNote) {
  const res = await api.post(`/volunteers/tasks/${encodeURIComponent(taskId)}/complete`, { observationNote });
  return res.data;
}

export async function fetchPublicRoadmap() {
  const res = await api.get('/public/roadmap');
  return res.data;
}

export async function fetchSubscriptionPlans() {
  const res = await api.get('/public/subscriptions/plans');
  return res.data;
}

// --- Admin Growth Operations ---

export async function fetchAdminPartners(cityId) {
  const res = await api.get('/admin/partners', { params: { cityId } });
  return res.data;
}

export async function reviewPartnerApplication(id, payload) {
  const res = await api.patch(`/admin/partners/${encodeURIComponent(id)}/review`, payload);
  return res.data;
}

export async function fetchAdminVolunteers(cityId) {
  const res = await api.get('/admin/volunteers', { params: { cityId } });
  return res.data;
}

export async function createAdminVolunteerTask(payload) {
  const res = await api.post('/admin/volunteers/tasks', payload);
  return res.data;
}

export async function updateAdminVolunteerStatus(id, payload) {
  const res = await api.patch(`/admin/volunteers/${encodeURIComponent(id)}/status`, payload);
  return res.data;
}

export async function fetchFlaggedComments(cityId) {
  const res = await api.get('/admin/comments/flagged', { params: { cityId } });
  return res.data;
}

export async function moderateFlaggedComment(commentId, payload) {
  const res = await api.patch(`/admin/comments/${encodeURIComponent(commentId)}/moderate`, payload);
  return res.data;
}

export async function fetchGrowthAnalytics(cityId) {
  const res = await api.get('/admin/growth/analytics', { params: { cityId } });
  return res.data;
}

export async function fetchDeveloperKeys(cityId) {
  const res = await api.get('/admin/developer/keys', { params: { cityId } });
  return res.data;
}

export async function createDeveloperKey(payload) {
  const res = await api.post('/admin/developer/keys', payload);
  return res.data;
}

export async function revokeDeveloperKey(id) {
  const res = await api.delete(`/admin/developer/keys/${encodeURIComponent(id)}`);
  return res.data;
}

export async function fetchWebhooks(cityId) {
  const res = await api.get('/admin/developer/webhooks', { params: { cityId } });
  return res.data;
}

export async function registerWebhook(payload) {
  const res = await api.post('/admin/developer/webhooks', payload);
  return res.data;
}

export async function fetchAdminRoadmap() {
  const res = await api.get('/admin/roadmap');
  return res.data;
}

export async function createRoadmapItem(payload) {
  const res = await api.post('/admin/roadmap', payload);
  return res.data;
}
