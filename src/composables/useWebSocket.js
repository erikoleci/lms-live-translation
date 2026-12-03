import { ref, onUnmounted, getCurrentInstance } from 'vue'

/**
 * WebSocket with automatic reconnect (exponential backoff), heartbeat watchdog and
 * {event, payload} message dispatch. `url` may be a function so a fresh token is used
 * on every (re)connect.
 *
 * status: CONNECTING | CONNECTED | RECONNECTING | DISCONNECTED | UNAUTHORIZED
 */
export function useWebSocket(url, { binaryType = 'arraybuffer', watchdogMs = 45000 } = {}) {
  const status = ref('DISCONNECTED')
  const handlers = new Map()
  let ws = null
  let retryTimer = null
  let watchdog = null
  let attempts = 0
  let wanted = false

  function on(event, handler) {
    if (!handlers.has(event)) handlers.set(event, new Set())
    handlers.get(event).add(handler)
    return () => handlers.get(event)?.delete(handler)
  }

  function emit(event, payload) {
    handlers.get(event)?.forEach(h => {
      try { h(payload) } catch (e) { console.error('[ws] handler error', e) }
    })
    handlers.get('*')?.forEach(h => h(event, payload))
  }

  function kick() {
    clearTimeout(watchdog)
    if (watchdogMs) watchdog = setTimeout(() => { try { ws?.close(4000, 'watchdog') } catch { /* noop */ } }, watchdogMs)
  }

  async function connect() {
    wanted = true
    if (ws && (ws.readyState === WebSocket.OPEN || ws.readyState === WebSocket.CONNECTING)) return
    status.value = attempts > 0 ? 'RECONNECTING' : 'CONNECTING'
    let target
    try {
      target = typeof url === 'function' ? await url() : url
    } catch (e) {
      status.value = 'DISCONNECTED'
      scheduleRetry()
      return
    }
    if (!wanted) return
    const socket = new WebSocket(target)
    socket.binaryType = binaryType
    ws = socket
    socket.onopen = () => {
      if (ws !== socket) return
      attempts = 0
      status.value = 'CONNECTED'
      kick()
      emit('__open')
    }
    socket.onmessage = (e) => {
      kick()
      if (typeof e.data !== 'string') return
      try {
        const msg = JSON.parse(e.data)
        if (msg?.event) emit(msg.event, msg.payload)
      } catch { /* ignore malformed */ }
    }
    socket.onclose = (e) => {
      if (ws !== socket) return
      clearTimeout(watchdog)
      ws = null
      if (e.code === 4401) {
        status.value = 'UNAUTHORIZED'
        emit('__unauthorized')
        return
      }
      if (e.code === 4000 && e.reason?.startsWith('session')) {
        status.value = 'DISCONNECTED'
        emit('__ended')
        return
      }
      status.value = wanted ? 'RECONNECTING' : 'DISCONNECTED'
      emit('__close', e)
      if (wanted) scheduleRetry()
    }
    socket.onerror = () => { /* onclose follows */ }
  }

  function scheduleRetry() {
    clearTimeout(retryTimer)
    attempts++
    const delay = Math.min(1000 * 2 ** Math.min(attempts - 1, 5), 30000) + Math.random() * 500
    retryTimer = setTimeout(connect, delay)
  }

  function send(data) {
    if (ws?.readyState === WebSocket.OPEN) {
      ws.send(typeof data === 'string' || data instanceof ArrayBuffer || ArrayBuffer.isView(data) ? data : JSON.stringify(data))
      return true
    }
    return false
  }

  function bufferedAmount() {
    return ws?.bufferedAmount ?? 0
  }

  function disconnect() {
    wanted = false
    clearTimeout(retryTimer)
    clearTimeout(watchdog)
    const s = ws
    ws = null
    try { s?.close(1000, 'client') } catch { /* noop */ }
    status.value = 'DISCONNECTED'
  }

  if (getCurrentInstance()) onUnmounted(disconnect)

  return { status, connect, disconnect, send, on, bufferedAmount }
}
