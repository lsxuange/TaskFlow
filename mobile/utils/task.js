export const statuses = [
  { value: 'TODO', label: '待处理' },
  { value: 'IN_PROGRESS', label: '进行中' },
  { value: 'DONE', label: '已完成' }
]
export const priorities = [
  { value: 'URGENT', label: '紧急' },
  { value: 'HIGH', label: '高' },
  { value: 'MEDIUM', label: '中' },
  { value: 'LOW', label: '低' }
]
export const statusLabel = (value) => statuses.find((item) => item.value === value)?.label || value
export const priorityLabel = (value) => priorities.find((item) => item.value === value)?.label || value
export const todayShanghai = () => new Date(Date.now() + 8 * 60 * 60 * 1000).toISOString().slice(0, 10)
export const isOverdue = (task) => task.status !== 'DONE' && task.deadline && task.deadline < todayShanghai()
export const confirmAction = (title, content) => new Promise((resolve) => {
  uni.showModal({ title, content, success: (result) => resolve(result.confirm), fail: () => resolve(false) })
})
export const selectPriority = () => new Promise((resolve) => {
  uni.showActionSheet({
    itemList: priorities.map((item) => `${item.label}优先级`),
    success: ({ tapIndex }) => resolve(priorities[tapIndex].value),
    fail: () => resolve(null)
  })
})
export function validateTask(form, original = null, today = todayShanghai()) {
  const errors = {}
  if (!form.title?.trim() || form.title.length > 200) errors.title = '请输入 1~200 字符的任务名称'
  if ((form.description || '').length > 2000) errors.description = '任务描述不能超过 2000 字符'
  if ((form.attentionNotes || '').length > 2000) errors.attentionNotes = '注意事项不能超过 2000 字符'
  if (!priorities.some((item) => item.value === form.priority)) errors.priority = '请选择有效的优先级'
  if (form.planDate && form.deadline && form.deadline < form.planDate) errors.deadline = '截止日期不能早于计划日期'
  if (form.reminderDate && form.deadline && form.reminderDate > form.deadline) errors.reminderDate = '提醒日期不能晚于截止日期'
  if (form.reminderDate && form.reminderDate !== original?.reminderDate && form.reminderDate < today) errors.reminderDate = '提醒日期不能早于今日'
  return errors
}
// PATCH sends changed values only; empty optional controls explicitly clear the field.
export function taskPayload(form, original = null) {
  const result = {}
  for (const field of ['title', 'description', 'attentionNotes', 'categoryId', 'priority', 'planDate', 'deadline', 'reminderDate']) {
    const value = ['title', 'priority'].includes(field) ? form[field] : (form[field] || null)
    if (!original || value !== (original[field] ?? null)) result[field] = value
  }
  return result
}
