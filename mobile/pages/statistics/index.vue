<template>
  <AppHeader />
  <view class="statistics-page tf-page">
    <view class="tf-heading"><text class="tf-title">数据统计</text></view>
    <view class="dashboard">
      <SpotlightCard class="section full">
        <text class="section-title">任务概览</text>
        <TfAction v-if="errors.overview" class="retry" @click="loadOverview">{{ errors.overview }} · 重试</TfAction>
        <text v-else-if="busy.overview && !overview" class="hint">正在加载…</text>
        <template v-else-if="overview">
          <view class="metrics task-metrics">
            <view v-for="metric in taskMetrics" :key="metric.key" class="metric">
              <text class="metric-name">
                <uni-icons v-if="metric.key === 'overdueCount' && overview.overdueCount" type="flag-filled" size="15" color="#f5a623" />
                {{ metric.label }}
              </text>
              <text class="number"><CountUp :value="overview[metric.key]" />{{ metric.key === 'completionRate' ? '%' : '' }}</text>
            </view>
          </view>
          <text v-if="!overview.totalCount" class="hint">还没有任务，从创建第一项计划开始。</text>
        </template>
      </SpotlightCard>

      <view class="section tf-card chart">
        <view class="section-heading">
          <text class="section-title">完成趋势</text>
          <view class="tf-segments" role="group" aria-label="完成趋势统计周期">
            <TfAction v-for="item in dimensions" :key="item.value" :aria-pressed="dimension === item.value"
              :class="{ 'is-active': dimension === item.value }" @click="selectDimension(item.value)">{{ item.label }}</TfAction>
          </view>
        </view>
        <TfAction v-if="errors.trend" class="retry" @click="loadTrend">{{ errors.trend }} · 重试</TfAction>
        <text v-else-if="busy.trend && !trendItems.length" class="hint">正在加载…</text>
        <template v-else>
          <TrendBars title="完成任务" unit="项" :items="trendItems" :caption="busy.trend ? '更新中…' : trendCaption"
            :class="{ refreshing: busy.trend }" :aria-busy="busy.trend" />
          <text v-if="!busy.trend && !trendItems.some(item => item.count)" class="hint">这段时间暂无完成记录</text>
        </template>
      </view>

      <view class="section tf-card chart">
        <text class="section-title">优先级分布</text>
        <TfAction v-if="errors.priorities" class="retry" @click="loadPriorities">{{ errors.priorities }} · 重试</TfAction>
        <text v-else-if="busy.priorities && !priorityItems.length" class="hint">正在加载…</text>
        <template v-else>
          <text class="hint">全部任务 · 按优先级统计</text>
          <view role="table" aria-label="不同优先级的任务数" class="priorities">
            <view v-for="item in priorityItems" :key="item.priority" class="priority-row" role="row" tabindex="0"
              :title="`${priorityLabel(item.priority)}优先级：${item.count} 项`">
              <text role="rowheader">{{ priorityLabel(item.priority) }}</text>
              <view class="priority-track" aria-hidden="true">
                <view class="priority-bar" :style="{ width: `${priorityMax ? item.count / priorityMax * 100 : 0}%` }" />
              </view>
              <text role="cell">{{ item.count }} 项</text>
            </view>
          </view>
          <text v-if="!priorityMax" class="hint">暂无任务数据</text>
        </template>
      </view>

      <view class="section tf-card chart">
        <text class="section-title">复盘概览</text>
        <TfAction v-if="errors.reviews" class="retry" @click="loadReviews">{{ errors.reviews }} · 重试</TfAction>
        <text v-else-if="busy.reviews && !reviews" class="hint">正在加载…</text>
        <template v-else-if="reviews">
          <view class="metrics">
            <view v-for="metric in reviewMetrics" :key="metric.key" class="metric">
              <text class="metric-name">{{ metric.label }}</text>
              <text class="number"><CountUp :value="reviews[metric.key]" /></text>
            </view>
          </view>
          <text v-if="!reviews.totalCount" class="hint">还没有复盘，写下今天的收获吧。</text>
          <text class="section-title distribution">每日复盘日期分布</text>
          <TrendBars title="每日复盘" unit="篇" :items="reviewItems" caption="近 30 天 · 可横向滑动" />
          <text v-if="!reviewItems.some(item => item.count)" class="hint">近 30 天暂无每日复盘</text>
        </template>
      </view>
      <view class="section tf-card">
        <text class="section-title">最近复盘</text>
        <TfAction v-if="errors.reviews" class="retry" @click="loadReviews">加载失败，点击重试</TfAction>
        <text v-else-if="busy.reviews && !reviews" class="hint">正在加载…</text>
        <template v-else>
          <TfAction v-for="item in reviews?.recentReviews || []" :key="item.id" class="review-row" @click="openReview(item.id)">
            <view class="review-heading">
              <text>{{ item.title || `${item.reviewDate} 每日复盘` }}</text>
              <text class="review-type">{{ item.reviewType === 'DAILY' ? '每日' : '事项' }}</text>
            </view>
            <text class="summary">{{ item.summary || '暂无摘要' }}</text>
            <text class="review-date">{{ item.reviewDate }} ›</text>
          </TfAction>
          <text v-if="!reviews?.recentReviews?.length" class="hint">暂无复盘记录</text>
        </template>
      </view>
    </view>
  </view>
</template>

<script setup>
import { computed, reactive, ref } from 'vue'
import { onShow, onPullDownRefresh } from '@dcloudio/uni-app'
import TrendBars from '../../components/TrendBars.vue'
import CountUp from '../../components/CountUp.vue'
import SpotlightCard from '../../components/SpotlightCard.vue'
import { getOverview, getTaskTrend, getPriorityDistribution, getReviewStatistics } from '../../api/statistics'
import { priorityLabel } from '../../utils/task'
import { getToken } from '../../utils/request'

const overview = ref(null), trend = ref([]), priorityItems = ref([]), reviews = ref(null), dimension = ref('day')
const errors = reactive({}), busy = reactive({}), sequence = { overview: 0, trend: 0, priorities: 0, reviews: 0 }
const taskMetrics = [
  { key: 'totalCount', label: '任务总数' }, { key: 'doneCount', label: '已完成' },
  { key: 'todoCount', label: '待处理' }, { key: 'inProgressCount', label: '进行中' },
  { key: 'overdueCount', label: '已逾期' }, { key: 'completionRate', label: '完成率' }
]
const reviewMetrics = [{ key: 'totalCount', label: '累计复盘' }, { key: 'dailyCount', label: '每日复盘' }, { key: 'taskCount', label: '事项复盘' }]
const dimensions = [{ value: 'day', label: '日' }, { value: 'week', label: '周' }, { value: 'month', label: '月' }]
const trendCaption = computed(() => ({ day: '近 7 天', week: '近 8 周 · 周一开始', month: '近 6 个月' })[dimension.value])
const trendItems = computed(() => trend.value.map(item => ({ period: item.period, label: item.period.slice(5), count: item.completedCount })))
const reviewItems = computed(() => (reviews.value?.dateDistribution || []).map(item => ({ period: item.date, label: item.date.slice(5), count: item.count })))
const priorityMax = computed(() => Math.max(0, ...priorityItems.value.map(item => item.count)))
async function section(key, request, target) {
  const id = ++sequence[key], token = getToken()
  busy[key] = true; errors[key] = ''
  try { const result = await request(); if (id === sequence[key] && token === getToken()) target.value = result }
  catch (cause) { if (id === sequence[key] && token === getToken()) errors[key] = cause.message || '加载失败' }
  finally { if (id === sequence[key]) busy[key] = false }
}
const loadOverview = () => section('overview', getOverview, overview)
const loadTrend = () => section('trend', () => getTaskTrend(dimension.value), trend)
const loadPriorities = () => section('priorities', getPriorityDistribution, priorityItems)
const loadReviews = () => section('reviews', getReviewStatistics, reviews)
const refresh = () => Promise.all([loadOverview(), loadTrend(), loadPriorities(), loadReviews()])
function selectDimension(value) { if (dimension.value !== value) { dimension.value = value; loadTrend() } }
function openReview(id) { uni.navigateTo({ url: `/pages/review/detail?id=${id}` }) }
onShow(() => { if (!getToken()) { uni.reLaunch({ url: '/pages/login/index' }); return } refresh() })
onPullDownRefresh(async () => { try { await refresh() } finally { uni.stopPullDownRefresh() } })
</script>

<style scoped>
.dashboard { display: grid; grid-template-columns: minmax(0, 1.25fr) minmax(0, 1fr); gap: var(--tf-gap); }
.full { grid-column: 1 / -1; }
.section { padding: 22px 24px; }
.section-title { display: block; font-weight: 650; font-size: 18px; line-height: 1.5; }
.section-heading, .review-heading { display: flex; align-items: center; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
.section-heading .tf-action { padding: 5px 13px; }
.hint, .summary, .review-date { display: block; color: var(--tf-muted); margin-top: 8px; font-size: 13px; line-height: 1.55; overflow-wrap: anywhere; }
.metrics { display: grid; grid-template-columns: repeat(3,minmax(0,1fr)); gap: 12px; margin-top: 18px; }
.task-metrics { grid-template-columns: repeat(6,minmax(0,1fr)); }
.metric { display: flex; flex-direction: column; gap: 5px; }
.metric-name { display: flex; align-items: center; gap: 4px; color: var(--tf-muted); font-size: 14px; }
.number { color: var(--tf-ink); font-size: 28px; font-weight: 750; line-height: 1.25; letter-spacing: -.03em; overflow-wrap: anywhere; }
.section .retry { display: block; color: var(--tf-warning); font-size: 14px; padding: 14px 0; white-space: normal; overflow-wrap: anywhere; }
.chart { --chart-mark: var(--tf-cobalt-blue); --chart-link: var(--tf-cobalt-deep); }
.refreshing { opacity: .6; pointer-events: none; }
.priorities { margin-top: 16px; }
.priority-row { display: grid; grid-template-columns: 3em minmax(0,1fr) auto; align-items: center; gap: 12px; min-height: 47px; font-size: 14px; font-variant-numeric: tabular-nums; }
.priority-track { height: 10px; background: var(--tf-soft); }
.priority-bar { height: 100%; background: var(--chart-mark); border-radius: 0 4px 4px 0; }
.priority-row:hover .priority-bar, .priority-row:focus-visible .priority-bar { opacity: .8; }
.distribution { border-top: 1px solid var(--tf-line); margin-top: 22px; padding-top: 18px; }
.section .review-row { display: block; padding: 16px 0; width: 100%; text-align: left; white-space: normal; border-radius: 0; }
.review-row + .review-row { border-top: 1px solid var(--tf-line); }
.review-heading { font-weight: 600; overflow-wrap: anywhere; }
.review-type { font-size: 12px; padding: 3px 8px; border-radius: 6px; background: var(--tf-soft); color: var(--tf-cobalt-deep); }
.review-row:hover .review-heading, .review-date { color: var(--tf-cobalt-deep); }
.summary { display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; font-size: 14px; }
@media (max-width: 900px) {
  .dashboard { grid-template-columns: minmax(0,1fr); }
}
@media (max-width: 767px) {
  .statistics-page { padding: 20px 16px 36px; }
  .section { padding: 16px; }
  .section-title { font-size: 16px; }
  .task-metrics { grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 16px 8px; }
  .metric-name { font-size: 13px; }
  .number { font-size: 22px; }
}
@media (prefers-color-scheme: dark) {
  .dashboard {
    --tf-surface: #122c42;
    --tf-ink: #f0f7fc;
    --tf-muted: #b3cbdd;
    --tf-line: #39546a;
    --tf-soft: #203e56;
    --tf-cobalt-deep: #9ed8ff;
    --tf-warning: #ffce80;
    color: var(--tf-ink);
  }
  .chart { --chart-mark: #279af5; }
  .chart .tf-segments { background: #203e56; }
  .chart .tf-segments .tf-action:not(.is-active) { color: var(--tf-muted); }
  .chart .tf-segments .tf-action:not(.is-active):hover { background: #34506a; color: var(--tf-ink); }
}
@media (forced-colors: active), print {
  .priority-bar { background: repeating-linear-gradient(45deg, CanvasText 0 2px, Canvas 2px 4px); forced-color-adjust: none; }
}
</style>
