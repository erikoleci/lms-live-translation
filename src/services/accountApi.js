import { staffApi } from './api.js'

const data = (r) => r.data

export const authApi = {
  login: (email, password) => staffApi.post('/api/auth/login', { email, password }).then(data),
  me: () => staffApi.get('/api/auth/me').then(data),
  changePassword: (currentPassword, newPassword) =>
    staffApi.post('/api/auth/change-password', { currentPassword, newPassword }).then(data),
}

/** Superadmin gets admins + teachers, an admin gets its own teachers. */
export const usersApi = {
  list: () => staffApi.get('/api/users').then(data),
  /** Resolves to { user, temporaryPassword }. */
  create: (payload) => staffApi.post('/api/users', payload).then(data),
  update: (id, patch) => staffApi.patch(`/api/users/${id}`, patch).then(data),
  resetPassword: (id) => staffApi.post(`/api/users/${id}/reset-password`).then(data),
  remove: (id) => staffApi.delete(`/api/users/${id}`),
}
