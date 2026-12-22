import axios from 'axios'
import { readLogin } from './loginStorage.js'

/**
 * REST base URL. Empty = same origin (frontend served by Quarkus, or the Vite dev proxy).
 * Set VITE_API_BASE_URL when the frontend is hosted separately (e.g. Vercel).
 */
export const API_BASE = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/$/, '')

function createClient() {
  return axios.create({ baseURL: API_BASE, headers: { 'Content-Type': 'application/json' } })
}

let onSignedOut = () => {}
/** Called once the server no longer accepts the login (expired, disabled account, password reset). */
export function whenSignedOut(callback) { onSignedOut = callback }

/** Staff calls: carry the login token. */
export const staffApi = createClient()
staffApi.interceptors.request.use((config) => {
  const token = readLogin()?.token
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})
staffApi.interceptors.response.use(undefined, (error) => {
  if (error?.response?.status === 401 && readLogin() && !error.config?.url?.endsWith('/auth/login')) onSignedOut()
  return Promise.reject(error)
})

/** Student calls: anonymous; the participant proves itself with its join token. */
export const publicApi = createClient()

/** ws(s)://host + path, derived from the API base or the current page. */
export function wsUrl(path) {
  const explicit = (import.meta.env.VITE_WS_BASE_URL || '').replace(/\/$/, '')
  if (explicit) return `${explicit}${path}`
  if (API_BASE) return `${API_BASE.replace(/^http/, 'ws')}${path}`
  const proto = window.location.protocol === 'https:' ? 'wss:' : 'ws:'
  return `${proto}//${window.location.host}${path}`
}

/** Absolute URL for links the browser opens itself (audio, downloads). */
export function absoluteUrl(path) {
  return `${API_BASE}${path}`
}

/** Normalizes axios errors into a small, UI-friendly message. */
export function apiErrorMessage(error, fallback = 'Diçka shkoi keq. Provoni përsëri.') {
  if (error?.response) return error.response.data?.error || fallback
  return error?.request ? 'Serveri nuk po përgjigjet. Kontrolloni internetin dhe provoni përsëri.' : fallback
}

/** Downloads a file from an authenticated endpoint (headers can't be sent by <a href>). */
export async function downloadWith(client, path, fallbackName, headers = {}) {
  const res = await client.get(path, { responseType: 'blob', headers })
  const disposition = res.headers['content-disposition'] || ''
  const match = /filename="?([^"]+)"?/.exec(disposition)
  const a = document.createElement('a')
  a.href = URL.createObjectURL(res.data)
  a.download = match ? match[1] : fallbackName
  a.click()
  setTimeout(() => URL.revokeObjectURL(a.href), 5000)
}
