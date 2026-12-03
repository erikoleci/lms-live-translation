/**
 * LMS identity of the teacher/admin using this browser.
 *
 * MVP (spec 10 "no integration necessary"): the backend runs with ZANA_AUTH_DEV_MODE=true and trusts
 * the X-Zana-User / X-Zana-Roles headers. The identity is kept in localStorage and can be changed
 * from the sidebar. With Keycloak/OIDC, store the access token here instead (token field).
 */
const KEY = 'zana.staffIdentity'
const DEFAULT = { user: 'teacher-demo', roles: ['teacher', 'admin'], token: null }

export function staffIdentity() {
  try {
    const raw = localStorage.getItem(KEY)
    return raw ? { ...DEFAULT, ...JSON.parse(raw) } : { ...DEFAULT }
  } catch {
    return { ...DEFAULT }
  }
}

export function setStaffIdentity(identity) {
  try {
    localStorage.setItem(KEY, JSON.stringify({ ...staffIdentity(), ...identity }))
  } catch { /* storage unavailable: keep defaults */ }
}
