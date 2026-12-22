const LOCALE = 'sq-AL'
const MONTHS = ['jan', 'shk', 'mar', 'pri', 'maj', 'qer', 'korr', 'gush', 'sht', 'tet', 'nën', 'dhj']

/** 135 -> "2 orë 15 min" */
export function formatMinutes(total) {
  const minutes = Math.round(total ?? 0)
  const hours = Math.floor(minutes / 60)
  if (!hours) return `${minutes} min`
  return minutes % 60 ? `${hours} orë ${minutes % 60} min` : `${hours} orë`
}

/** "22 dhj, 14:37", with the year when it isn't this one. */
export function formatDateTime(iso) {
  if (!iso) return '–'
  const d = new Date(iso)
  const year = d.getFullYear() === new Date().getFullYear() ? '' : ` ${d.getFullYear()}`
  return `${d.getDate()} ${MONTHS[d.getMonth()]}${year}, ${d.toLocaleTimeString(LOCALE, { hour: '2-digit', minute: '2-digit', hour12: false })}`
}

/** Live minutes of one session so far. */
export function sessionMinutes(s) {
  if (!s?.startedAt) return 0
  return Math.max(0, (new Date(s.endedAt ?? Date.now()) - new Date(s.startedAt)) / 60000)
}

export const isRunning = (s) => ['ACTIVE', 'PAUSED'].includes(s.status)
export const isWaiting = (s) => ['CREATED', 'WAITING'].includes(s.status)
export const isEnded = (s) => !isRunning(s) && !isWaiting(s)

export function joinUrl(code) {
  return `${window.location.origin}${window.location.pathname}#/student/join/${code}`
}
