import api from './api';

export async function submitReport(formData) {
  const response = await api.post('/reports', formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  });
  return response.data;
}

export async function fetchMyReports(params = {}) {
  const response = await api.get('/reports/my', { params });
  return response.data;
}

export async function fetchReportById(id) {
  const response = await api.get(`/reports/${id}`);
  return response.data;
}

export async function analyzeReport(reportId) {
  const response = await api.post(`/reports/${reportId}/analyze`);
  return response.data;
}

export async function fetchReportAiAnalysis(reportId) {
  const response = await api.get(`/reports/${reportId}/ai-analysis`);
  return response.data;
}

export async function addSupportingEvidence(reportId, formData) {
  const response = await api.post(`/reports/${reportId}/evidence`, formData, {
    headers: { 'Content-Type': 'multipart/form-data' },
  });
  return response.data;
}
