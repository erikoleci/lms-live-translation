import { staffApi } from './api.js'

/** AiProviderResource + admin endpoints (spec 6.1, 12). Admin role required. */
export const providerApi = {
  list: () => staffApi.get('/api/ai-providers').then(r => r.data),
  create: (payload) => staffApi.post('/api/ai-providers', payload).then(r => r.data),
  update: (id, patch) => staffApi.patch(`/api/ai-providers/${id}`, patch).then(r => r.data),
  disable: (id) => staffApi.delete(`/api/ai-providers/${id}`),
  remove: (id) => staffApi.delete(`/api/ai-providers/${id}`, { params: { hard: true } }),
}

export const adminApi = {
  settings: () => staffApi.get('/api/admin/settings').then(r => r.data),
  updateSettings: (patch) => staffApi.patch('/api/admin/settings', patch).then(r => r.data),
  usage: (days = 30) => staffApi.get('/api/admin/usage', { params: { days } }).then(r => r.data),
  liveSessions: () => staffApi.get('/api/admin/live-sessions').then(r => r.data),
}

export const configApi = {
  get: () => staffApi.get('/api/config').then(r => r.data),
}
