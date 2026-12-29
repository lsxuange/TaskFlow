<template>
  <AppHeader :unread="summary?.unreadNotificationCount" />
  <div class="workbench tf-page">
    <section class="welcome water-panel" aria-labelledby="welcome-title">
      <div class="intro">
        <span class="date">{{ todayText }}</span>
        <h1 id="welcome-title"><span>{{ greeting }}，</span><span class="name">{{ nickname }}</span></h1>
        <p>把今天的重点，安放在清晰的节奏里。</p>
        <div class="quick-actions">
          <MagneticButton @click="createTask"><TfIcon type="plusempty" color="currentColor" size="17" />新建任务</MagneticButton>
          <TfAction class="tf-link" @click="openPool">进入需求池 <TfIcon type="right" color="currentColor" size="14" /></TfAction>
          <TfAction class="tf-link" @click="openStatistics">查看统计 <TfIcon type="right" color="currentColor" size="14" /></TfAction>
        </div>
      </div>
      <div class="water-glow" aria-hidden="true"><span /><span /><span /></div>
      <TfAction class="mobile-bell" :aria-label="summary?.unreadNotificationCount ? `通知中心，${summary.unreadNotificationCount} 条未读` : '通知中心'" @click="openNotifications">
        <TfIcon type="notification" size="22" color="currentColor" />
        <ElBadge v-if="summary?.unreadNotificationCount" class="badge" :value="summary.unreadNotificationCount" :badge-style="{ color: '#103b60', backgroundColor: '#f5a623' }" />
      </TfAction>
    </section>

    <EmptyState v-if="error" title="工作台加载失败" :description="error" action="重试" error @action="load" />
    <span v-else-if="!summary" class="tf-caption loading-note" role="status">正在读取今天的安排…</span>
    <template v-else>
      <section class="metrics" aria-label="核心指标">
        <SpotlightCard v-for="metric in metrics" :key="metric.key" class="metric" :class="{ attention: metric.attention && metric.value }">
          <div class="metric-line"><span>{{ metric.label }}</span><div class="metric-icon"><TfIcon :type="metric.icon" size="19" color="currentColor" /></div></div>
          <div class="metric-line"><strong class="value"><CountUp :value="metric.value" />{{ metric.rate ? '%' : '' }}</strong><span v-if="metric.note" class="metric-note">{{ metric.note }}</span></div>
          <div v-if="metric.rate" class="meter" aria-hidden="true"><div class="meter-fill" :style="{ transform: `scaleX(${Math.min(100, metric.value) / 100})` }" /></div>
        </SpotlightCard>
      </section>

      <div class="main-grid">
        <section class="today-section">
          <div class="section-heading"><div><span>今日安排</span><small>按计划日期与截止日期汇总</small></div><TfAction class="tf-link" @click="goTasks">查看全部 <TfIcon type="right" color="currentColor" size="14" /></TfAction></div>
          <EmptyState v-if="!summary.todayTasks?.length" title="今天还没有安排任务" action="创建任务" @action="createTask" />
          <TaskCard v-for="task in summary.todayTasks" :key="task.id" :task="task" :busy="busy" @open="openTask" @status="changeStatus" @priority="changePriority" />
        </section>

        <aside class="pool-summary water-panel" aria-labelledby="pool-summary-title">
          <div class="section-heading"><div><span id="pool-summary-title">需求池动态</span><small>未安排的想法，先留在水面上</small></div><TfAction class="tf-link" @click="openPool">打开需求池 <TfIcon type="right" color="currentColor" size="14" /></TfAction></div>
          <div class="pool-counts">
            <div><strong>{{ poolStats?.total ?? '—' }}</strong><span>待安排</span></div>
            <div><strong>{{ highPriorityCount ?? '—' }}</strong><span>高优先级</span></div>
          </div>
          <div v-if="poolLoading" class="inline-loading" role="status">正在读取需求池动态…</div>
          <div v-else-if="!poolTasks.length" class="pool-empty">暂无新增需求<br /><TfAction class="tf-link" @click="newPoolTask">创建一项需求</TfAction></div>
          <div v-else class="recent-pool-list">
            <TfAction v-for="task in poolTasks" :key="task.id" class="recent-pool-item" @click="openTask(task.id)">
              <TaskTag :value="task.priority" type="priority" />
              <span class="recent-title">{{ task.title }}</span>
              <span class="recent-date">{{ task.createTime || '刚刚加入' }}</span>
            </TfAction>
          </div>
        </aside>
      </div>

      <div class="lower-grid">
        <section class="progress-section">
          <div class="section-heading"><div><span>近期进度</span><small>过去 7 天已完成任务</small></div><TfAction class="tf-link" @click="openStatistics">查看数据 <TfIcon type="right" color="currentColor" size="14" /></TfAction></div>
          <div class="progress-card tf-card">
            <div v-if="progressLoading" class="inline-loading" role="status">正在读取进度…</div>
            <div v-else-if="!weekProgress.length" class="progress-empty">暂无近期完成记录</div>
            <div v-else class="progress-bars" aria-label="过去七天完成任务数量">
              <div v-for="item in weekProgress" :key="item.period" class="progress-day">
                <span class="bar-value">{{ item.completedCount || 0 }}</span>
                <div class="bar-track"><div class="bar-fill" :style="{ height: `${barHeight(item.completedCount)}%` }" /></div>
                <span>{{ shortDate(item.period) }}</span>
              </div>
            </div>
          </div>
        </section>
        <aside class="side-stack">
          <section>
            <div class="section-heading"><span>今日复盘</span></div>
            <div class="review tf-card tf-lift" @click="openReview" tabindex="0" @keydown.enter="openReview">
              <div class="review-icon"><TfIcon type="compose" color="currentColor" size="22" /></div>
              <div class="review-copy"><span class="excerpt">{{ summary.todayReview?.exists ? (summary.todayReview.summary || '今日复盘已记录') : '今天有哪些收获？' }}</span><TfAction class="tf-link" @click.stop="openReview">{{ summary.todayReview?.exists ? '查看复盘' : '写今日复盘' }} <TfIcon type="right" color="currentColor" size="13" /></TfAction></div>
            </div>
          </section>
          <section>
            <div class="section-heading"><span>最新动态</span><TfAction class="tf-link" @click="openNotifications">全部通知 <TfIcon type="right" color="currentColor" size="14" /></TfAction></div>
            <div v-if="!summary.latestNotifications?.length" class="empty tf-card">暂无通知</div>
            <div v-else class="notices tf-card"><TfAction v-for="item in summary.latestNotifications" :key="item.id" class="notice" @click="openNotice(item)"><span class="notice-title"><span v-if="!item.isRead" class="dot" aria-label="未读" />{{ item.title }}</span><span class="excerpt">{{ item.content }}</span><span class="time">{{ item.createTime }}</span></TfAction></div>
          </section>
        </aside>
      </div>
    </template>
  </div>
</template>

<script setup>
import { ElBadge } from 'element-plus'
import { useRouter } from 'vue-router'
import { computed, ref, onActivated } from 'vue'
import { usePageScroll } from '../../composables/pageScroll'
import { useUserStore } from '../../store/user'
import { getDashboardSummary } from '../../api/dashboard'
import { updateTaskStatus, updateTaskPriority } from '../../api/task'
import { confirmAction, statusLabel, selectPriority, todayShanghai } from '../../utils/task'
import TaskCard from '../../components/TaskCard.vue'
import TaskTag from '../../components/TaskTag.vue'
import EmptyState from '../../components/EmptyState.vue'
import CountUp from '../../components/CountUp.vue'
import SpotlightCard from '../../components/SpotlightCard.vue'
import MagneticButton from '../../components/MagneticButton.vue'

const router = useRouter()
const userStore = useUserStore()
const summary = ref(null), poolStats = ref(null), poolTasks = ref([]), trend = ref([])
const error = ref(''), busy = ref(false), poolLoading = ref(false), progressLoading = ref(false)
let latestResult = null
const nickname = computed(() => userStore.displayName || 'TaskFlow 用户')
const greeting = ref(''), todayText = ref('')
const highPriorityCount = computed(() => poolStats.value ? Number(poolStats.value.byPriority?.URGENT || 0) + Number(poolStats.value.byPriority?.HIGH || 0) : null)
const metrics = computed(() => [
  { key: 'todayTodoCount', label: '今日待办', icon: 'list', value: summary.value?.todayTodoCount || 0 },
  { key: 'todayDoneCount', label: '今日完成', icon: 'checkbox', value: summary.value?.todayDoneCount || 0 },
  { key: 'poolCount', label: '待安排需求', icon: 'flag', value: poolStats.value?.total ?? 0, note: highPriorityCount.value !== null ? `${highPriorityCount.value} 项高优先` : '' },
  { key: 'todayCompletionRate', label: '完成率', icon: 'bars', value: summary.value?.todayCompletionRate || 0, rate: true }
])
const weekProgress = computed(() => trend.value.slice(-7))
let sequence = 0
onActivated(load)
usePageScroll(load)

async function load() {
  const request = ++sequence
  const d = new Date(todayShanghai() + 'T00:00:00Z'), h = new Date().getHours()
  greeting.value = h < 6 ? '夜深了' : h < 12 ? '早上好' : h < 18 ? '下午好' : '晚上好'
  todayText.value = `${d.getUTCMonth() + 1} 月 ${d.getUTCDate()} 日 · 星期${'日一二三四五六'[d.getUTCDay()]}`
  error.value = ''
  try {
    const result = await getDashboardSummary()
    if (request !== sequence) return
    latestResult = result
    summary.value = result
  } catch (cause) {
    if (request === sequence) error.value = cause.message
    return
  }
  if (request !== sequence) return
  poolStats.value = { total: latestResult?.poolTotal || 0, byPriority: { URGENT: latestResult?.poolUrgentCount || 0, HIGH: latestResult?.poolHighCount || 0 } }
  poolTasks.value = latestResult?.poolTasks || []
  trend.value = latestResult?.weekProgress || []
  poolLoading.value = false; progressLoading.value = false
}
function createTask() { router.push('/pages/task/edit') }
function newPoolTask() { router.push('/pages/task/edit?from=demand-pool') }
function openReview() { const review = summary.value?.todayReview; router.push(review?.exists ? `/pages/review/detail?id=${review.reviewId}` : `/pages/review/edit?type=DAILY&date=${todayShanghai()}`) }
function goTasks() { router.push('/pages/task/list') }
function openTask(id) { router.push(`/pages/task/detail?id=${id}`) }
function openPool() { router.push('/pages/demand-pool/index') }
function openStatistics() { router.push('/pages/statistics/index') }
function openNotifications() { router.push('/pages/notification/list') }
function openNotice(item) { router.push(`/pages/notification/list?notificationId=${item.id}`) }
function shortDate(value) { return value ? `${Number(value.slice(5, 7))}/${Number(value.slice(8, 10))}` : '' }
function barHeight(value) { const max = Math.max(1, ...weekProgress.value.map(item => Number(item.completedCount) || 0)); return Math.max(5, (Number(value) || 0) / max * 100) }
async function changeStatus(task, status) {
  if (busy.value) return
  busy.value = true
  try { if (!await confirmAction('变更任务状态', `确认将“${task.title}”设为${statusLabel(status)}？`)) return; await updateTaskStatus(task.id, status); await load() }
  catch { /* Request errors are displayed by the API layer. */ } finally { busy.value = false }
}
async function changePriority(task) {
  if (busy.value) return
  busy.value = true
  try { const priority = await selectPriority(); if (priority && priority !== task.priority) { await updateTaskPriority(task.id, priority); await load() } }
  catch { /* Keep the last confirmed task. */ } finally { busy.value = false }
}
</script>

<style scoped>
.welcome { position: relative; display: flex; align-items: center; min-height: 205px; margin-bottom: 20px; padding: 30px 36px; overflow: hidden; }
.water-panel { background: linear-gradient(118deg, rgba(255,255,255,.96), rgba(239,249,255,.88)); border: 1px solid rgba(154,205,234,.72); box-shadow: 0 12px 32px rgba(15,92,139,.08); }
.welcome::before, .pool-summary::before { content: ''; position: absolute; inset: auto -10% -48% 28%; height: 150px; border-radius: 50%; border-top: 1px solid rgba(3,141,236,.15); box-shadow: 0 -12px 0 rgba(3,141,236,.05), 0 -24px 0 rgba(3,141,236,.04); transform: rotate(-4deg); pointer-events: none; }
.intro { position: relative; z-index: 1; min-width: 0; }
.date { font-size: 14px; font-weight: 600; color: #456985; }
h1 { display: flex; align-items: center; gap: 0; margin: 8px 0 6px; color: #083b67; font-size: clamp(28px, 2.7vw, 39px); font-weight: 750; letter-spacing: -.03em; white-space: nowrap; }
.name { position: relative; min-width: 0; overflow: hidden; text-overflow: ellipsis; }
.name::before { content: ''; position: absolute; z-index: -1; bottom: 13%; left: 0; width: 100%; height: 24%; border-radius: 3px; background: var(--tf-amber); transform: rotate(-2deg); }
.intro p { margin: 0 0 20px; color: var(--tf-muted); font-size: 14px; }
.quick-actions { display: flex; align-items: center; gap: 22px; white-space: nowrap; }
.water-glow { position: absolute; right: 10%; bottom: -40px; width: 320px; height: 210px; border-radius: 50%; background: radial-gradient(ellipse, rgba(98,198,241,.4), rgba(98,198,241,0) 67%); transform: rotate(-12deg); }
.water-glow span { position: absolute; left: 20%; right: 10%; height: 34px; border: 1px solid rgba(255,255,255,.8); border-left-color: transparent; border-right-color: transparent; border-radius: 50%; transform: rotate(-4deg); }
.water-glow span:nth-child(1) { top: 44px; }.water-glow span:nth-child(2) { top: 82px; left: 5%; }.water-glow span:nth-child(3) { top: 120px; left: 28%; }
.welcome .mobile-bell { display: none; }
.metrics { display: grid; grid-template-columns: repeat(4, minmax(0,1fr)); gap: var(--tf-gap); margin-bottom: 24px; }
.metric { display: flex; flex-direction: column; justify-content: space-between; gap: 9px; padding: 18px 22px; }
.metric-line { display: flex; align-items: center; justify-content: space-between; gap: 8px; font-size: 14px; font-weight: 550; color: var(--tf-muted); }
.metric-icon, .review-icon { display: grid; place-items: center; width: 34px; height: 34px; flex: none; border-radius: 11px; background: var(--tf-soft); color: var(--tf-cobalt-deep); }
.attention .metric-icon, .review-icon { background: var(--tf-warm); color: var(--tf-warning); }
.value { font-size: 32px; font-weight: 750; line-height: 1.2; letter-spacing: -.03em; color: var(--tf-ink); overflow-wrap: anywhere; }
.metric-note { font-size: 12px; color: var(--tf-muted); text-align: right; }
.meter { width: 100%; height: 6px; background: var(--tf-mist-blue); border-radius: 6px; overflow: hidden; }.meter-fill { height: 100%; background: linear-gradient(90deg, var(--tf-cobalt-blue), #65c9ef); transform-origin: left; }
.main-grid, .lower-grid { display: grid; grid-template-columns: minmax(0, 1.55fr) minmax(340px, 1fr); gap: 28px; }.lower-grid { grid-template-columns: minmax(0, 1.55fr) minmax(340px, 1fr); margin-top: 4px; }
.today-section, .progress-section, .side-stack { min-width: 0; }.section-heading { display: flex; justify-content: space-between; align-items: center; gap: 12px; margin: 0 0 12px; min-height: 38px; font-size: 19px; font-weight: 700; }.section-heading > div { min-width: 0; }.section-heading small { display: block; margin-top: 2px; color: var(--tf-muted); font-size: 12px; font-weight: 450; }.pool-summary { position: relative; min-height: 260px; padding: 21px; overflow: hidden; }.pool-counts { display: grid; grid-template-columns: repeat(2, 1fr); gap: 10px; margin: 16px 0 12px; }.pool-counts div { padding: 13px 15px; border: 1px solid rgba(154,205,234,.55); border-radius: 13px; background: rgba(255,255,255,.7); }.pool-counts strong, .pool-counts span { display: block; }.pool-counts strong { color: var(--tf-cobalt-deep); font-size: 25px; }.pool-counts span { color: var(--tf-muted); font-size: 12px; }.recent-pool-list { position: relative; z-index: 1; }.recent-pool-item { display: grid; grid-template-columns: auto minmax(0,1fr); gap: 7px 10px; width: 100%; padding: 11px 0; border-top: 1px solid rgba(170,207,229,.45); text-align: left; }.recent-pool-item .task-tag { grid-row: span 2; align-self: start; }.recent-title { overflow: hidden; color: var(--tf-ink); font-size: 14px; font-weight: 650; text-overflow: ellipsis; white-space: nowrap; }.recent-date { color: var(--tf-muted); font-size: 11px; }.pool-empty, .inline-loading, .progress-empty { padding: 22px 0; color: var(--tf-muted); font-size: 13px; text-align: center; }.progress-card { min-height: 210px; padding: 22px 26px; }.progress-bars { display: grid; grid-template-columns: repeat(7, minmax(30px,1fr)); align-items: end; gap: 15px; height: 164px; }.progress-day { display: grid; grid-template-rows: 20px 1fr 20px; justify-items: center; height: 100%; color: var(--tf-muted); font-size: 11px; }.bar-track { display: flex; align-items: end; width: 100%; max-width: 42px; height: 100%; border-radius: 9px 9px 4px 4px; background: #eaf5fb; overflow: hidden; }.bar-fill { width: 100%; min-height: 5px; border-radius: 9px 9px 4px 4px; background: linear-gradient(180deg, #55c9ef, var(--tf-cobalt-blue)); }.bar-value { color: var(--tf-cobalt-deep); font-size: 12px; font-weight: 700; }.side-stack { display: grid; gap: 22px; align-content: start; }.review, .empty { padding: 20px; }.review { display: flex; gap: 14px; align-items: flex-start; }.review-icon { width: 42px; height: 42px; }.review-copy { min-width: 0; }.review-copy .tf-link { min-height: 28px; }.empty, .time, .excerpt { color: var(--tf-muted); font-size: 14px; }.excerpt { display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; overflow-wrap: anywhere; }.notices { padding: 0 20px; }.notices .notice { display: flex; align-items: stretch; width: 100%; flex-direction: column; padding: 16px 0; gap: 5px; text-align: left; white-space: normal; }.notice + .notice { border-top: 1px solid var(--tf-line); border-radius: 0; }.notice-title { font-size: 15px; font-weight: 650; overflow-wrap: anywhere; }.notice:hover .notice-title { color: var(--tf-cobalt-deep); }.dot { display: inline-block; width: 8px; height: 8px; background: var(--tf-amber); border-radius: 50%; margin-right: 7px; }.time { font-size: 12px; }.loading-note { display: block; padding: 40px; text-align: center; }
@media (min-width: 768px) and (prefers-reduced-motion: no-preference) { .metric { animation: enter 180ms var(--tf-ease) backwards; }.metric:nth-child(2) { animation-delay: 30ms; }.metric:nth-child(3) { animation-delay: 60ms; }.metric:nth-child(4) { animation-delay: 90ms; }.meter-fill, .bar-fill { transition: height var(--tf-motion-base) var(--tf-ease), transform var(--tf-motion-base) var(--tf-ease); } }
@keyframes enter { from { opacity: 0; transform: translateY(6px); } to { opacity: 1; transform: translateY(0); } }
@media (max-width: 1020px) { .metrics { gap: 12px; }.metric { padding: 14px; }.value { font-size: 26px; }.main-grid, .lower-grid { gap: 18px; }.main-grid, .lower-grid { grid-template-columns: minmax(0, 1.2fr) minmax(290px, 1fr); }.water-glow { right: -5%; } }
@media (max-width: 767px) { .workbench { padding: calc(16px + var(--status-bar-height, 0px)) 16px 30px; }.welcome { min-height: 185px; margin: 0 0 14px; padding: 24px 20px; }.intro { max-width: calc(100% - 42px); }.intro p { margin-bottom: 16px; }.welcome h1 { font-size: 23px; margin: 6px 0; }.water-glow { right: -100px; bottom: -45px; transform: scale(.78) rotate(-12deg); }.welcome .mobile-bell { display: flex; position: absolute; z-index: 2; right: 14px; top: 16px; background: white; width: 44px; height: 44px; border-radius: 50%; }.mobile-bell .badge { position: absolute; top: -4px; right: 0; font-weight: 700; }.quick-actions { gap: 14px; flex-wrap: wrap; }.metrics { grid-template-columns: repeat(2, minmax(0,1fr)); gap: 10px; margin-bottom: 18px; }.metric { padding: 13px; gap: 6px; }.metric-icon { width: 28px; height: 28px; border-radius: 9px; }.metric-line { font-size: 13px; gap: 4px; }.value { font-size: 24px; }.metric-note { font-size: 10px; }.main-grid, .lower-grid { display: block; }.pool-summary { margin: 22px 0; padding: 17px; }.lower-grid { margin-top: 22px; }.progress-card { padding: 17px 12px; }.progress-bars { gap: 7px; height: 148px; }.side-stack { margin-top: 22px; }.section-heading { margin: 16px 0 9px; font-size: 17px; }.today-section > .section-heading { margin-top: 0; } }
</style>
