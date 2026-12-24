import { parseDate } from './schedule'
export const reviewTitle = item => item.title || `${item.reviewDate} 每日复盘`
export const reviewFields = type => type === 'DAILY'
  ? [['achievements', '今日完成'], ['actualResult', '未完成事项'], ['lessons', '今日收获'], ['problems', '遇到的问题'], ['improvementPlan', '改进方向']]
  : [['background', '事件背景'], ['targetResult', '目标结果'], ['actualResult', '实际结果'], ['achievements', '做得好的地方'], ['problems', '存在的问题'], ['lessons', '经验总结'], ['improvementPlan', '改进计划']]
export function validateReview(form) {
  if (!['DAILY', 'TASK'].includes(form.reviewType)) return '请选择复盘类型'
  if (!parseDate(form.reviewDate)) return '请选择有效的复盘日期'
  if (form.reviewType === 'TASK' && !form.title?.trim()) return '请输入复盘标题'
  if ((form.title || '').length > 200) return '标题不能超过 200 字符'
  for (const [key, label] of reviewFields(form.reviewType)) if ((form[key] || '').length > 2000) return `${label}不能超过 2000 字符`
  return ''
}
export function reviewPayload(form, original = null) {
  const result = {}
  const keys = ['reviewDate', 'title', ...reviewFields(form.reviewType).map(([key]) => key)]
  if (form.reviewType === 'TASK') keys.push('taskId')
  if (!original) result.reviewType = form.reviewType
  for (const key of keys) {
    const value = form[key] || null
    if (!original || value !== (original[key] ?? null)) result[key] = value
  }
  return result
}
export function backFromReview() {
  if (getCurrentPages().length > 1) uni.navigateBack()
  else uni.switchTab({ url: '/pages/review/list' })
}
