// Date-only arithmetic uses UTC so the device timezone cannot shift calendar days.
export function parseDate(value) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(value || '')) return null
  const date = new Date(`${value}T00:00:00Z`)
  return !Number.isNaN(date.getTime()) && date.toISOString().slice(0, 10) === value && value >= '1000-01-01' && value <= '9999-12-31' ? date : null
}
export const formatDate = (date) => date.toISOString().slice(0, 10)
export function addDays(value, amount) {
  const date = parseDate(value)
  if (!date) return null
  date.setUTCDate(date.getUTCDate() + amount)
  return date.getUTCFullYear() >= 1000 && date.getUTCFullYear() <= 9999 ? formatDate(date) : null
}
export function weekStart(value) {
  const date = parseDate(value)
  return date ? addDays(value, -((date.getUTCDay() + 6) % 7)) : null
}
export function weekDates(value) {
  const date = parseDate(value)
  if (!date) return []
  date.setUTCDate(date.getUTCDate() - ((date.getUTCDay() + 6) % 7))
  return Array.from({ length: 7 }, (_, index) => {
    const day = new Date(date.getTime()); day.setUTCDate(day.getUTCDate() + index)
    return day.getUTCFullYear() >= 1000 && day.getUTCFullYear() <= 9999 ? formatDate(day) : null
  })
}
export function shiftPeriod(value, view, amount) {
  if (view !== 'MONTH') return addDays(value, amount * (view === 'WEEK' ? 7 : 1))
  const date = parseDate(value)
  if (!date) return null
  const day = date.getUTCDate()
  date.setUTCDate(1); date.setUTCMonth(date.getUTCMonth() + amount)
  const end = new Date(date.getTime()); end.setUTCMonth(end.getUTCMonth() + 1); end.setUTCDate(0)
  date.setUTCDate(Math.min(day, end.getUTCDate()))
  return date.getUTCFullYear() >= 1000 && date.getUTCFullYear() <= 9999 ? formatDate(date) : null
}
export function monthCells(value) {
  const date = parseDate(value)
  if (!date) return []
  date.setUTCDate(1)
  const padding = (date.getUTCDay() + 6) % 7
  const end = new Date(date.getTime()); end.setUTCMonth(end.getUTCMonth() + 1); end.setUTCDate(0)
  const cells = Array.from({ length: padding }, () => null)
  for (let day = 1; day <= end.getUTCDate(); day++) {
    date.setUTCDate(day); cells.push(formatDate(date))
  }
  while (cells.length % 7) cells.push(null)
  return cells
}
