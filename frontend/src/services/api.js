import axios from 'axios';
import { env } from '../config/env';

const api = axios.create({
  baseURL: env.apiBaseUrl,
  timeout: 15000,
  headers: {
    'Content-Type': 'application/json',
  },
});

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('groundtruth_token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  const cityId = localStorage.getItem('groundtruth_city_id');
  if (cityId) {
    config.headers['X-City-Id'] = cityId;
  }
  return config;
});

api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error?.response?.status === 401 && localStorage.getItem('groundtruth_token')) {
      localStorage.removeItem('groundtruth_token');
      window.dispatchEvent(new Event('groundtruth:session-expired'));
    }
    return Promise.reject(error);
  }
);

export async function fetchSystemHealth() {
  const response = await api.get('/health');
  return response.data;
}

export async function fetchPlatformConfig() {
  const response = await api.get('/meta/config');
  return response.data;
}

export default api;
