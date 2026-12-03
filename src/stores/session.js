import { defineStore } from 'pinia'
import { ref, computed } from 'vue'
import { sessionApi } from '../services/sessionApi.js'
import { useWorkspaceStore } from './workspace.js'

const RUNNING = ['CREATED', 'WAITING', 'ACTIVE', 'PAUSED']

/**
 * Sessions + live transcript state. Nothing here is persisted in the browser: the backend
 * (PostgreSQL) is the source of truth, and transcripts are personal data (spec 11).
 */
export const useSessionStore = defineStore('session', () => {
  const sessions = ref([])
  const activeSessionId = ref(null)
  /** transcript segments keyed by sessionId -> array sorted by sequenceNo */
  const transcripts = ref({})
  const micActive = ref(false)
  const audioLevel = ref(0)
  const isMuted = ref(false)
  const loading = ref(false)
  const error = ref(null)

  const activeSession = computed(() => sessions.value.find(s => s.id === activeSessionId.value) ?? null)
  const activeSessions = computed(() => sessions.value.filter(s => RUNNING.includes(s.status)))
  const endedSessions = computed(() => sessions.value.filter(s => !RUNNING.includes(s.status)))

  function decorate(s) {
    if (!s) return s
    const course = useWorkspaceStore().courses.find(c => c.id === s.courseId)
    return { ...s, courseName: course?.name ?? s.courseId ?? '' }
  }

  function getSession(id) {
    return sessions.value.find(s => s.id === id) ?? null
  }

  function upsertLocal(data) {
    const decorated = decorate(data)
    const idx = sessions.value.findIndex(s => s.id === data.id)
    if (idx !== -1) sessions.value[idx] = { ...sessions.value[idx], ...decorated }
    else sessions.value.unshift(decorated)
    return getSession(data.id)
  }

  async function fetchSessions(params = {}) {
    loading.value = true
    error.value = null
    try {
      const data = await sessionApi.list(params)
      sessions.value = data.map(decorate)
      return sessions.value
    } catch (e) {
      error.value = e
      throw e
    } finally {
      loading.value = false
    }
  }

  async function fetchSession(id) {
    return upsertLocal(await sessionApi.get(id))
  }

  async function createSession(payload) {
    const created = await sessionApi.create(payload)
    return upsertLocal(created)
  }

  async function changeSessionState(id, state) {
    return upsertLocal(await sessionApi.changeState(id, state))
  }

  async function updateSession(id, patch) {
    return upsertLocal(await sessionApi.update(id, patch))
  }

  async function deleteSession(id) {
    await sessionApi.remove(id)
    sessions.value = sessions.value.filter(s => s.id !== id)
  }

  /** Applies SESSION_STATUS_CHANGED / participant-count events received over the WebSocket. */
  function applyLiveStatus(id, payload) {
    const s = getSession(id)
    if (!s || !payload) return
    if (payload.status) s.status = payload.status
    if (payload.startedAt !== undefined) s.startedAt = payload.startedAt
    if (payload.endedAt !== undefined) s.endedAt = payload.endedAt
    if (payload.participantCount != null) s.participantCount = payload.participantCount
    if (payload.studentTranscriptDownloadEnabled != null) s.studentTranscriptDownloadEnabled = payload.studentTranscriptDownloadEnabled
  }

  function setActiveSession(id) { activeSessionId.value = id }
  function setMicActive(active) { micActive.value = active }
  function setAudioLevel(level) { audioLevel.value = level }
  function setMuted(muted) { isMuted.value = muted }
  function toggleMute() { isMuted.value = !isMuted.value }

  // ---------- transcript ----------

  function getTranscript(sessionId) {
    return transcripts.value[sessionId] ?? []
  }

  /** Inserts or replaces a segment by sequence number (final replaces partial, spec 9). */
  function upsertSegment(sessionId, segment) {
    const list = transcripts.value[sessionId] ?? (transcripts.value[sessionId] = [])
    const idx = list.findIndex(s => s.id === segment.id || s.sequenceNo === segment.sequenceNo)
    if (idx !== -1) {
      const existing = list[idx]
      list[idx] = { ...existing, ...segment, translations: segment.translations?.length ? segment.translations : existing.translations }
    } else {
      list.push({ translations: [], ...segment })
      list.sort((a, b) => a.sequenceNo - b.sequenceNo)
    }
  }

  function upsertTranslation(sessionId, translation) {
    const seg = getTranscript(sessionId).find(s => s.id === translation.transcriptSegmentId)
    if (!seg) return false
    if (!seg.translations) seg.translations = []
    const existing = seg.translations.find(t => t.targetLanguage === translation.targetLanguage)
    if (existing) {
      if (existing.isFinal && !translation.isFinal) return true // never downgrade a final
      Object.assign(existing, translation)
    } else {
      seg.translations.push(translation)
    }
    return true
  }

  function setTranscript(sessionId, segments) {
    transcripts.value[sessionId] = [...segments].sort((a, b) => a.sequenceNo - b.sequenceNo)
  }

  function clearTranscript(sessionId) {
    delete transcripts.value[sessionId]
  }

  async function fetchTranscript(sessionId) {
    const segments = await sessionApi.transcript(sessionId)
    setTranscript(sessionId, segments.map(s => ({ ...s, translations: s.translations ?? [] })))
    return getTranscript(sessionId)
  }

  return {
    sessions, activeSessionId, transcripts, micActive, audioLevel, isMuted, loading, error,
    activeSession, activeSessions, endedSessions,
    getSession, upsertLocal, fetchSessions, fetchSession, createSession, changeSessionState, updateSession,
    deleteSession, applyLiveStatus, setActiveSession, setMicActive, setAudioLevel, setMuted, toggleMute,
    getTranscript, upsertSegment, upsertTranslation, setTranscript, clearTranscript, fetchTranscript,
  }
})
