import { readFile } from 'node:fs/promises'
import test from 'node:test'
import assert from 'node:assert/strict'

const source = await readFile(new URL('../utils/schedule.js', import.meta.url), 'utf8')
const { parseDate, addDays, weekStart, weekDates, shiftPeriod, monthCells } = await import(`data:text/javascript;base64,${Buffer.from(source).toString('base64')}`)

test('date-only validation rejects normalized invalid dates and unsupported years', () => {
  for (const value of ['2030-02-29', '2032-02-30', '2030-4-15', '', null, '0999-12-31', '10000-01-01']) assert.equal(parseDate(value), null)
  assert.ok(parseDate('2032-02-29'))
  assert.ok(parseDate('1000-01-01'))
  assert.ok(parseDate('9999-12-31'))
})
test('day and week navigation crosses month/year boundaries without timezone drift', () => {
  assert.equal(addDays('2030-12-31', 1), '2031-01-01')
  assert.equal(addDays('2032-03-01', -1), '2032-02-29')
  assert.equal(weekStart('2031-01-01'), '2030-12-30')
  assert.equal(weekStart('2026-12-27'), '2026-12-21')
  assert.equal(shiftPeriod('2030-12-30', 'WEEK', 1), '2031-01-06')
  assert.equal(addDays('9999-12-31', 1), null)
  assert.equal(addDays('1000-01-01', -1), null)
  for (const value of ['1000-01-01', '9999-12-31']) {
    const dates = weekDates(value)
    assert.equal(dates.length, 7)
    assert.ok(dates.includes(value))
    dates.forEach((date, index) => { if (date) assert.equal((parseDate(date).getUTCDay() + 6) % 7, index) })
  }
})
test('month navigation clamps month-end and preserves the selected day otherwise', () => {
  assert.equal(shiftPeriod('2032-01-31', 'MONTH', 1), '2032-02-29')
  assert.equal(shiftPeriod('2030-03-31', 'MONTH', -1), '2030-02-28')
  assert.equal(shiftPeriod('2030-12-15', 'MONTH', 1), '2031-01-15')
  assert.equal(shiftPeriod('9999-12-15', 'MONTH', 1), null)
  assert.equal(shiftPeriod('1000-01-15', 'MONTH', -1), null)
})
test('month grid aligns Monday columns, includes every day once and pads full rows', () => {
  for (const value of ['2032-02-15', '2026-12-22', '1000-01-01', '9999-12-31']) {
    const cells = monthCells(value), dates = cells.filter(Boolean)
    assert.equal(cells.length % 7, 0)
    assert.equal(new Set(dates).size, dates.length)
    assert.equal(dates[0], `${value.slice(0, 7)}-01`)
    for (const date of dates) assert.equal(cells.indexOf(date) % 7, (parseDate(date).getUTCDay() + 6) % 7)
  }
  assert.equal(monthCells('2032-02-15').filter(Boolean).length, 29)
  assert.equal(monthCells('2026-12-22').filter(Boolean).length, 31)
})
