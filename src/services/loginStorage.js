/** Keeps the staff login ({ token, user }) on this device. */
const KEY = 'zana.login'
let memory = null

export function readLogin() {
  try {
    const raw = localStorage.getItem(KEY)
    return raw ? JSON.parse(raw) : null
  } catch {
    return memory
  }
}

export function writeLogin(login) {
  memory = login
  try {
    localStorage.setItem(KEY, JSON.stringify(login))
  } catch { /* storage blocked: the login lasts until the page is closed */ }
}

export function clearLogin() {
  memory = null
  try {
    localStorage.removeItem(KEY)
  } catch { /* nothing stored */ }
}
