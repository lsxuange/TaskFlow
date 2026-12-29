<template>
  <AppHeader />
  <view class="detail-page tf-page">
    <view class="tf-heading"><text class="tf-title">任务详情</text><TfAction class="tf-link" @click="back">返回</TfAction></view>
    <EmptyState v-if="error" title="无法加载任务" :description="error" action="重试" error @action="load" />
    <view v-else-if="loading && !task" class="loading">正在加载任务…</view>
    <template v-else-if="task">
      <view class="info-card tf-card overview">
        <view class="tags"><TaskTag :value="task.status" /><TaskTag :value="task.priority" type="priority" :clickable="!busy" @click="changePriority" /></view>
        <text class="task-title">{{ task.title }}</text><text class="category">{{ task.categoryName || '无分类' }}</text>
        <view class="top-actions">
          <TfAction :disabled="busy" @click="edit">编辑任务</TfAction>
          <TfAction class="danger" :disabled="busy" @click="remove">删除任务</TfAction>
        </view>
      </view>
      <view class="info-card tf-card dates">
        <view><text>计划日期</text><text>{{ task.planDate || '未安排' }}</text></view>
        <view :class="{ overdue: isOverdue(task) }"><text>截止日期{{ isOverdue(task) ? '（已逾期）' : '' }}</text><text>{{ task.deadline || '未设置' }}</text></view>
        <view><text>提醒日期</text><text>{{ task.reminderDate || '未设置' }}</text></view>
        <view v-if="task.completeTime"><text>完成时间</text><text class="complete-time">{{ task.completeTime }}</text></view>
        <view><text>创建时间</text><text>{{ task.createTime }}</text></view>
      </view>
      <view class="info-card tf-card"><text class="section-title">任务描述</text><text class="body-text">{{ task.description || '暂无描述' }}</text></view>
      <view class="info-card tf-card attention"><text class="section-title">注意事项</text><text class="body-text">{{ task.attentionNotes || '暂无注意事项' }}</text></view>
      <view class="info-card tf-card">
        <text class="section-title">任务状态</text>
        <view class="status-actions">
          <TfAction v-for="status in statuses" :key="status.value" :class="{ selected: task.status === status.value }"
            :aria-pressed="task.status === status.value" :disabled="busy" @click="changeStatus(status.value)">{{ status.label }}</TfAction>
        </view>
      </view>
      <view class="info-card tf-card"><text class="section-title">状态变更历史</text><view v-for="log in logs" :key="log.id" class="history"><view class="history-dot" /><view><text>{{ log.fromStatus ? statusLabel(log.fromStatus) : '创建任务' }} → {{ statusLabel(log.toStatus) }}</text><text class="history-time">{{ log.createTime }}</text></view></view></view>
      <view class="info-card tf-card">
        <view class="review-heading"><text class="section-title">关联复盘</text><TfAction class="tf-link" @click="createReview">写事项复盘</TfAction></view>
        <text v-if="reviewsLoading" class="muted">正在加载关联复盘…</text>
        <view v-else-if="reviewsError" class="review-error" @click="loadReviews">关联复盘加载失败，点击重试</view>
        <text v-else-if="!reviews.length" class="muted">暂无关联的事项复盘</text>
        <view v-for="review in reviews" v-else :key="review.id" class="review-item tf-lift" @click="openReview(review.id)">
          <text class="review-title">{{ review.title || '未命名事项复盘' }}</text>
          <text class="muted">{{ review.reviewDate }}</text>
          <text v-if="review.summary" class="review-summary">{{ review.summary }}</text>
          <TfAction class="tf-link" @click.stop="openReview(review.id)">查看详情 ›</TfAction>
        </view>
      </view>
    </template>
  </view>
</template>
<script setup>
import { ref } from 'vue'
import { onLoad, onShow, onPullDownRefresh } from '@dcloudio/uni-app'
import TaskTag from '../../components/TaskTag.vue'
import EmptyState from '../../components/EmptyState.vue'
import { getTask, getTaskLogs, getTaskReviews, updateTaskStatus, updateTaskPriority, deleteTask } from '../../api/task'
import { statuses, statusLabel, isOverdue, confirmAction, selectPriority } from '../../utils/task'
import { getToken } from '../../utils/request'
const id = ref(null), task = ref(null), logs = ref([]), error = ref(''), loading = ref(false), busy = ref(false), returnUrl = ref('/pages/task/list')
const reviews = ref([]), reviewsLoading = ref(false), reviewsError = ref('')
let reviewSequence = 0
onLoad((query) => { id.value = /^\d+$/.test(query.id || '') ? query.id : null; returnUrl.value = query.from === 'demand-pool' ? '/pages/demand-pool/index' : '/pages/task/list' })
onShow(() => {
  if (!getToken()) { uni.reLaunch({ url: '/pages/login/index' }); return }
  load()
})
onPullDownRefresh(async () => { await load(); uni.stopPullDownRefresh() })
function back() { uni.navigateBack({ fail: () => uni.navigateTo({ url: returnUrl.value }) }) }
async function load() {
  if (!id.value) { error.value = '任务 ID 无效，请返回任务列表'; return }
  loading.value = true; error.value = ''
  try {
    [task.value, logs.value] = await Promise.all([getTask(id.value), getTaskLogs(id.value)])
    loadReviews()
  }
  catch (cause) {
    error.value = cause.message
    if ([403, 404].includes(cause.statusCode)) { await confirmAction('任务不可用', cause.message); back() }
  } finally { loading.value = false }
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
function edit() { uni.navigateTo({ url: `/pages/task/edit?id=${id.value}` }) }
function createReview() { uni.navigateTo({ url: `/pages/review/edit?type=TASK&taskId=${id.value}` }) }
function openReview(reviewId) { uni.navigateTo({ url: `/pages/review/detail?id=${reviewId}` }) }
async function changeStatus(status) {
  if (busy.value || status === task.value.status) return
  busy.value = true
  try {
    if (!await confirmAction('变更任务状态', `确认将任务设为${statusLabel(status)}？`)) return
    await updateTaskStatus(id.value, status); await load()
    uni.showToast({ title: '状态已更新', icon: 'success' })
  } catch { /* request shows failure */ } finally { busy.value = false }
}
async function changePriority() {
  if (busy.value) return
  busy.value = true
  try {
    const priority = await selectPriority()
    if (!priority || priority === task.value.priority) return
    await updateTaskPriority(id.value, priority); await load()
    uni.showToast({ title: '优先级已更新', icon: 'success' })
  } catch { /* request shows failure */ } finally { busy.value = false }
}
async function remove() {
  if (busy.value) return
  busy.value = true
  try {
    if (!await confirmAction('删除任务', '删除后提醒与状态历史一并清除，关联复盘与通知保留。确认删除？')) return
    await deleteTask(id.value); back()
    setTimeout(() => uni.showToast({ title: '任务已删除', icon: 'success' }), 150)
  } catch { /* request shows failure */ } finally { busy.value = false }
}
</script>
<style scoped>
.detail-page { padding: 28rpx 28rpx 60rpx; }
.info-card { padding: 30rpx; margin-bottom: 24rpx; }
.tags, .top-actions, .status-actions { display: flex; gap: 18rpx; flex-wrap: wrap; }
.tags { justify-content: space-between; }
.task-title { display: block; margin: 24rpx 0 14rpx; font-size: 40rpx; font-weight: 700; overflow-wrap: anywhere; }
.category, .muted { display: block; color: #86909c; font-size: 26rpx; }
.top-actions { margin-top: 28rpx; }
.top-actions .tf-action, .status-actions .tf-action { min-height: 38px; padding: 0 15px; color: var(--tf-cobalt-deep); background: var(--tf-soft); font-size: 14px; }
.top-actions .danger { color: #cf323c; background: #fff0f0; }
.dates > view { display: flex; flex-wrap: wrap; justify-content: space-between; gap: 10rpx; padding: 14rpx 0; font-size: 25rpx; color: #4e5969; }
.dates .overdue { color: #cf323c; }
.complete-time { color: #18843e; }
.section-title { display: block; margin-bottom: 22rpx; font-size: 30rpx; font-weight: 650; }
.body-text { white-space: pre-wrap; overflow-wrap: anywhere; color: #4e5969; font-size: 28rpx; }
.attention { border-left: 3px solid var(--tf-amber); }
.status-actions .tf-action { flex: 1; padding: 0 6px; }
.status-actions .selected { color: white; background: var(--tf-cobalt-deep); }
@media (min-width: 768px) {
  .detail-page { --tf-content-width: 1024px; padding: 32px 28px 56px; display: grid; grid-template-columns: repeat(2, minmax(0,1fr)); gap: var(--tf-gap); align-content: start; }
  .tf-heading, .overview, .dates, .detail-page > :last-child { grid-column: 1 / -1; }
  .detail-page .tf-heading, .detail-page .info-card { margin: 0; }
  .info-card { padding: 22px; }
  .dates { display: grid; grid-template-columns: repeat(auto-fit, minmax(172px,1fr)); gap: 16px; }
  .dates > view { flex-direction: column; padding: 0; font-size: 14px; }
  .dates > view > text:first-child { color: var(--tf-muted); }
  .category, .muted { color: var(--tf-muted); }
}
.history { display: flex; gap: 18rpx; padding: 16rpx 0; font-size: 26rpx; }
.history-dot { flex: 0 0 14rpx; height: 14rpx; border-radius: 50%; background: #038dec; margin-top: 14rpx; }
.history-time { display: block; color: #86909c; font-size: 23rpx; margin-top: 6rpx; }
.loading { text-align: center; padding: 60rpx; color: #86909c; }
.review-heading { display: flex; align-items: center; justify-content: space-between; gap: 12rpx; }
.review-heading .section-title { margin-bottom: 0; }
.review-item { padding: 24rpx 0; border-top: 1rpx solid #f2f3f5; }
.review-title { display: block; font-size: 28rpx; margin-bottom: 12rpx; overflow-wrap: anywhere; }
.review-summary { display: block; color: #4e5969; font-size: 26rpx; margin: 14rpx 0; white-space: pre-wrap; overflow-wrap: anywhere; }
.review-error { color: #cf323c; font-size: 26rpx; padding: 16rpx 0; }
</style>
