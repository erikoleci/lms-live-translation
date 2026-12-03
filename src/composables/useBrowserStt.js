import { ref, onUnmounted } from 'vue'
import { wsUrl } from '../services/api.js'
import { useWebSocket } from './useWebSocket.js'

const STT_LOCALE = { IT: 'it-IT', EN: 'en-US', SQ: 'sq-AL' }

/**
 * Free STT path (no paid provider): the browser's Web Speech API (Chrome/Edge) recognizes the
 * teacher's speech locally and sends partial/final text to WS /ws/sessions/{id}/teacher-text,
 * where it goes through the same transcript -> translation -> TTS pipeline as server STT.
 * Used automatically when no server-side STT provider is enabled by the admin.
 */
export function useBrowserStt(sessionId, getSourceLanguage, getTeacherToken) {
  const listening = ref(false)
  const hearing = ref(false)
  const error = ref(null)
  let networkFailures = 0
  const supported = typeof window !== 'undefined' && !!(window.SpeechRecognition || window.webkitSpeechRecognition)

  let recognition = null
  let run = 0
  let lang = 'IT'
  const socket = useWebSocket(async () =>
    wsUrl(`/ws/sessions/${sessionId}/teacher-text?token=${encodeURIComponent(await getTeacherToken())}`), { watchdogMs: 0 })

  function start() {
    error.value = null
    if (!supported) {
      error.value = 'Njohja e të folurit në shfletues funksionon vetëm në Chrome/Edge. Përdorni njërin prej tyre, ose aktivizoni një STT në server (Admin → Providers).'
      return false
    }
    lang = (typeof getSourceLanguage === 'function' ? getSourceLanguage() : getSourceLanguage) || 'IT'
    socket.connect()
    listening.value = true
    begin()
    return true
  }

  function begin() {
    const Impl = window.SpeechRecognition || window.webkitSpeechRecognition
    recognition = new Impl()
    recognition.lang = STT_LOCALE[lang] || 'it-IT'
    recognition.continuous = true
    recognition.interimResults = true
    recognition.maxAlternatives = 1
    run++
    const thisRun = run

    recognition.onsoundstart = () => { hearing.value = true }
    recognition.onspeechstart = () => { hearing.value = true }
    recognition.onsoundend = () => { hearing.value = false }
    recognition.onspeechend = () => { hearing.value = false }

    recognition.onresult = (event) => {
      if (error.value) error.value = null
      networkFailures = 0
      for (let i = event.resultIndex; i < event.results.length; i++) {
        const result = event.results[i]
        const text = result[0].transcript.trim()
        if (!text) continue
        socket.send({
          utteranceId: `r${thisRun}-${i}`,
          text,
          isFinal: result.isFinal,
          sourceLanguage: lang,
          confidence: result[0].confidence || null,
        })
      }
    }
    recognition.onerror = (event) => {
      if (event.error === 'no-speech' || event.error === 'aborted') return
      if (event.error === 'network') {
        // Chrome sends audio to Google's speech service; a hiccup ends the recognizer and onend restarts it.
        networkFailures++
        if (networkFailures >= 3) error.value = 'Lidhja me shërbimin e njohjes së zërit po dështon. Kontrolloni internetin; po riprovohet automatikisht…'
        return
      }
      if (event.error === 'audio-capture') {
        error.value = 'Mikrofoni është i zënë nga një aplikacion tjetër ose nuk u gjet.'
        return
      }
      if (event.error === 'not-allowed' || event.error === 'service-not-allowed') {
        error.value = 'Shfletuesi nuk lejon njohjen e të folurit (leje mikrofoni ose HTTPS).'
        listening.value = false
        return
      }
      if (event.error === 'language-not-supported') {
        error.value = `Shfletuesi nuk e njeh gjuhën ${recognition.lang}. Provoni Chrome ose një STT në server.`
        listening.value = false
        return
      }
      error.value = `Gabim në njohjen e të folurit: ${event.error}`
    }
    // Chrome stops after silence/network hiccups; restart while the teacher is still live.
    recognition.onend = () => {
      hearing.value = false
      if (!listening.value) return
      const delay = networkFailures ? Math.min(500 * 2 ** networkFailures, 8000) : 0
      setTimeout(() => {
        if (!listening.value) return
        try { begin() } catch { setTimeout(() => listening.value && begin(), 500) }
      }, delay)
    }
    recognition.start()
  }

  /** Pause recognition without closing the channel (mute / session paused). */
  function pause() {
    listening.value = false
    try { recognition?.stop() } catch { /* noop */ }
  }

  function resume() {
    if (listening.value || !supported) return
    listening.value = true
    begin()
  }

  function stop() {
    pause()
    recognition = null
    socket.disconnect()
  }

  onUnmounted(stop)

  return { start, stop, pause, resume, listening, hearing, error, supported, connection: socket.status }
}
