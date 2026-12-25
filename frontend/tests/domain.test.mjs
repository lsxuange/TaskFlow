import { test } from 'node:test'
import assert from 'node:assert/strict'
import { monthCells, weekDates, shiftPeriod, parseDate } from '../src/utils/schedule.js'
import { reviewPayload, validateReview } from '../src/utils/review.js'
import { taskPayload, validateTask } from '../src/utils/task.js'

test('日历：跨年、闰年、月末和边界周', () => {
  assert.equal(parseDate('2025-02-29'), null)
  assert.equal(shiftPeriod('2024-01-31', 'MONTH', 1), '2024-02-29')
  assert.equal(shiftPeriod('2025-12-31', 'DAY', 1), '2026-01-01')
  assert.equal(monthCells('2024-02-01').filter(Boolean).length, 29)
  assert.equal(weekDates('9999-12-31').at(-1), null)
})
test('任务：保留旧提醒、检查新提醒和日期顺序、可选项清空传 null', () => {
  const task = { title: '整理清单', priority: 'HIGH', planDate: '2026-01-10', reminderDate: '2026-01-01' }
  assert.deepEqual(validateTask(task, task, '2026-01-10'), {})
  assert.ok(validateTask(task, null, '2026-01-10').reminderDate)
  assert.ok(validateTask({ ...task, deadline: '2026-01-09' }).deadline)
  assert.deepEqual(taskPayload({ ...task, reminderDate: '' }, task), { reminderDate: null })
})
test('复盘：按类型校验标题，更新不重复提交不变字段', () => {
  const item = { reviewType: 'TASK', reviewDate: '2026-01-10', taskId: 3, title: '进度回顾' }
  assert.ok(validateReview({ ...item, title: '' }))
  assert.equal(validateReview({ ...item, reviewType: 'DAILY', title: '' }), '')
  assert.deepEqual(reviewPayload({ ...item, taskId: null }, item), { taskId: null })
})
