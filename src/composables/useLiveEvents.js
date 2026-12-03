import { wsUrl } from '../services/api.js'
import { useWebSocket } from './useWebSocket.js'
import { useSessionStore } from '../stores/session.js'

/**
 * Subscribes to WS /ws/sessions/{id}/student (spec 6.2) and feeds every event type into the
 * session store. Used by the student caption view (join token) and the teacher's live view
 * (teacher token). Extra callbacks: onTts(payload), onError(payload), onEnded().
 */
export function useLiveEvents(sessionId, getToken, { onTts, onError, onEnded, onStatus } = {}) {
  const store = useSessionStore()
  const socket = useWebSocket(async () => {
    const token = await getToken()
    return wsUrl(`/ws/sessions/${sessionId}/student?token=${encodeURIComponent(token ?? '')}`)
  })

  const pendingTranslations = []

  function applyTranscript(p) {
    store.upsertSegment(sessionId, {
      id: p.segmentId,
      sessionId,
      sequenceNo: p.sequenceNo,
      sourceLanguage: p.sourceLanguage,
      originalText: p.text,
      isFinal: !!p.isFinal,
      confidence: p.confidence ?? null,
      startOffsetMs: p.startOffsetMs ?? 0,
      endOffsetMs: p.endOffsetMs ?? null,
      createdAt: p.timestamp ?? new Date().toISOString(),
    })
    // translations that raced ahead of their segment
    for (let i = pendingTranslations.length - 1; i >= 0; i--) {
      if (store.upsertTranslation(sessionId, pendingTranslations[i])) pendingTranslations.splice(i, 1)
    }
  }

  function applyTranslation(p) {
    const t = {
      id: p.translationId ?? `${p.transcriptSegmentId}-${p.targetLanguage}`,
      transcriptSegmentId: p.transcriptSegmentId,
      targetLanguage: p.targetLanguage,
      translatedText: p.text,
      isFinal: !!p.isFinal,
    }
    if (!store.upsertTranslation(sessionId, t)) {
      pendingTranslations.push(t)
      if (pendingTranslations.length > 50) pendingTranslations.shift()
    }
  }

  socket.on('TRANSCRIPT_PARTIAL', applyTranscript)
  socket.on('TRANSCRIPT_FINAL', applyTranscript)
  socket.on('TRANSLATION_PARTIAL', applyTranslation)
  socket.on('TRANSLATION_FINAL', applyTranslation)
  socket.on('TTS_AUDIO_CHUNK_READY', (p) => onTts?.(p))
  socket.on('ERROR', (p) => onError?.(p))
  socket.on('PARTICIPANT_JOINED', (p) => store.applyLiveStatus(sessionId, p))
  socket.on('PARTICIPANT_LEFT', (p) => store.applyLiveStatus(sessionId, p))
  socket.on('SESSION_STATUS_CHANGED', (p) => {
    store.applyLiveStatus(sessionId, p)
    onStatus?.(p)
    if (['ENDED', 'EXPIRED', 'FAILED'].includes(p?.status)) onEnded?.(p.status)
  })
  socket.on('__ended', () => onEnded?.('ENDED'))

  return socket
}
