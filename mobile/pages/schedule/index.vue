<template>
  <AppHeader />
  <view class="schedule-page tf-page">
    <view class="tf-heading">
      <text class="tf-title">日程</text>
      <view class="heading-actions">
        <TfAction class="tf-btn tf-btn-plain" @click="openPool">需求池</TfAction>
        <TfAction class="tf-btn tf-btn-plain" @click="openUnscheduled">未安排</TfAction>
        <TfAction class="tf-btn tf-btn-primary" @click="newTask"><uni-icons type="plusempty" size="16" color="currentColor" />新建任务</TfAction>
      </view>
    </view>
    <view class="schedule-controls">
      <!-- #ifndef H5 -->
      <uni-segmented-control class="app-views" :current="viewIndex" :values="['日', '周', '月']" active-color="#006db8" @clickItem="setView($event.currentIndex)" />
      <!-- #endif -->
      <!-- #ifdef H5 -->
      <view class="tf-segments" role="group" aria-label="日程视图">
        <TfAction v-for="(label, index) in ['日', '周', '月']" :key="label" :class="{ 'is-active': viewIndex === index }"
          :aria-pressed="viewIndex === index" @click="viewIndex !== index && setView(index)">{{ label }}</TfAction>
      </view>
      <!-- #endif -->
      <view class="date-nav">
        <TfAction aria-label="上一周期" @click="move(-1)"><uni-icons type="arrow-left" color="currentColor" /></TfAction>
        <picker mode="date" :value="selected" start="1000-01-01" end="9999-12-31" @change="selectDate($event.detail.value)">
          <TfAction class="period-label" :aria-label="`选择日期，当前${periodLabel}`">{{ periodLabel }}</TfAction>
        </picker>
        <TfAction aria-label="下一周期" @click="move(1)"><uni-icons type="arrow-right" color="currentColor" /></TfAction>
        <TfAction @click="selectDate(todayShanghai())">今天</TfAction>
      </view>
    </view>
    <view class="schedule-content" :class="{ split: view !== 'DAY' }">
      <view v-if="view !== 'DAY'" class="calendar-card tf-card">
        <view v-if="periodLoading" class="inline-note" role="status">正在更新日历…</view>
        <TfAction v-if="periodError" class="error-note" @click="loadPeriod">日历统计加载失败，点击重试</TfAction>
        <MonthCalendar v-if="view === 'MONTH'" :selected="selected" :today="todayShanghai()" :counts="counts" @select="selectDate" />
        <view v-else class="week-strip">
          <TfAction v-for="(date, index) in weekDates" :key="date || index" class="week-day"
            :disabled="!date" :aria-pressed="date === selected" :aria-label="date || '不可选'"
            :class="{ selected: date === selected, today: date === todayShanghai() }" @click="selectDate(date)">
            <text>{{ weekdays[index] }}</text>
            <text class="day-number">{{ date ? Number(date.slice(-2)) : '—' }}</text>
            <text class="day-count">{{ counts[date]?.completed || 0 }}/{{ counts[date]?.total || 0 }}</text>
          </TfAction>
        </view>
      </view>
      <view class="day-agenda">
        <view class="day-heading">
          <text>{{ selected }} 的任务</text>
          <text v-if="day && !dayError && !dayLoading">{{ day.completed }} / {{ day.total }} 已完成</text>
        </view>
        <progress v-if="day && !dayError && !dayLoading" :percent="day.total ? Math.round(day.completed / day.total * 100) : 0" activeColor="#038dec" backgroundColor="#c9e2f6" :stroke-width="5" class="day-progress" />
        <EmptyState v-if="dayError" title="日程加载失败" :description="dayError" action="重试" error @action="loadDay" />
        <view v-else-if="dayLoading" class="loading" role="status">正在加载当日任务…</view>
        <template v-else-if="day">
          <EmptyState v-if="!day.tasks.length" title="这一天还没有安排任务" description="从未安排任务中挑一件，或新建一个计划。" action="查看未安排" @action="openUnscheduled" />
          <TaskCard v-for="task in day.tasks" :key="task.id" :task="task" :busy="busy" @open="openTask" @status="changeStatus" @priority="changePriority">
            <template #actions>
              <TfAction :disabled="busy" @click.stop="openPlan(task)">改期</TfAction>
              <TfAction :disabled="busy" @click.stop="removePlan(task)">{{ task.status === 'DONE' ? '取消计划' : '移回需求池' }}</TfAction>
            </template>
          </TaskCard>
        </template>
      </view>
    </view>
    <uni-popup ref="unscheduledPopup" type="bottom" background-color="#f5f7fb" :safe-area="true" @change="onUnscheduledChange">
      <view class="unscheduled-panel">
        <view class="panel-heading"><text>未安排任务</text><TfAction class="tf-link" :disabled="busy" @click="unscheduledPopup.close()">关闭</TfAction></view>
        <view class="tf-segments status-filters" role="group" aria-label="未安排任务状态">
          <TfAction v-for="(option, index) in statusOptions" :key="option.value" :aria-pressed="statusIndex === index" :class="{ 'is-active': statusIndex === index }" :disabled="busy" @click="filterUnscheduled(index)">{{ index === 0 ? '全部' : option.label }}</TfAction>
        </view>
        <scroll-view scroll-y class="unscheduled-scroll" @scrolltolower="loadUnscheduled(false)">
          <view class="unscheduled-content">
            <view v-if="unscheduledError" class="error-note" @click="loadUnscheduled(unscheduledPage === 0)">{{ unscheduledError }} · 点击重试</view>
            <EmptyState v-if="!unscheduledLoading && !unscheduledError && !unscheduled.length" title="暂无未安排任务" description="当前筛选下没有未安排的任务。" />
            <view v-for="task in unscheduled" :key="task.id" class="unscheduled-task tf-card">
              <view @click="openTask(task.id)">
                <TfAction class="unscheduled-title" @click.stop="openTask(task.id)">{{ task.title }}</TfAction>
                <view class="task-tags"><TaskTag :value="task.status" /><TaskTag :value="task.priority" type="priority" /></view>
                <text class="subtitle">{{ task.deadline ? `截止 ${task.deadline}` : '未设置截止日期' }}</text>
              </view>
              <TfAction class="tf-btn tf-btn-plain" :disabled="busy" @click="openPlan(task)">安排日期</TfAction>
            </view>
            <view class="load-more" @click="loadUnscheduled(false)">{{ unscheduledLoading ? '加载中…' : unscheduled.length < unscheduledTotal ? '点击或上拉加载更多' : unscheduled.length ? '已经到底了' : '' }}</view>
          </view>
        </scroll-view>
      </view>
    </uni-popup>
    <uni-popup ref="planPopup" type="bottom" background-color="#fff" :safe-area="true" :is-mask-click="!busy">
      <view class="plan-panel"><text class="panel-title">{{ planTask?.planDate ? '修改计划日期' : '安排日期' }}</text><text class="plan-task-title">{{ planTask?.title }}</text><uni-datetime-picker v-model="planValue" type="date" :clear-icon="false" :disabled="busy" :start="'1000-01-01'" :end="planTask?.deadline || '9999-12-31'" /><text v-if="planError" class="error-note">{{ planError }}</text><view class="plan-buttons"><button :disabled="busy" @click="planPopup.close()">取消</button><button class="primary" :loading="busy" :disabled="busy" @click="savePlan">确认安排</button></view></view>
    </uni-popup>
  </view>
</template>

<script setup>
import { computed, ref } from 'vue'
import { onShow, onHide, onPullDownRefresh } from '@dcloudio/uni-app'
import MonthCalendar from '../../components/MonthCalendar.vue'
import TaskCard from '../../components/TaskCard.vue'
import TaskTag from '../../components/TaskTag.vue'
import EmptyState from '../../components/EmptyState.vue'
import { getScheduleMonth, getScheduleWeek, getScheduleDay, getUnscheduledTasks } from '../../api/schedule'
import { updateTaskPlanDate, updateTaskStatus, updateTaskPriority } from '../../api/task'
import { todayShanghai, statuses, statusLabel, confirmAction, selectPriority } from '../../utils/task'
import { parseDate, addDays, weekStart, weekDates as calendarWeek, shiftPeriod } from '../../utils/schedule'
import { getToken } from '../../utils/request'

const view = ref('DAY'), selected = ref(todayShanghai()), counts = ref({}), day = ref(null)
const periodLoading = ref(false), periodError = ref(''), dayLoading = ref(false), dayError = ref(''), busy = ref(false)
const unscheduledPopup = ref(null), planPopup = ref(null), unscheduledOpen = ref(false)
const unscheduled = ref([]), unscheduledPage = ref(0), unscheduledTotal = ref(0), unscheduledLoading = ref(false), unscheduledError = ref(''), statusIndex = ref(0)
const planTask = ref(null), planValue = ref(''), planError = ref('')
const statusOptions = [{ value: '', label: '全部状态' }, ...statuses], weekdays = ['一', '二', '三', '四', '五', '六', '日']
const viewIndex = computed(() => ['DAY', 'WEEK', 'MONTH'].indexOf(view.value))
// Boundary weeks use the closest supported seven-day range.
const startOfWeek = computed(() => weekStart(selected.value) || '1000-01-01')
const apiWeekStart = computed(() => addDays(startOfWeek.value, 6) ? startOfWeek.value : '9999-12-25')
const weekDates = computed(() => calendarWeek(selected.value))
const periodLabel = computed(() => {
  if (view.value === 'MONTH') return `${selected.value.slice(0, 4)} 年 ${Number(selected.value.slice(5, 7))} 月`
  if (view.value === 'WEEK') {
    const dates = weekDates.value.filter(Boolean)
    return `${dates[0]} ～ ${dates[dates.length - 1].slice(5)}`
  }
  return selected.value
})
let daySequence = 0, periodSequence = 0, unscheduledSequence = 0, periodKey = ''

onShow(() => {
  if (!getToken()) { uni.reLaunch({ url: '/pages/login/index' }); return }
  refresh()
})
onHide(() => {
  ++daySequence; ++periodSequence; ++unscheduledSequence
  dayLoading.value = false; periodLoading.value = false; unscheduledLoading.value = false
  unscheduledPopup.value?.close(); planPopup.value?.close()
})
onPullDownRefresh(async () => { try { await refresh() } finally { uni.stopPullDownRefresh() } })

async function loadDay() {
  const sequence = ++daySequence, date = selected.value
  dayLoading.value = true; dayError.value = ''; day.value = null
  try {
    const result = await getScheduleDay(date)
    if (sequence === daySequence) day.value = result
  } catch (cause) { if (sequence === daySequence) dayError.value = cause.message }
  finally { if (sequence === daySequence) dayLoading.value = false }
}
async function loadPeriod() {
  const sequence = ++periodSequence
  periodError.value = ''
  if (view.value === 'DAY') { periodLoading.value = false; periodKey = ''; return }
  periodLoading.value = true
  const key = view.value === 'MONTH' ? `MONTH:${selected.value.slice(0, 7)}` : `WEEK:${apiWeekStart.value}`
  if (periodKey !== key) counts.value = {}
  periodKey = key
  try {
    const rows = view.value === 'MONTH' ? await getScheduleMonth(Number(selected.value.slice(0, 4)), Number(selected.value.slice(5, 7))) : await getScheduleWeek(apiWeekStart.value)
    if (sequence === periodSequence) counts.value = Object.fromEntries(rows.map(row => [row.date, row]))
  } catch (cause) { if (sequence === periodSequence) { periodError.value = cause.message; counts.value = {} } }
  finally { if (sequence === periodSequence) periodLoading.value = false }
}
async function refresh() {
  await Promise.all([loadDay(), loadPeriod(), unscheduledOpen.value ? loadUnscheduled(true) : Promise.resolve()])
}
function selectDate(value) {
  if (!parseDate(value)) return
  selected.value = value; loadDay(); loadPeriod()
}
function setView(index) { view.value = ['DAY', 'WEEK', 'MONTH'][index]; loadDay(); loadPeriod() }
function move(amount) {
  const date = shiftPeriod(selected.value, view.value, amount)
  if (date) selectDate(date)
  else uni.showToast({ title: '已到支持的日期边界', icon: 'none' })
}
function openTask(id) { if (!busy.value) uni.navigateTo({ url: `/pages/task/detail?id=${id}` }) }
function openPool() { if (!busy.value) uni.navigateTo({ url: '/pages/demand-pool/index' }) }
function newTask() { if (!busy.value) uni.navigateTo({ url: `/pages/task/edit?source=calendar&planDate=${selected.value}` }) }
function openUnscheduled() { unscheduledPopup.value.open(); unscheduledOpen.value = true; loadUnscheduled(true) }
function onUnscheduledChange(event) {
  unscheduledOpen.value = event.show
  if (!event.show) { ++unscheduledSequence; unscheduledLoading.value = false }
}
function filterUnscheduled(index) { statusIndex.value = Number(index); loadUnscheduled(true) }
async function loadUnscheduled(reset = true) {
  if (!reset && (unscheduledLoading.value || unscheduled.value.length >= unscheduledTotal.value)) return
  const sequence = ++unscheduledSequence
  const next = reset ? 1 : unscheduledPage.value + 1
  if (reset) { unscheduled.value = []; unscheduledPage.value = 0; unscheduledTotal.value = 0 }
  unscheduledLoading.value = true; unscheduledError.value = ''
  try {
    const status = statusOptions[statusIndex.value].value
    const result = await getUnscheduledTasks({ page: next, pageSize: 10, ...(status ? { status } : {}) })
    if (sequence !== unscheduledSequence) return
    unscheduled.value = reset ? result.records : [...unscheduled.value, ...result.records]
    unscheduledPage.value = next; unscheduledTotal.value = result.total
  } catch (cause) { if (sequence === unscheduledSequence) unscheduledError.value = cause.message }
  finally { if (sequence === unscheduledSequence) unscheduledLoading.value = false }
}
function openPlan(task) {
  if (busy.value) return
  planTask.value = task; planValue.value = task.planDate || selected.value; planError.value = ''
  planPopup.value.open()
}
async function savePlan() {
  if (busy.value || !planTask.value) return
  if (!parseDate(planValue.value)) { planError.value = '请选择有效的计划日期'; return }
  if (planTask.value.deadline && planValue.value > planTask.value.deadline) { planError.value = '计划日期不能晚于截止日期'; return }
  busy.value = true; planError.value = ''
  try {
    await updateTaskPlanDate(planTask.value.id, planValue.value)
    planPopup.value.close(); await refresh()
    uni.showToast({ title: '日程已更新', icon: 'success' })
  } catch (cause) { planError.value = cause.message }
  finally { busy.value = false }
}
async function removePlan(task) {
  if (busy.value) return
  busy.value = true
  try {
    if (!await confirmAction(task.status === 'DONE' ? '取消计划' : '移回需求池', task.status === 'DONE' ? `将“${task.title}”移出日程？` : `将“${task.title}”移回需求池？`)) return
    await updateTaskPlanDate(task.id, null); await refresh()
    uni.showToast({ title: task.status === 'DONE' ? '已取消计划' : '已移回需求池', icon: 'success' })
  } catch { /* request displays failure */ } finally { busy.value = false }
}
async function changeStatus(task, status) {
  if (busy.value) return
  busy.value = true
  try {
    if (!await confirmAction('变更任务状态', `确认将“${task.title}”设为${statusLabel(status)}？`)) return
    await updateTaskStatus(task.id, status); await refresh()
    uni.showToast({ title: '状态已更新', icon: 'success' })
  } catch { /* request displays failure */ } finally { busy.value = false }
}
async function changePriority(task) {
  if (busy.value) return
  busy.value = true
  try {
    const priority = await selectPriority()
    if (!priority || priority === task.priority) return
    await updateTaskPriority(task.id, priority); await refresh()
    uni.showToast({ title: '优先级已更新', icon: 'success' })
  } catch { /* request displays failure */ } finally { busy.value = false }
}
</script>

<style scoped>
.heading-actions, .date-nav, .panel-heading, .schedule-controls { display: flex; align-items: center; gap: 10px; }
.schedule-controls { justify-content: space-between; flex-wrap: wrap; margin-bottom: 24px; }
.schedule-controls .tf-segments { min-width: 190px; }
.app-views { flex: 1 0 100%; }
.date-nav .tf-action { min-width: 40px; min-height: 40px; padding: 0 10px; background: white; border: 1px solid var(--tf-line); color: var(--tf-cobalt-deep); font-size: 14px; }
.date-nav picker { flex: 1; min-width: 155px; text-align: center; }
.date-nav .period-label { width: 100%; padding: 0; background: transparent; border: 0; color: var(--tf-ink); font-size: 15px; font-weight: 600; }
.schedule-content.split { display: grid; grid-template-columns: minmax(0, 1.15fr) minmax(330px, 1fr); align-items: start; gap: 24px; }
.day-agenda { min-width: 0; }
.calendar-card { padding: 20px; }
.week-strip { display: grid; grid-template-columns: repeat(7, minmax(0,1fr)); gap: 4px; }
.week-strip .week-day { flex-direction: column; min-width: 0; text-align: center; padding: 14px 0; border-radius: 12px; border: 1px solid transparent; font-size: 13px; color: var(--tf-muted); }
.week-day.today { border-color: var(--tf-amber); }
.week-day.selected { background: var(--tf-cobalt-deep); color: #fff; }
.day-number { font-size: 18px; font-weight: 650; }
.day-count { font-size: 12px; overflow-wrap: anywhere; }
.day-heading { display: flex; justify-content: space-between; flex-wrap: wrap; gap: 6px; align-items: baseline; margin: 0 0 12px; font-size: 16px; font-weight: 650; }
.day-heading > text + text { font-size: 13px; font-weight: 500; color: var(--tf-muted); }
.day-progress { margin-bottom: 18px; border-radius: 5px; overflow: hidden; }
.panel-heading { margin-bottom: 14px; }
.panel-heading button { margin: 0; background: white; color: var(--tf-cobalt-deep); }
.subtitle { display: block; font-size: 13px; color: var(--tf-muted); margin-top: 5px; }
button.primary { color: white; background: var(--tf-cobalt-deep); }
.loading, .load-more { text-align: center; padding: 36rpx 12rpx; color: #86909c; font-size: 25rpx; }
.inline-note { text-align: center; color: #86909c; font-size: 23rpx; margin-bottom: 16rpx; }
.error-note { display: block; color: #cf323c; font-size: 25rpx; padding: 18rpx 0; }
.unscheduled-panel { padding: 28rpx 24rpx 0; }
.panel-heading { justify-content: space-between; font-weight: 650; font-size: 32rpx; }
.status-filters { display: flex; }
.status-filters .tf-action { flex: 1; padding: 9px 4px; font-size: 13px; }
.unscheduled-scroll { height: 55vh; }
.unscheduled-content { padding-top: 24rpx; padding-bottom: 20rpx; }
.unscheduled-task { padding: 24rpx; margin-bottom: 20rpx; display: flex; align-items: center; gap: 16rpx; }
.unscheduled-task > view { flex: 1; min-width: 0; }
.unscheduled-task .unscheduled-title { display: block; text-align: left; white-space: normal; font-size: 15px; font-weight: 650; overflow-wrap: anywhere; }
.task-tags { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 8px; }
.unscheduled-task .tf-btn { flex-shrink: 0; padding-inline: 12px; }
.plan-panel { padding: 32rpx 28rpx; }
.panel-title { display: block; font-size: 34rpx; font-weight: 650; }
.plan-task-title { display: block; font-size: 27rpx; color: #86909c; margin: 24rpx 0; overflow-wrap: anywhere; }
.plan-buttons { display: flex; gap: 24rpx; margin-top: 32rpx; }
.plan-buttons button { flex: 1; font-size: 28rpx; }
.unscheduled-panel, .plan-panel { max-width: 740px; margin: 0 auto; }
@media (hover: hover) and (pointer: fine) {
  .week-day:not(.selected):hover, .date-nav .tf-action:hover { background: var(--tf-soft); }
}
@media (min-width: 980px) {
  .schedule-content:not(.split) .day-agenda { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0 var(--tf-gap); }
  .day-agenda > :not(.task-card) { grid-column: 1 / -1; }
}
@media (max-width: 900px) {
  .schedule-content.split { grid-template-columns: minmax(0,1fr); gap: 20px; }
}
@media (max-width: 767px) {
  .schedule-page { padding: 20px 14px 36px; }
  .heading-actions { gap: 6px; }
  .heading-actions .tf-btn { min-height: 40px; padding: 0 11px; }
  .schedule-controls { gap: 14px; margin-bottom: 20px; }
  .schedule-controls .tf-segments, .date-nav { width: 100%; }
  .date-nav { gap: 4px; }
  .date-nav picker { min-width: 0; }
  .date-nav .period-label { font-size: 13px; }
  .calendar-card { padding: 14px 8px; }
  .week-strip { gap: 2px; }
  .week-strip .week-day { padding: 8px 0; font-size: 12px; }
  .day-number { font-size: 15px; }
  .day-count { font-size: 11px; }
}
</style>
