import { ref, onUnmounted } from 'vue'
import { wsUrl } from '../services/api.js'
import { useWebSocket } from './useWebSocket.js'
import { useSessionStore } from '../stores/session.js'

const TARGET_RATE = 16000
const CHUNK_MS = 250 // spec 9: 100-500 ms chunks
const SILENCE_LEVEL = 4 // % on the level meter
const SILENCE_WARN_MS = 8000

/**
 * Teacher microphone capture (spec 4.2):
 *  - permission handling, level meter, mute/unmute,
 *  - streams 16 kHz PCM16 mono chunks to WS /ws/sessions/{id}/teacher-audio (server-side STT and/or
 *    recording) with automatic reconnect,
 *  - detects "no audio" (silent input) and warns the teacher.
 */
export function useAudio(sessionId, getTeacherToken) {
  const store = useSessionStore()
  const error = ref(null)
  const silent = ref(false)
  const pipeline = ref({ serverStt: false, recording: false, ready: false })
  const supported = typeof navigator !== 'undefined' && !!navigator.mediaDevices?.getUserMedia

  let attempt = 0 // stop() during the permission prompt cancels that start()
  let stream = null
  let ctx = null
  let analyser = null
  let processor = null
  let source = null
  let raf = 0
  let silentSince = null
  let pending = []
  let pendingSamples = 0

  const socket = useWebSocket(async () =>
    wsUrl(`/ws/sessions/${sessionId}/teacher-audio?token=${encodeURIComponent(await getTeacherToken())}`), { watchdogMs: 0 })
  socket.on('PIPELINE_READY', (p) => { pipeline.value = { ...(p ?? {}), ready: true } })

  async function start() {
    error.value = null
    if (!supported) {
      error.value = 'Ky shfletues nuk e mbështet mikrofonin.'
      return false
    }
    const mine = ++attempt
    let granted
    try {
      granted = await navigator.mediaDevices.getUserMedia({
        audio: { channelCount: 1, echoCancellation: true, noiseSuppression: true, autoGainControl: true },
        video: false,
      })
    } catch (e) {
      error.value = e.name === 'NotAllowedError'
        ? 'Leja për mikrofonin u refuzua. Lejojeni te cilësimet e shfletuesit.'
        : e.name === 'NotFoundError' ? 'Nuk u gjet asnjë mikrofon.' : `Gabim mikrofoni: ${e.message}`
      return false
    }
    if (mine !== attempt) {
      granted.getTracks().forEach(t => t.stop())
      return false
    }
    stream = granted
    ctx = new (window.AudioContext || window.webkitAudioContext)()
    source = ctx.createMediaStreamSource(stream)
    analyser = ctx.createAnalyser()
    analyser.fftSize = 512
    source.connect(analyser)

    // ScriptProcessor is deprecated but universally available and needs no extra worklet file.
    processor = ctx.createScriptProcessor(4096, 1, 1)
    processor.onaudioprocess = (e) => onAudio(e.inputBuffer.getChannelData(0), e.inputBuffer.sampleRate)
    source.connect(processor)
    const sink = ctx.createGain()
    sink.gain.value = 0
    processor.connect(sink)
    sink.connect(ctx.destination)

    stream.getAudioTracks()[0]?.addEventListener('ended', () => {
      error.value = 'Mikrofoni u shkëput.'
      stop()
    })

    store.setMicActive(true)
    socket.connect()
    monitorLevel()
    return true
  }

  function onAudio(input, inputRate) {
    // Stream only when the server uses the audio (server STT and/or recording); with the free
    // browser-STT path the microphone stays local and only recognized text is sent.
    const needed = pipeline.value.serverStt || pipeline.value.recording
    if (!needed || store.isMuted || socket.status.value !== 'CONNECTED') { pending = []; pendingSamples = 0; return }
    const pcm = downsample(input, inputRate)
    pending.push(pcm)
    pendingSamples += pcm.length
    if (pendingSamples >= (TARGET_RATE * CHUNK_MS) / 1000) {
      const out = new Int16Array(pendingSamples)
      let o = 0
      for (const p of pending) { out.set(p, o); o += p.length }
      pending = []
      pendingSamples = 0
      if (socket.bufferedAmount() < 512 * 1024) socket.send(out.buffer)
    }
  }

  function downsample(input, inputRate) {
    const ratio = inputRate / TARGET_RATE
    const length = Math.floor(input.length / ratio)
    const out = new Int16Array(length)
    for (let i = 0; i < length; i++) {
      const start = Math.floor(i * ratio)
      const end = Math.min(Math.floor((i + 1) * ratio), input.length)
      let sum = 0
      for (let j = start; j < end; j++) sum += input[j]
      const v = Math.max(-1, Math.min(1, sum / Math.max(1, end - start)))
      out[i] = v < 0 ? v * 0x8000 : v * 0x7fff
    }
    return out
  }

  function monitorLevel() {
    const data = new Uint8Array(analyser.fftSize)
    const tick = () => {
      if (!analyser) return
      analyser.getByteTimeDomainData(data)
      let sum = 0
      for (const v of data) { const d = (v - 128) / 128; sum += d * d }
      const level = Math.min(100, Math.sqrt(sum / data.length) * 300)
      store.setAudioLevel(store.isMuted ? 0 : level)
      const now = performance.now()
      if (!store.isMuted && level < SILENCE_LEVEL) {
        silentSince ??= now
        silent.value = now - silentSince > SILENCE_WARN_MS
      } else {
        silentSince = null
        silent.value = false
      }
      raf = requestAnimationFrame(tick)
    }
    raf = requestAnimationFrame(tick)
  }

  function stop() {
    attempt++
    cancelAnimationFrame(raf)
    try { processor?.disconnect(); source?.disconnect() } catch { /* noop */ }
    stream?.getTracks().forEach(t => t.stop())
    ctx?.close().catch(() => {})
    stream = ctx = analyser = processor = source = null
    pending = []
    pendingSamples = 0
    silent.value = false
    silentSince = null
    socket.disconnect()
    store.setMicActive(false)
    store.setAudioLevel(0)
  }

  onUnmounted(stop)

  return { start, stop, error, silent, supported, pipeline, connection: socket.status }
}
