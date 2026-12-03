import { defineStore } from 'pinia'
import { ref } from 'vue'
import { participantApi } from '../services/participantApi.js'

const STORAGE_KEY = 'zana.participant'

/**
 * The student's own participation. Kept in sessionStorage (this tab only) so a page reload
 * reconnects to the same session with the same join token instead of joining twice.
 */
export const useParticipantStore = defineStore('participant', () => {
  const currentParticipant = ref(load())

  function load() {
    try {
      const raw = sessionStorage.getItem(STORAGE_KEY)
      return raw ? JSON.parse(raw) : null
    } catch {
      return null
    }
  }

  function save() {
    try {
      if (currentParticipant.value) sessionStorage.setItem(STORAGE_KEY, JSON.stringify(currentParticipant.value))
      else sessionStorage.removeItem(STORAGE_KEY)
    } catch { /* ignore */ }
  }

  async function joinSession(sessionId, { name, language, audioEnabled = false, voiceCode = null, consentAccepted }) {
    const p = await participantApi.join(sessionId, {
      targetLanguage: language,
      anonymousName: name || undefined,
      audioEnabled,
      voiceCode,
      consentAccepted,
    })
    currentParticipant.value = {
      id: p.id,
      sessionId: p.sessionId,
      displayName: p.displayName,
      targetLanguage: p.targetLanguage,
      audioEnabled: p.audioEnabled,
      voiceCode: p.voiceCode,
      joinToken: p.joinToken,
      joinedAt: p.joinedAt,
    }
    save()
    return currentParticipant.value
  }

  function forSession(sessionId) {
    return currentParticipant.value?.sessionId === sessionId ? currentParticipant.value : null
  }

  /** Persists language/audio/voice changes (spec 9: TTS only for languages students request). */
  async function persistPreferences(prefs) {
    const p = currentParticipant.value
    if (!p) return null
    const updated = await participantApi.updatePreferences(p.sessionId, p.id, prefs, p.joinToken)
    Object.assign(p, {
      targetLanguage: updated.targetLanguage,
      audioEnabled: updated.audioEnabled,
      voiceCode: updated.voiceCode,
    })
    save()
    return p
  }

  async function leaveSession() {
    const p = currentParticipant.value
    currentParticipant.value = null
    save()
    if (p) {
      try {
        await participantApi.leave(p.sessionId, p.id, p.joinToken)
      } catch { /* already gone */ }
    }
  }

  function forget() {
    currentParticipant.value = null
    save()
  }

  return { currentParticipant, joinSession, forSession, persistPreferences, leaveSession, forget }
})
