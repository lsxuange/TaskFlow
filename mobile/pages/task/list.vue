<template>
  <AppHeader />
  <view class="tasks-page tf-page">
    <view class="tf-heading">
      <view><text class="tf-title">我的任务</text><text v-if="hasLoaded && !error" class="tf-caption">共 {{ total }} 项任务</text></view>
      <MagneticButton @click="newTask"><uni-icons type="plusempty" size="17" color="currentColor" />新建任务</MagneticButton>
    </view>
    <view class="toolbar">
      <view class="tf-search tf-card">
        <uni-icons type="search" size="19" color="#526e85" />
        <input v-model="keyword" aria-label="搜索任务" placeholder="搜索任务名称或描述" maxlength="200" confirm-type="search" @confirm="load(true)" />
        <TfAction @click="load(true)">搜索</TfAction>
      </view>
      <TfAction class="filter-toggle" :aria-expanded="showFilters" :class="{ selected: showFilters || filterCount }" @click="showFilters = !showFilters">
        <uni-icons type="settings" size="17" color="currentColor" />筛选{{ filterCount ? ` (${filterCount})` : '' }}
      </TfAction>
      <view class="tf-segments" role="group" aria-label="任务视图">
        <TfAction :class="{ 'is-active': view === 'LIST' }" :aria-pressed="view === 'LIST'" @click="setView('LIST')">列表</TfAction>
        <TfAction :class="{ 'is-active': view === 'BOARD' }" :aria-pressed="view === 'BOARD'" @click="setView('BOARD')">看板</TfAction>
      </view>
    </view>
    <text v-if="settings.error" class="field-error" @click="loadDefaultView(true)">默认视图读取失败，正在使用本机视图 · 点击重试</text>
    <view v-if="showFilters" class="filter-panel tf-card">
      <view v-for="field in filterFields" :key="field.key" class="filter-row">
        <text>{{ field.label }}</text>
        <!-- #ifdef H5 -->
        <select v-model="filters[field.key]" :aria-label="field.label" class="filter-value">
          <option v-for="item in field.options" :key="item.value ?? 'all'" :value="item.value">{{ item.label }}</option>
        </select>
        <!-- #endif -->
        <!-- #ifndef H5 -->
        <picker :range="field.options" range-key="label" :value="Math.max(0, field.options.findIndex(item => item.value === filters[field.key]))"
          @change="filters[field.key] = field.options[$event.detail.value].value">
          <text class="filter-value">{{ field.options.find(item => item.value === filters[field.key])?.label || field.options[0].label }}</text>
        </picker>
        <!-- #endif -->
      </view>
      <view v-for="field in dateFields" :key="field.key" class="filter-row">
        <text>{{ field.label }}</text>
        <picker mode="date" :value="filters[field.key]" @change="filters[field.key] = $event.detail.value">
          <TfAction class="tf-link" :aria-label="field.label">{{ filters[field.key] || '请选择' }}</TfAction>
        </picker>
        <TfAction v-if="filters[field.key]" class="tf-link" @click="filters[field.key] = ''">清除</TfAction>
      </view>
      <text v-if="categoryError" class="field-error" @click="loadCategories">分类加载失败，点击重试</text>
      <text v-if="view === 'BOARD' && filters.status" class="subtitle">状态筛选仅在列表视图生效</text>
      <view class="filter-actions">
        <TfAction class="tf-btn tf-btn-plain" @click="resetFilters">重置</TfAction>
        <TfAction class="tf-btn tf-btn-primary" @click="applyFilters">应用筛选</TfAction>
      </view>
    </view>
    <view v-if="filterCount || appliedKeyword" class="filter-summary"><text>已筛选 {{ filterCount }} 项{{ appliedKeyword ? ` · ${appliedKeyword}` : '' }}{{ view === 'BOARD' && applied.status ? '（状态仅列表生效）' : '' }}</text><TfAction class="tf-link" @click="clearAll">清空</TfAction></view>
    <EmptyState v-if="error" title="任务加载失败" :description="error" action="重试" error @action="load(true)" />
    <view v-else-if="loading && !hasLoaded" class="loading-text">正在加载任务…</view>
    <template v-else-if="view === 'LIST'">
      <EmptyState v-if="!tasks.length && hasLoaded" :title="filterCount || appliedKeyword ? '没有匹配的任务' : '还没有任务'" description="从一件重要的小事开始，安排你的下一步。" :action="filterCount || appliedKeyword ? '清空筛选' : '创建第一个任务'" @action="filterCount || appliedKeyword ? clearAll() : newTask()" />
      <view v-else class="task-list">
        <TaskCard v-for="task in tasks" :key="task.id" :task="task" :busy="mutating" @open="openTask" @status="changeStatus" @priority="changePriority" />
      </view>
      <TfAction v-if="tasks.length && tasks.length < total" class="load-more" :disabled="loading" @click="load(false)">{{ loading ? '加载中…' : '加载更多' }}</TfAction>
      <text v-else-if="tasks.length" class="load-more">已显示全部任务</text>
    </template>
    <scroll-view v-else scroll-x class="board-scroll">
      <view class="board">
        <view v-for="column in statuses" :key="column.value" class="board-column">
          <view class="column-title">{{ column.label }} <text>{{ board.counts?.[column.value] || 0 }}</text></view>
          <TaskCard v-for="task in board[column.value] || []" :key="task.id" :task="task" :busy="mutating" compact
            @open="openTask" @status="changeStatus" @priority="changePriority" />
          <text v-if="!board[column.value]?.length" class="column-empty">暂无任务</text>
          <text v-if="board.counts?.[column.value] > 100" class="subtitle">仅展示前 100 项，请筛选缩小范围</text>
        </view>
      </view>
    </scroll-view>
  </view>
</template>

<script setup>
import { useSettingsStore } from '../../store/settings'
import { computed, reactive, ref } from 'vue'
import { onShow, onReachBottom, onPullDownRefresh } from '@dcloudio/uni-app'
import TaskCard from '../../components/TaskCard.vue'
import MagneticButton from '../../components/MagneticButton.vue'
import EmptyState from '../../components/EmptyState.vue'
import { listTasks, getTaskBoard, listCategories, updateTaskStatus, updateTaskPriority } from '../../api/task'
import { statuses, priorities, statusLabel, confirmAction, selectPriority } from '../../utils/task'
import { getToken } from '../../utils/request'

const tasks = ref([]), total = ref(0), page = ref(0), loading = ref(false), hasLoaded = ref(false), error = ref('')
const keyword = ref(''), appliedKeyword = ref(''), view = ref('LIST'), showFilters = ref(false), mutating = ref(false)
const board = ref({}), categories = ref([]), categoryError = ref(false)
const emptyFilters = () => ({ status: '', priority: '', categoryId: null, dateField: '', startDate: '', endDate: '' })
const filters = reactive(emptyFilters()), applied = ref(emptyFilters())
const statusOptions = [{ value: '', label: '全部状态' }, ...statuses]
const priorityOptions = [{ value: '', label: '全部优先级' }, ...priorities]
const dateOptions = [{ value: '', label: '不筛选日期' }, { value: 'plan', label: '计划日期' }, { value: 'deadline', label: '截止日期' }, { value: 'reminder', label: '提醒日期' }]
const filterFields = computed(() => [
  { key: 'status', label: '状态', options: statusOptions },
  { key: 'priority', label: '优先级', options: priorityOptions },
  { key: 'categoryId', label: '分类', options: [{ value: null, label: '全部分类' }, ...categories.value.map(c => ({ value: c.id, label: c.name }))] },
  { key: 'dateField', label: '日期类型', options: dateOptions }
])
const dateFields = [{ key: 'startDate', label: '开始日期' }, { key: 'endDate', label: '结束日期' }]
const filterCount = computed(() => Object.values(applied.value).filter(Boolean).length)
let sequence = 0
const settings = useSettingsStore()
let viewToken = '', appliedDefault = '', viewSequence = 0

onShow(async () => {
  if (!getToken()) { uni.reLaunch({ url: '/pages/login/index' }); return }
  await loadDefaultView()
  if (!getToken()) return
  loadCategories(); load(true)
})
async function loadDefaultView(force = false) {
  const token = getToken(), id = ++viewSequence
  if (viewToken !== token) { viewToken = token; appliedDefault = ''; view.value = 'LIST' }
  await settings.load(force)
  if (token !== getToken() || id !== viewSequence) return
  const next = settings.confirmed.defaultTaskView
  const signature = `${next}:${settings.defaultVersion}`
  if (appliedDefault !== signature) { view.value = next; appliedDefault = signature; hasLoaded.value = false; if (force) await load(true) }
}
onReachBottom(() => load(false))
onPullDownRefresh(async () => { await Promise.all([loadCategories(), load(true)]); uni.stopPullDownRefresh() })

async function loadCategories() {
  try { categories.value = await listCategories(); categoryError.value = false } catch { categoryError.value = true }
}
async function load(reset = true) {
  if (!reset && (loading.value || view.value !== 'LIST' || tasks.value.length >= total.value)) return
  const requestId = ++sequence
  const nextPage = reset ? 1 : page.value + 1
  if (reset) appliedKeyword.value = keyword.value.trim()
  const query = Object.fromEntries(Object.entries(applied.value).filter(([, value]) => value !== '' && value !== null))
  if (appliedKeyword.value) query.keyword = appliedKeyword.value
  if (view.value === 'BOARD') delete query.status
  loading.value = true; error.value = ''
  try {
    if (view.value === 'BOARD') {
      const result = await getTaskBoard(query)
      if (requestId !== sequence) return
      board.value = result; total.value = Object.values(result.counts).reduce((a, b) => a + b, 0)
    } else {
      const result = await listTasks({ ...query, page: nextPage, pageSize: 10 })
      if (requestId !== sequence) return
      tasks.value = reset ? result.records : [...tasks.value, ...result.records]
      total.value = result.total; page.value = nextPage
    }
    hasLoaded.value = true
  } catch (cause) { if (requestId === sequence) error.value = cause.message }
  finally { if (requestId === sequence) loading.value = false }
}
function applyFilters() {
  if ((filters.startDate || filters.endDate) && !filters.dateField) { uni.showToast({ title: '请选择日期类型', icon: 'none' }); return }
  if (filters.startDate && filters.endDate && filters.startDate > filters.endDate) { uni.showToast({ title: '开始日期不能晚于结束日期', icon: 'none' }); return }
  applied.value = { ...filters }; showFilters.value = false; load(true)
}
function resetFilters() { Object.assign(filters, emptyFilters()) }
function clearAll() { resetFilters(); applied.value = emptyFilters(); keyword.value = ''; load(true) }
function setView(value) { if (view.value !== value) { view.value = value; hasLoaded.value = false; load(true) } }
function newTask() { uni.navigateTo({ url: '/pages/task/edit' }) }
function openTask(id) { uni.navigateTo({ url: `/pages/task/detail?id=${id}` }) }
async function changeStatus(task, status) {
  if (mutating.value) return
  mutating.value = true
  try {
    if (!await confirmAction('变更任务状态', `确认将“${task.title}”设为${statusLabel(status)}？`)) return
    await updateTaskStatus(task.id, status); uni.showToast({ title: '状态已更新', icon: 'success' }); await load(true)
  } catch { /* request displays failure; keep current UI */ } finally { mutating.value = false }
}
async function changePriority(task) {
  if (mutating.value) return
  mutating.value = true
  try {
    const priority = await selectPriority()
    if (!priority || priority === task.priority) return
    await updateTaskPriority(task.id, priority); await load(true)
    uni.showToast({ title: '优先级已更新', icon: 'success' })
  } catch { /* request displays failure */ } finally { mutating.value = false }
}
</script>

<style scoped>
.toolbar { display: flex; align-items: center; gap: 12px; margin-bottom: 20px; }
.tf-search { flex: 1; max-width: 650px; }
.toolbar .filter-toggle { min-height: 44px; padding: 0 16px; background: white; border: 1px solid var(--tf-line); color: var(--tf-ink); font-size: 14px; }
.toolbar .filter-toggle.selected { border-color: var(--tf-cobalt-blue); color: var(--tf-cobalt-deep); background: var(--tf-soft); }
.tf-segments { margin-left: auto; }
.subtitle { display: block; margin-top: 10px; font-size: 13px; color: var(--tf-muted); }
.filter-panel { display: grid; grid-template-columns: repeat(3,minmax(0,1fr)); column-gap: 24px; padding: 8px 20px 18px; margin-bottom: 18px; }
.filter-row { display: flex; align-items: center; justify-content: space-between; gap: 8px; padding: 6px 0; min-height: 48px; border-bottom: 1px solid var(--tf-line); font-size: 14px; }
.filter-value { min-width: 0; max-width: 65%; height: 36px; border: 0; border-radius: 6px; color: var(--tf-cobalt-deep); background: transparent; font: inherit; text-overflow: ellipsis; text-align: right; cursor: pointer; }
.filter-value:focus-visible { outline: 2px solid var(--tf-cobalt-blue); }
.filter-row picker { min-width: 0; overflow-wrap: anywhere; }
.filter-actions, .filter-panel .field-error, .filter-panel .subtitle { grid-column: 1 / -1; }
.filter-actions { display: flex; justify-content: flex-end; gap: 12px; margin-top: 16px; }
.filter-summary { display: flex; justify-content: space-between; align-items: center; gap: 12px; margin-bottom: 14px; color: var(--tf-muted); font-size: 14px; overflow-wrap: anywhere; }
.filter-summary .tf-link { flex-shrink: 0; }
.loading-text, .tasks-page .load-more { display: block; padding: 14px; margin: auto; text-align: center; font-size: 14px; color: var(--tf-muted); }
.task-list { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 0 var(--tf-gap); }
.board-scroll { width: 100%; }
.board { display: flex; gap: 16px; align-items: flex-start; padding: 2px 0 12px; }
.board-column { flex: 1 1 0; min-width: 226px; min-height: 250px; padding: 14px; background: rgba(201,226,246,.48); border: 1px solid var(--tf-line); border-radius: var(--tf-radius); }
.column-title { display: flex; align-items: center; gap: 10px; margin: 4px 4px 16px; font-weight: 650; }
.column-title text { padding: 2px 9px; background: white; border-radius: 10px; color: var(--tf-muted); font-size: 13px; font-variant-numeric: tabular-nums; }
.column-empty { display: block; text-align: center; padding: 52px 0; color: var(--tf-muted); }
@media (max-width: 960px) {
  .board { gap: 10px; }
  .board-column { padding: 9px; }
  .filter-panel { grid-template-columns: repeat(2,minmax(0,1fr)); }
}
@media (max-width: 767px) {
  .tasks-page { padding: 20px 16px 36px; }
  .toolbar { flex-wrap: wrap; gap: 12px; margin-bottom: 14px; }
  .tf-search { flex: 0 0 100%; max-width: none; }
  .filter-panel, .task-list { grid-template-columns: minmax(0,1fr); }
  .board-column { flex: 0 0 min(82vw, 340px); }
}
</style>
