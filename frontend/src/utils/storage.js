export const TOKEN_KEY = 'taskflow_token'
export const USER_KEY = 'taskflow_user'
export const SETTINGS_KEY = 'taskflow_settings'

// Keep a per-tab fallback when storage is blocked or its quota is exhausted.
const fallback = new Map()
function read(key) {
  if (fallback.has(key)) return fallback.get(key)
  try { return localStorage.getItem(key) } catch { return null }
}
export function getToken() { return read(TOKEN_KEY) || '' }
export function readObject(key) {
  try {
    const value = JSON.parse(read(key))
    return value && typeof value === 'object' && !Array.isArray(value) ? value : null
  } catch { return null }
}
export function store(key, value) {
  const text = key === TOKEN_KEY ? value : JSON.stringify(value)
  try {
    if (value == null) localStorage.removeItem(key)
    else localStorage.setItem(key, text)
    fallback.delete(key)
  } catch { fallback.set(key, value == null ? null : text) }
}
