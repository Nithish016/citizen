import api from './api';

export async function fetchAdminDashboard(params = {}) {
  const response = await api.get('/admin/dashboard', { params });
  return response.data;
}

export async function fetchAdminAnalytics(params = {}) {
  const response = await api.get('/admin/analytics', { params });
  return response.data;
}

export async function fetchAiAnalytics(params = {}) {
  const response = await api.get('/admin/ai/analytics', { params });
  return response.data;
}

export async function updateIncidentStatus(id, payload) {
  const response = await api.patch(`/admin/incidents/${id}/status`, payload);
  return response.data;
}

export async function assignIncidentDepartment(id, payload) {
  const response = await api.patch(`/admin/incidents/${id}/assign`, payload);
  return response.data;
}

export async function assignIncidentReviewer(id, reviewerIdentifier) {
  const response = await api.patch(`/admin/incidents/${id}/assign-reviewer`, {
    reviewerIdentifier,
  });
  return response.data;
}

export async function uploadResolutionEvidence(id, formData) {
  const response = await api.post(`/admin/incidents/${id}/resolution-evidence`, formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  });
  return response.data;
}

export async function bulkUpdateIncidents(payload) {
  const response = await api.post('/admin/incidents/bulk', payload);
  return response.data;
}

export async function fetchNotifications(params = {}) {
  const response = await api.get('/notifications', { params });
  return response.data;
}

export async function markNotificationRead(id) {
  const response = await api.patch(`/notifications/${id}/read`);
  return response.data;
}

export async function fetchUsers(params = {}) {
  const response = await api.get('/admin/users', { params });
  return response.data;
}

export async function updateUserRole(id, role) {
  const response = await api.patch(`/admin/users/${id}/role`, { role });
  return response.data;
}

export async function fetchDepartments(params = {}) {
  const response = await api.get('/admin/departments', { params });
  return response.data;
}

export async function createDepartment(payload) {
  const response = await api.post('/admin/departments', payload);
  return response.data;
}

export async function fetchCities() {
  const response = await api.get('/cities');
  return response.data;
}

export async function fetchCityWards(cityId) {
  const response = await api.get(`/cities/${cityId}/wards`);
  return response.data;
}

export async function createCityWard(cityId, payload) {
  const response = await api.post(`/cities/${cityId}/wards`, payload);
  return response.data;
}

export async function fetchAuditLogs(params = {}) {
  const response = await api.get('/admin/audit-logs', { params });
  return response.data;
}

export async function fetchExpansionReadiness() {
  const response = await api.get('/admin/expansion/readiness');
  return response.data;
}

export async function onboardCity(payload) {
  const response = await api.post('/cities', payload);
  return response.data;
}

export async function updateCityConfig(cityId, payload) {
  const response = await api.patch(`/cities/${encodeURIComponent(cityId)}/config`, payload);
  return response.data;
}

export async function updateCityStatus(cityId, payload) {
  const response = await api.patch(`/cities/${encodeURIComponent(cityId)}/status`, payload);
  return response.data;
}

export async function updateCityCategories(cityId, categories) {
  const response = await api.patch(`/cities/${encodeURIComponent(cityId)}/categories`, { categories });
  return response.data;
}
