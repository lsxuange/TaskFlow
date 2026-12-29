<template>
  <AppHeader :unread="summary?.unreadNotificationCount" />
  <view class="workbench tf-page">
    <view class="welcome">
      <view class="intro">
        <text class="date">{{ todayText }}</text>
        <view class="greeting"><text>{{ greeting }}，</text><text class="name">{{ nickname }}</text></view>
        <view class="quick-actions">
          <MagneticButton @click="createTask"><uni-icons type="plusempty" color="currentColor" size="17" />新建任务</MagneticButton>
          <TfAction class="tf-link" @click="openPool">需求池 <uni-icons type="right" color="currentColor" size="14" /></TfAction>
          <TfAction class="tf-link" @click="openStatistics">数据统计 <uni-icons type="right" color="currentColor" size="14" /></TfAction>
        </view>
      </view>
      <image class="desk" src="/static/desk.svg" mode="aspectFit" aria-hidden="true" />
      <TfAction class="mobile-bell" :aria-label="summary?.unreadNotificationCount ? `通知中心，${summary.unreadNotificationCount} 条未读` : '通知中心'" @click="openNotifications">
        <uni-icons type="notification" size="22" color="currentColor" />
        <uni-badge v-if="summary?.unreadNotificationCount" class="badge" :text="summary.unreadNotificationCount" type="warning" :custom-style="{ color: '#103b60', backgroundColor: '#f5a623' }" />
      </TfAction>
    </view>
    <EmptyState v-if="error" title="工作台加载失败" :description="error" action="重试" error @action="load" />
    <text v-else-if="!summary" class="tf-caption" role="status">正在读取今天的安排…</text>
    <template v-else>
      <view class="metrics">
        <SpotlightCard v-for="metric in metrics" :key="metric.key" class="metric" :class="{ attention: metric.key === 'overdueCount' && summary.overdueCount }">
          <view class="metric-line">
            <text>{{ metric.label }}</text>
            <view class="metric-icon"><uni-icons :type="metric.icon" size="19" color="currentColor" /></view>
          </view>
          <view class="metric-line">
            <text class="value"><CountUp :value="summary[metric.key]" />{{ metric.rate ? '%' : '' }}</text>
            <view v-if="metric.rate" class="meter" aria-hidden="true">
              <view class="meter-fill" :style="{ transform: `scaleX(${summary.todayCompletionRate / 100})` }" />
            </view>
          </view>
        </SpotlightCard>
      </view>

      <view class="workspace">
        <view class="tasks">
          <view class="section-heading">
            <text>今日任务</text>
            <TfAction class="tf-link" @click="goTasks">查看全部 <uni-icons type="right" color="currentColor" size="14" /></TfAction>
          </view>
          <EmptyState v-if="!summary.todayTasks?.length" title="今天还没有安排任务" action="创建任务" @action="createTask" />
          <TaskCard v-for="task in summary.todayTasks" :key="task.id" :task="task" :busy="busy"
            @open="openTask" @status="changeStatus" @priority="changePriority" />
        </view>
        <view class="side">
          <view class="section-heading"><text>即将到期</text></view>
          <view v-if="!summary.upcomingTasks?.length" class="empty tf-card">暂无即将到期的任务</view>
          <TaskCard v-for="task in summary.upcomingTasks" :key="task.id" :task="task" :busy="busy" compact
            @open="openTask" @status="changeStatus" @priority="changePriority" />
          <view class="section-heading"><text>今日复盘</text></view>
          <view class="review tf-card tf-lift" @click="openReview">
            <view class="review-icon"><uni-icons type="compose" color="currentColor" size="22" /></view>
            <view class="review-copy">
              <text class="excerpt">{{ summary.todayReview?.exists ? (summary.todayReview.summary || '今日复盘已记录') : '今天有哪些收获？' }}</text>
              <TfAction class="tf-link" @click.stop="openReview">{{ summary.todayReview?.exists ? '查看复盘' : '写今日复盘' }} <uni-icons type="right" color="currentColor" size="13" /></TfAction>
            </view>
          </view>
          <view class="section-heading">
            <text>最新通知</text>
            <TfAction class="tf-link" @click="openNotifications">全部通知 <uni-icons type="right" color="currentColor" size="14" /></TfAction>
          </view>
          <view v-if="!summary.latestNotifications?.length" class="empty tf-card">暂无通知</view>
          <view v-else class="notices tf-card">
            <TfAction v-for="item in summary.latestNotifications" :key="item.id" class="notice" @click="openNotice(item)">
              <text class="notice-title"><text v-if="!item.isRead" class="dot" aria-label="未读" />{{ item.title }}</text>
              <text class="excerpt">{{ item.content }}</text>
              <text class="time">{{ item.createTime }}</text>
            </TfAction>
          </view>
        </view>
      </view>
    </template>
  </view>
</template>

<script setup>
import { computed, ref } from 'vue'
import { onShow, onPullDownRefresh } from '@dcloudio/uni-app'
import { useUserStore } from '../../store/user'
import { getDashboardSummary } from '../../api/dashboard'
import { updateTaskStatus, updateTaskPriority } from '../../api/task'
import { confirmAction, statusLabel, selectPriority, todayShanghai } from '../../utils/task'
import TaskCard from '../../components/TaskCard.vue'
import EmptyState from '../../components/EmptyState.vue'
import CountUp from '../../components/CountUp.vue'
import SpotlightCard from '../../components/SpotlightCard.vue'
import MagneticButton from '../../components/MagneticButton.vue'
import { getToken } from '../../utils/request'

const metrics = [
  { key: 'todayTodoCount', label: '今日待办', icon: 'list' },
  { key: 'todayDoneCount', label: '今日完成', icon: 'checkbox' },
  { key: 'overdueCount', label: '逾期任务', icon: 'flag' },
  { key: 'todayCompletionRate', label: '今日完成率', icon: 'bars', rate: true }
]
const userStore = useUserStore(), summary = ref(null), error = ref(''), busy = ref(false)
const nickname = computed(() => userStore.displayName || 'TaskFlow 用户')
const greeting = ref(''), todayText = ref('')
let sequence = 0
onShow(() => {
  if (!getToken()) { uni.reLaunch({ url: '/pages/login/index' }); return }
  load()
})
onPullDownRefresh(async () => { await load(); uni.stopPullDownRefresh() })
async function load() {
  const request = ++sequence
  const d = new Date(todayShanghai() + 'T00:00:00Z')
  const h = new Date().getHours()
  greeting.value = h < 6 ? '夜深了' : h < 12 ? '早上好' : h < 18 ? '下午好' : '晚上好'
  todayText.value = `${d.getUTCMonth() + 1} 月 ${d.getUTCDate()} 日 · 星期${'日一二三四五六'[d.getUTCDay()]}`
  error.value = ''
  try {
    const result = await getDashboardSummary()
    if (request === sequence) summary.value = result
  } catch (e) {
    if (request === sequence) error.value = e.message
  }
}
function createTask() { uni.navigateTo({ url: '/pages/task/edit' }) }
function openReview() {
  const review = summary.value?.todayReview
  uni.navigateTo({ url: review?.exists ? `/pages/review/detail?id=${review.reviewId}` : `/pages/review/edit?type=DAILY&date=${todayShanghai()}` })
}
function goTasks() { uni.switchTab({ url: '/pages/task/list' }) }
function openTask(id) { uni.navigateTo({ url: `/pages/task/detail?id=${id}` }) }
function openPool() { uni.navigateTo({ url: '/pages/demand-pool/index' }) }
function openStatistics() { uni.navigateTo({ url: '/pages/statistics/index' }) }
function openNotifications() { uni.navigateTo({ url: '/pages/notification/list' }) }
function openNotice(item) { uni.navigateTo({ url: `/pages/notification/list?notificationId=${item.id}` }) }
async function changeStatus(task, status) {
  if (busy.value) return
  busy.value = true
  try {
    if (!await confirmAction('变更任务状态', `确认将“${task.title}”设为${statusLabel(status)}？`)) return
    await updateTaskStatus(task.id, status)
    await load()
  } catch { /* Request errors are displayed by the API layer. */ } finally { busy.value = false }
}
async function changePriority(task) {
  if (busy.value) return
  busy.value = true
  try {
    const priority = await selectPriority()
    if (priority && priority !== task.priority) {
      await updateTaskPriority(task.id, priority)
      await load()
    }
  } catch { /* Keep the last confirmed task. */ } finally { busy.value = false }
}
</script>

<style scoped>
.welcome { position: relative; display: flex; align-items: center; min-height: 182px; margin-bottom: 18px; }
.intro { position: relative; z-index: 1; min-width: 0; max-width: 65%; }
.date { font-size: 14px; font-weight: 550; color: #456985; }
.greeting { display: flex; align-items: center; margin: 8px 0 22px; color: #083b67; font-size: clamp(28px, 2.7vw, 39px); font-weight: 750; letter-spacing: -.03em; white-space: nowrap; }
.name { position: relative; min-width: 0; overflow: hidden; text-overflow: ellipsis; }
.name::before { content: ''; position: absolute; z-index: -1; bottom: 13%; left: 0; width: 100%; height: 24%; border-radius: 3px; background: var(--tf-amber); transform: rotate(-2deg); }
.quick-actions { display: flex; align-items: center; gap: 22px; white-space: nowrap; }
.desk { position: absolute; right: 4%; width: 355px; height: 228px; pointer-events: none; }
.welcome .mobile-bell { display: none; }
.metrics { display: grid; grid-template-columns: repeat(4, minmax(0,1fr)); gap: var(--tf-gap); }
.metric { display: flex; flex-direction: column; justify-content: space-between; gap: 8px; padding: 18px 22px; }
.metric-line { display: flex; align-items: center; justify-content: space-between; gap: 8px; font-size: 14px; font-weight: 550; color: var(--tf-muted); }
.metric-icon, .review-icon { display: grid; place-items: center; width: 34px; height: 34px; flex: none; border-radius: 11px; background: var(--tf-soft); color: var(--tf-cobalt-deep); }
.attention .metric-icon, .review-icon { background: var(--tf-warm); color: var(--tf-warning); }
.attention { border-color: #efcf91; }
.value { font-size: 32px; font-weight: 750; line-height: 1.2; letter-spacing: -.03em; color: var(--tf-ink); overflow-wrap: anywhere; }
.meter { flex: 1; max-width: 92px; min-width: 22px; height: 7px; background: var(--tf-mist-blue); border-radius: 6px; overflow: hidden; }
.meter-fill { height: 100%; background: var(--tf-cobalt-blue); transform-origin: left; }
.workspace { display: grid; grid-template-columns: minmax(0, 1.7fr) minmax(330px, 1fr); gap: 28px; }
.tasks, .side, .review-copy { min-width: 0; }
.section-heading { display: flex; justify-content: space-between; align-items: center; margin: 22px 0 12px; min-height: 36px; font-weight: 700; font-size: 19px; }
.review, .empty { padding: 20px; }
.review { display: flex; gap: 14px; align-items: flex-start; }
.review-icon { width: 42px; height: 42px; }
.review-copy .tf-link { min-height: 28px; }
.empty, .time, .excerpt { color: var(--tf-muted); font-size: 14px; }
.excerpt { display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; overflow-wrap: anywhere; }
.notices { padding: 0 20px; }
.notices .notice { display: flex; align-items: stretch; width: 100%; flex-direction: column; padding: 16px 0; gap: 5px; text-align: left; white-space: normal; }
.notice + .notice { border-top: 1px solid var(--tf-line); border-radius: 0; }
.notice-title { font-size: 15px; font-weight: 650; overflow-wrap: anywhere; }
.notice:hover .notice-title { color: var(--tf-cobalt-deep); }
.dot { display: inline-block; width: 8px; height: 8px; background: var(--tf-amber); border-radius: 50%; margin-right: 7px; }
.time { font-size: 12px; }
@media (min-width: 768px) and (prefers-reduced-motion: no-preference) {
  .metric { animation: enter 180ms var(--tf-ease) backwards; }
  .metric:nth-child(2) { animation-delay: 30ms; }
  .metric:nth-child(3) { animation-delay: 60ms; }
  .metric:nth-child(4) { animation-delay: 90ms; }
  .meter-fill { transition: transform var(--tf-motion-base) var(--tf-ease); }
}
@keyframes enter { from { opacity: 0; transform: translateY(6px); } to { opacity: 1; transform: translateY(0); } }
@media (max-width: 1020px) {
  .metrics { gap: 12px; }
  .metric { padding: 14px; }
  .value { font-size: 26px; }
  .workspace { gap: 18px; }
  .desk { right: 1%; width: 300px; height: 200px; }
}
@media (max-width: 767px) {
  .workbench { padding: calc(16px + var(--status-bar-height, 0px)) 16px 30px; }
  .workspace { display: block; }
  .welcome { min-height: 142px; margin: 0 0 14px; }
  .intro { max-width: calc(100% - 58px); }
  .greeting > text:first-child { flex-shrink: 0; }
  .greeting { font-size: 23px; margin: 6px 0 16px; }
  .desk { display: none; }
  .quick-actions { gap: 14px; }
  .welcome .mobile-bell { display: flex; position: absolute; right: 0; top: 16px; background: white; width: 44px; height: 44px; border-radius: 50%; }
  .mobile-bell .badge { position: absolute; top: -4px; right: 0; font-weight: 700; }
  .metrics { grid-template-columns: repeat(2, minmax(0,1fr)); gap: 10px; }
  .metric { padding: 13px; gap: 6px; }
  .metric-icon { width: 28px; height: 28px; border-radius: 9px; }
  .metric-line { font-size: 13px; gap: 4px; }
  .section-heading { margin: 16px 0 9px; font-size: 17px; }
}
</style>
