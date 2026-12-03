import axios from 'axios'
import { staffIdentity } from './identity.js'

/**
 * REST base URL. Empty = same origin (frontend served by Quarkus, or the Vite dev proxy).
 * Set VITE_API_BASE_URL when the frontend is hosted separately (e.g. Vercel).
 */
export const API_BASE = (import.meta.env.VITE_API_BASE_URL || '').replace(/\/$/, '')

function createClient() {
  return axios.create({ baseURL: API_BASE, headers: { 'Content-Type': 'application/json' } })
}

/** Teacher/admin calls: carry the LMS identity (dev headers today, Keycloak bearer token with OIDC). */
export const staffApi = createClient()
staffApi.interceptors.request.use((config) => {
  const id = staffIdentity()
  if (id.token) config.headers.Authorization = `Bearer ${id.token}`
  else if (id.user) {
    config.headers['X-Zana-User'] = id.user
    config.headers['X-Zana-Roles'] = id.roles.join(',')
  }
  return config
})

/** Student calls: anonymous; the participant proves itself with its join token. */
export const publicApi = createClient()

/** Backwards-compatible default export used by older modules. */
export const api = staffApi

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
  return error?.response?.data?.error || error?.message || fallback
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
