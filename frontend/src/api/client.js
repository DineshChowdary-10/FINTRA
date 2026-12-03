import axios from 'axios';

export const TOKEN_STORAGE_KEY = 'fintra_token';

const apiClient = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  headers: {
    'Content-Type': 'application/json',
  },
});

apiClient.interceptors.request.use((config) => {
  const token = localStorage.getItem(TOKEN_STORAGE_KEY);
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

export function extractApiError(error, fallbackMessage = 'Something went wrong. Please try again.') {
  const data = error?.response?.data;
  if (!data) {
    return error?.message || fallbackMessage;
  }
  if (data.details && typeof data.details === 'object') {
    const firstDetail = Object.values(data.details)[0];
    if (firstDetail) {
      return firstDetail;
    }
  }
  return data.message || data.error || fallbackMessage;
}

export default apiClient;
