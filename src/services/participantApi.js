import { publicApi } from './api.js'

const auth = (token) => (token ? { headers: { 'X-Participant-Token': token } } : {})

/** ParticipantResource (spec 6.1 "Join / Access"). Students authenticate with their join token. */
export const participantApi = {
  /** payload: { targetLanguage, anonymousName, audioEnabled, voiceCode, consentAccepted } */
  join: (sessionId, payload) => publicApi.post(`/api/sessions/${sessionId}/participants`, payload).then(r => r.data),
  get: (sessionId, participantId, token) =>
    publicApi.get(`/api/sessions/${sessionId}/participants/${participantId}`, auth(token)).then(r => r.data),
  updatePreferences: (sessionId, participantId, patch, token) =>
    publicApi.patch(`/api/sessions/${sessionId}/participants/${participantId}`, patch, auth(token)).then(r => r.data),
  leave: (sessionId, participantId, token) =>
    publicApi.delete(`/api/sessions/${sessionId}/participants/${participantId}`, auth(token)),
  transcript: (sessionId, token) =>
    publicApi.get(`/api/sessions/${sessionId}/transcript`, auth(token)).then(r => r.data),
}
