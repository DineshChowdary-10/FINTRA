import apiClient from './client.js';

export async function fetchAnalyticsSummary(monthYear) {
  const response = await apiClient.get('/analytics/summary', {
    params: monthYear ? { monthYear } : {},
  });
  return response.data;
}
