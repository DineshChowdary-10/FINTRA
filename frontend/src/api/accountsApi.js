import apiClient from './client.js';

export async function listAccounts(includeArchived = false) {
  const response = await apiClient.get('/accounts', {
    params: { includeArchived },
  });
  return response.data;
}

export async function createAccount(payload) {
  const response = await apiClient.post('/accounts', payload);
  return response.data;
}

export async function updateAccount(id, payload) {
  const response = await apiClient.put(`/accounts/${id}`, payload);
  return response.data;
}

export async function archiveAccount(id) {
  const response = await apiClient.delete(`/accounts/${id}`);
  return response.data;
}
