<template>
  <AppHeader />
  <div class="detail-page tf-page">
    <div class="tf-heading"><span class="tf-title">任务详情</span><TfAction class="tf-link" @click="back">返回</TfAction></div>
    <EmptyState v-if="error" title="无法加载任务" :description="error" action="重试" error @action="load" />
    <div v-else-if="loading && !task" class="loading">正在加载任务…</div>
    <template v-else-if="task">
      <div class="info-card tf-card overview">
        <div class="tags"><TaskTag :value="task.status" /><TaskTag :value="task.priority" type="priority" :clickable="!busy" @click="changePriority" /></div>
        <span class="task-title">{{ task.title }}</span><span class="category">{{ task.categoryName || '无分类' }}</span>
        <div class="top-actions">
          <TfAction :disabled="busy" @click="edit">编辑任务</TfAction>
          <TfAction class="danger" :disabled="busy" @click="remove">删除任务</TfAction>
        </div>
      </div>
      <div class="info-card tf-card dates">
        <div><span>计划日期</span><span>{{ task.planDate || '未安排' }}</span></div>
        <div :class="{ overdue: isOverdue(task) }"><span>截止日期{{ isOverdue(task) ? '（已逾期）' : '' }}</span><span>{{ task.deadline || '未设置' }}</span></div>
        <div><span>提醒日期</span><span>{{ task.reminderDate || '未设置' }}</span></div>
        <div v-if="task.completeTime"><span>完成时间</span><span class="complete-time">{{ task.completeTime }}</span></div>
        <div><span>创建时间</span><span>{{ task.createTime }}</span></div>
      </div>
      <div class="info-card tf-card"><span class="section-title">任务描述</span><span class="body-text">{{ task.description || '暂无描述' }}</span></div>
      <div class="info-card tf-card attention"><span class="section-title">注意事项</span><span class="body-text">{{ task.attentionNotes || '暂无注意事项' }}</span></div>
      <div class="info-card tf-card">
        <span class="section-title">任务状态</span>
        <div class="status-actions">
          <TfAction v-for="status in statuses" :key="status.value" :class="{ selected: task.status === status.value }"
            :aria-pressed="task.status === status.value" :disabled="busy" @click="changeStatus(status.value)">{{ status.label }}</TfAction>
        </div>
      </div>
      <div class="info-card tf-card"><span class="section-title">状态变更历史</span><div v-for="log in logs" :key="log.id" class="history"><div class="history-dot" /><div><span>{{ log.fromStatus ? statusLabel(log.fromStatus) : '创建任务' }} → {{ statusLabel(log.toStatus) }}</span><span class="history-time">{{ log.createTime }}</span></div></div></div>
      <div class="info-card tf-card">
        <div class="review-heading"><span class="section-title">关联复盘</span><TfAction class="tf-link" @click="createReview">写事项复盘</TfAction></div>
        <span v-if="reviewsLoading" class="muted">正在加载关联复盘…</span>
        <div v-else-if="reviewsError" class="review-error" @click="loadReviews">关联复盘加载失败，点击重试</div>
        <span v-else-if="!reviews.length" class="muted">暂无关联的事项复盘</span>
        <div v-for="review in reviews" v-else :key="review.id" class="review-item tf-lift" @click="openReview(review.id)">
          <span class="review-title">{{ review.title || '未命名事项复盘' }}</span>
          <span class="muted">{{ review.reviewDate }}</span>
          <span v-if="review.summary" class="review-summary">{{ review.summary }}</span>
          <TfAction class="tf-link" @click.stop="openReview(review.id)">查看详情 ›</TfAction>
        </div>
      </div>
    </template>
  </div>
</template>
<script setup>
import { useRouter, useRoute } from 'vue-router'
import { useBack } from '../../utils/navigation'
import { usePageScroll } from '../../composables/pageScroll'
import { toast } from '../../utils/ui'
import { ref, onMounted, onBeforeUnmount } from 'vue'
import TaskTag from '../../components/TaskTag.vue'
import EmptyState from '../../components/EmptyState.vue'
import { getTask, getTaskLogs, getTaskReviews, updateTaskStatus, updateTaskPriority, deleteTask } from '../../api/task'
import { statuses, statusLabel, isOverdue, confirmAction, selectPriority } from '../../utils/task'

const router = useRouter()
const route = useRoute()
const id = ref(null), task = ref(null), logs = ref([]), error = ref(''), loading = ref(false), busy = ref(false)
const reviews = ref([]), reviewsLoading = ref(false), reviewsError = ref('')
let reviewSequence = 0
id.value = /^\d+$/.test(route.query.id || '') ? route.query.id : null
let disposed = false, loadSequence = 0
onMounted(load)
onBeforeUnmount(() => { disposed = true; ++loadSequence; ++reviewSequence })
usePageScroll(load)
const back = useBack(route.query.from === 'demand-pool' ? '/pages/demand-pool/index' : '/pages/task/list')
async function load() {
  if (disposed) return
  if (!id.value) { error.value = '任务 ID 无效，请返回任务列表'; return }
  const sequence = ++loadSequence
  loading.value = true; error.value = ''
  try {
    const [detail, history] = await Promise.all([getTask(id.value), getTaskLogs(id.value)])
    if (sequence !== loadSequence) return
    task.value = detail
    logs.value = history
    await loadReviews()
  } catch (cause) {
    if (sequence !== loadSequence) return
    error.value = cause.message
    if ([403, 404].includes(cause.statusCode)) {
      await confirmAction('任务不可用', cause.message)
      if (sequence === loadSequence) back()
    }
  } finally { if (sequence === loadSequence) loading.value = false }
}
async function loadReviews() {
  const sequence = ++reviewSequence
  reviewsLoading.value = true; reviewsError.value = ''; reviews.value = []
  try {
    const result = await getTaskReviews(id.value)
    if (sequence === reviewSequence) reviews.value = result
  } catch (cause) { if (sequence === reviewSequence) reviewsError.value = cause.message }
  finally { if (sequence === reviewSequence) reviewsLoading.value = false }
}
function edit() { router.push(`/pages/task/edit?id=${id.value}`) }
function createReview() { router.push(`/pages/review/edit?type=TASK&taskId=${id.value}`) }
function openReview(reviewId) { router.push(`/pages/review/detail?id=${reviewId}`) }
async function changeStatus(status) {
  if (busy.value || status === task.value.status) return
  busy.value = true
  try {
    if (!await confirmAction('变更任务状态', `确认将任务设为${statusLabel(status)}？`)) return
    await updateTaskStatus(id.value, status); await load()
    toast('状态已更新', 'success')
  } catch { /* request shows failure */ } finally { busy.value = false }
}
async function changePriority() {
  if (busy.value) return
  busy.value = true
  try {
    const priority = await selectPriority()
    if (!priority || priority === task.value.priority) return
    await updateTaskPriority(id.value, priority); await load()
    toast('优先级已更新', 'success')
  } catch { /* request shows failure */ } finally { busy.value = false }
}
async function remove() {
  if (busy.value) return
  busy.value = true
  try {
    if (!await confirmAction('删除任务', '删除后提醒与状态历史一并清除，关联复盘与通知保留。确认删除？')) return
    await deleteTask(id.value); back()
    setTimeout(() => toast('任务已删除', 'success'), 150)
  } catch { /* request shows failure */ } finally { busy.value = false }
}
</script>
<style scoped>
.detail-page { padding: 0.875rem 0.875rem 1.875rem; }
.info-card { padding: 0.9375rem; margin-bottom: 0.75rem; }
.tags, .top-actions, .status-actions { display: flex; gap: 0.5625rem; flex-wrap: wrap; }
.tags { justify-content: space-between; }
.task-title { display: block; margin: 0.75rem 0 0.4375rem; font-size: 1.25rem; font-weight: 700; overflow-wrap: anywhere; }
.category, .muted { display: block; color: #86909c; font-size: 0.8125rem; }
.top-actions { margin-top: 0.875rem; }
.top-actions .tf-action, .status-actions .tf-action { min-height: 38px; padding: 0 15px; color: var(--tf-cobalt-deep); background: var(--tf-soft); font-size: 14px; }
.top-actions .danger { color: #cf323c; background: #fff0f0; }
.dates > div { display: flex; flex-wrap: wrap; justify-content: space-between; gap: 0.3125rem; padding: 0.4375rem 0; font-size: 0.78125rem; color: #4e5969; }
.dates .overdue { color: #cf323c; }
.complete-time { color: #18843e; }
.section-title { display: block; margin-bottom: 0.6875rem; font-size: 0.9375rem; font-weight: 650; }
.body-text { white-space: pre-wrap; overflow-wrap: anywhere; color: #4e5969; font-size: 0.875rem; }
.attention { border-left: 3px solid var(--tf-amber); }
.status-actions .tf-action { flex: 1; padding: 0 6px; }
.status-actions .selected { color: white; background: var(--tf-cobalt-deep); }
@media (min-width: 768px) {
  .detail-page { --tf-content-width: 1024px; padding: 32px 28px 56px; display: grid; grid-template-columns: repeat(2, minmax(0,1fr)); gap: var(--tf-gap); align-content: start; }
  .tf-heading, .overview, .dates, .detail-page > :last-child { grid-column: 1 / -1; }
  .detail-page .tf-heading, .detail-page .info-card { margin: 0; }
  .info-card { padding: 22px; }
  .dates { display: grid; grid-template-columns: repeat(auto-fit, minmax(172px,1fr)); gap: 16px; }
  .dates > div { flex-direction: column; padding: 0; font-size: 14px; }
  .dates > div > span:first-child { color: var(--tf-muted); }
  .category, .muted { color: var(--tf-muted); }
}
.history { display: flex; gap: 0.5625rem; padding: 0.5rem 0; font-size: 0.8125rem; }
.history-dot { flex: 0 0 0.4375rem; height: 0.4375rem; border-radius: 50%; background: #038dec; margin-top: 0.4375rem; }
.history-time { display: block; color: #86909c; font-size: 0.71875rem; margin-top: 0.1875rem; }
.loading { text-align: center; padding: 1.875rem; color: #86909c; }
.review-heading { display: flex; align-items: center; justify-content: space-between; gap: 0.375rem; }
.review-heading .section-title { margin-bottom: 0; }
.review-item { padding: 0.75rem 0; border-top: 0.03125rem solid #f2f3f5; }
.review-title { display: block; font-size: 0.875rem; margin-bottom: 0.375rem; overflow-wrap: anywhere; }
.review-summary { display: block; color: #4e5969; font-size: 0.8125rem; margin: 0.4375rem 0; white-space: pre-wrap; overflow-wrap: anywhere; }
.review-error { color: #cf323c; font-size: 0.8125rem; padding: 0.5rem 0; }
</style>
