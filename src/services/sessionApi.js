import { staffApi, publicApi, absoluteUrl } from './api.js'

/** SessionResource (spec 6.1 "Sessions", "Session State", "QR Code", "Transcript", "Recording"). */
export const sessionApi = {
  create: (payload) => staffApi.post('/api/sessions', payload).then(r => r.data),
  list: (params = {}) => staffApi.get('/api/sessions', { params }).then(r => r.data),
  get: (id) => staffApi.get(`/api/sessions/${id}`).then(r => r.data),
  update: (id, patch) => staffApi.patch(`/api/sessions/${id}`, patch).then(r => r.data),
  remove: (id) => staffApi.delete(`/api/sessions/${id}`),

  /** state: CREATED | WAITING | ACTIVE | PAUSED | ENDED | EXPIRED | FAILED */
  changeState: (id, state) => staffApi.patch(`/api/sessions/${id}/state`, { state }).then(r => r.data),

  wsToken: (id) => staffApi.get(`/api/sessions/${id}/ws-token`).then(r => r.data),

  joinInfo: (id) => publicApi.get(`/api/sessions/${id}/join-info`).then(r => r.data),
  joinInfoByCode: (code) => publicApi.get(`/api/sessions/by-code/${encodeURIComponent(code)}`).then(r => r.data),

  qrImageUrl: (id, baseUrl) => absoluteUrl(`/api/sessions/${id}/qr-code${baseUrl ? `?baseUrl=${encodeURIComponent(baseUrl)}` : ''}`),
  qrPayload: (id, baseUrl) => publicApi.get(`/api/sessions/${id}/qr-code/payload`, { params: baseUrl ? { baseUrl } : {} }).then(r => r.data),

  transcript: (id) => staffApi.get(`/api/sessions/${id}/transcript`).then(r => r.data),
  translations: (id, language) => staffApi.get(`/api/sessions/${id}/translations`, { params: language ? { language } : {} }).then(r => r.data),

  recordingMeta: (id) => staffApi.get(`/api/sessions/${id}/recording`, { params: { meta: true } }).then(r => r.data),
  deleteRecording: (id) => staffApi.delete(`/api/sessions/${id}/recording`),
  updateRecording: (id, retentionUntil) => staffApi.patch(`/api/sessions/${id}/recording`, { retentionUntil }).then(r => r.data),
}
