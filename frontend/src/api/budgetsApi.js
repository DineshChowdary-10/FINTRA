import apiClient from './client.js';

export async function listBudgets(monthYear) {
  const response = await apiClient.get('/budgets', {
    params: monthYear ? { monthYear } : {},
  });
  return response.data;
}

export async function createBudget(payload) {
  const response = await apiClient.post('/budgets', payload);
  return response.data;
}

export async function updateBudget(id, payload) {
  const response = await apiClient.put(`/budgets/${id}`, payload);
  return response.data;
}

export async function deleteBudget(id) {
  await apiClient.delete(`/budgets/${id}`);
}
