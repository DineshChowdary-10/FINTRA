import apiClient from './client.js';

export async function listTransactions(filters = {}) {
  const params = {};
  if (filters.type) params.type = filters.type;
  if (filters.accountId) params.accountId = filters.accountId;
  if (filters.categoryId) params.categoryId = filters.categoryId;
  if (filters.startDate) params.startDate = filters.startDate;
  if (filters.endDate) params.endDate = filters.endDate;
  if (typeof filters.page === 'number') params.page = filters.page;
  if (typeof filters.size === 'number') params.size = filters.size;

  const response = await apiClient.get('/transactions', { params });
  return response.data;
}

export async function createTransaction(payload) {
  const response = await apiClient.post('/transactions', payload);
  return response.data;
}

export async function updateTransaction(id, payload) {
  const response = await apiClient.put(`/transactions/${id}`, payload);
  return response.data;
}

export async function deleteTransaction(id) {
  await apiClient.delete(`/transactions/${id}`);
}
