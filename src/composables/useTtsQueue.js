import { ref, onUnmounted } from 'vue'
import { absoluteUrl } from '../services/api.js'

const MAX_QUEUE = 4 // stay live: if we fall this far behind, drop the oldest clips

/**
 * Per-student audio queue for translated speech (spec 4.5 / 9): plays TTS chunks one at a
 * time in sequence order, never overlapping, with play/pause.
 */
export function useTtsQueue(getToken) {
  const playing = ref(false)
  const paused = ref(false)
  const queueLength = ref(0)
  const lastError = ref(null)
  const audio = typeof Audio !== 'undefined' ? new Audio() : null
  let queue = []
  const seen = new Set()

  if (audio) {
    audio.addEventListener('ended', next)
    audio.addEventListener('error', () => { lastError.value = 'Audio nuk u luajt'; next() })
  }

  function enqueue(chunk) {
    if (!audio || seen.has(chunk.chunkId)) return
    seen.add(chunk.chunkId)
    queue.push(chunk)
    queue.sort((a, b) => a.sequenceNo - b.sequenceNo)
    while (queue.length > MAX_QUEUE) queue.shift()
    queueLength.value = queue.length
    if (!playing.value && !paused.value) next()
  }

  function next() {
    const chunk = queue.shift()
    queueLength.value = queue.length
    if (!chunk) { playing.value = false; return }
    playing.value = true
    audio.src = absoluteUrl(`${chunk.url}?token=${encodeURIComponent(getToken() ?? '')}`)
    audio.play().catch((e) => {
      // autoplay blocked until the user interacts; keep the clip and wait for "play"
      lastError.value = e?.name === 'NotAllowedError' ? 'Shtypni "Luaj" për të lejuar audion.' : 'Audio nuk u luajt'
      queue.unshift(chunk)
      queueLength.value = queue.length
      playing.value = false
      paused.value = true
    })
  }

  function pause() {
    paused.value = true
    audio?.pause()
  }

  function play() {
    paused.value = false
    lastError.value = null
    if (audio?.src && audio.paused && !audio.ended && playing.value) audio.play().catch(() => {})
    else if (!playing.value) next()
  }

  function clear() {
    queue = []
    queueLength.value = 0
    playing.value = false
    if (audio) { audio.pause(); audio.removeAttribute('src') }
  }

  /** Call from a click handler so the browser allows later automatic playback. */
  function unlock() {
    if (!audio || playing.value) return
    audio.src = 'data:audio/wav;base64,UklGRiQAAABXQVZFZm10IBAAAAABAAEAQB8AAEAfAAABAAgAZGF0YQAAAAA='
    audio.play().catch(() => {})
  }

  onUnmounted(clear)

  return { enqueue, play, pause, clear, unlock, playing, paused, queueLength, lastError }
}
