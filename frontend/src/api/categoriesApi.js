import apiClient from './client.js';

export async function listCategories(type) {
  const response = await apiClient.get('/categories', {
    params: type ? { type } : {},
  });
  return response.data;
}

export async function createCategory(payload) {
  const response = await apiClient.post('/categories', payload);
  return response.data;
}

export async function updateCategory(id, payload) {
  const response = await apiClient.put(`/categories/${id}`, payload);
  return response.data;
}

export async function deleteCategory(id) {
  await apiClient.delete(`/categories/${id}`);
}
