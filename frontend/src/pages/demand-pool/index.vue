<template>
  <AppHeader />
  <div class="pool-page tf-page">
    <div class="tf-heading">
      <div><span class="tf-title">需求池</span><span v-if="hasLoaded && !error" class="tf-caption">共 {{ stats.total }} 项未完成任务</span></div>
      <MagneticButton @click="newTask"><TfIcon type="plusempty" size="17" color="currentColor" />新建需求</MagneticButton>
    </div>
    <div class="toolbar">
      <div class="tf-search tf-card"><TfIcon type="search" size="19" color="#526e85" /><input v-model="keyword" aria-label="搜索需求" placeholder="搜索需求名称或描述" maxlength="200" @keyup.enter="reload" /><TfAction @click="reload">搜索</TfAction></div>
      <TfAction class="filter-toggle" :class="{ selected: showFilters || filterCount }" @click="showFilters = !showFilters"><TfIcon type="settings" size="17" color="currentColor" />筛选{{ filterCount ? ` (${filterCount})` : '' }}</TfAction>
      <select v-model="sort" aria-label="排序方式" class="sort-select" @change="reload"><option value="created">最新创建</option><option value="priority">优先级</option></select>
    </div>
    <div v-if="showFilters" class="filter-panel tf-card">
      <label>状态<select v-model="filters.status"><option value="">全部状态</option><option v-for="item in poolStatuses" :key="item.value" :value="item.value">{{ item.label }}</option></select></label>
      <label>优先级<select v-model="filters.priority"><option value="">全部优先级</option><option v-for="item in priorities" :key="item.value" :value="item.value">{{ item.label }}</option></select></label>
      <label>分类<select v-model="filters.categoryId"><option :value="null">全部分类</option><option v-for="item in categories" :key="item.id" :value="item.id">{{ item.name }}</option></select></label>
      <div class="filter-actions"><TfAction class="tf-btn tf-btn-plain" @click="resetFilters">重置</TfAction><TfAction class="tf-btn tf-btn-primary" @click="reload">应用筛选</TfAction></div>
    </div>
    <div v-if="hasLoaded && !error" class="stats"><div v-for="item in statCards" :key="item.key" class="stat-card tf-card"><span>{{ item.label }}</span><strong>{{ item.value }}</strong></div></div>
    <EmptyState v-if="error" title="需求池加载失败" :description="error" action="重试" error @action="reload" />
    <div v-else-if="loading && !hasLoaded" class="loading" role="status">正在加载需求池…</div>
    <template v-else>
      <div v-if="tasks.length" class="selection-bar"><label><input type="checkbox" :checked="allSelected" @change="toggleAll($event.target.checked)" /> 全选当前页</label><span v-if="selected.size">已选 {{ selected.size }} 项</span><TfAction v-if="selected.size" class="tf-btn tf-btn-primary" @click="openBatchPlan">批量安排/改期</TfAction></div>
      <EmptyState v-if="!tasks.length && hasLoaded" title="需求池为空" description="未完成任务会一直保留在需求池，也可以安排到日程。" action="创建第一个需求" @action="newTask" />
      <div v-else class="task-list"><TaskCard v-for="task in tasks" :key="task.id" :task="task" :busy="busy" @open="openTask" @status="changeStatus" @priority="changePriority"><template #actions><label class="task-select" @click.stop><input type="checkbox" :checked="selected.has(task.id)" @change="toggleTask(task.id, $event.target.checked)" /> 选择</label><TfAction :disabled="busy" @click.stop="openPlan(task)">{{ task.planDate ? '修改日期' : '安排日期' }}</TfAction><TfAction :disabled="busy" @click.stop="editTask(task.id)">编辑</TfAction><TfAction class="danger" :disabled="busy" @click.stop="removeTask(task)">删除</TfAction></template></TaskCard></div>
      <TfAction v-if="tasks.length < total" class="load-more" :disabled="loading" @click="load(false)">{{ loading ? '加载中…' : '加载更多' }}</TfAction>
    </template>
    <TfPopup ref="planPopup" :title="batchMode ? '批量安排日期' : (planTask?.planDate ? '修改计划日期' : '安排日期')" :dismissible="!busy"><div class="plan-panel"><span class="panel-title">{{ batchMode ? `批量安排 ${selected.size} 项` : (planTask?.planDate ? '修改计划日期' : '安排日期') }}</span><span v-if="planTask" class="plan-task-title">{{ planTask.title }}</span><TfDate v-model="planValue" label="计划日期" :disabled="busy" :end="planEnd" /><div class="plan-buttons"><button :disabled="busy" @click="planPopup.close()">取消</button><button class="primary" :disabled="busy" @click="savePlan">确认安排</button></div></div></TfPopup>
  </div>
</template>

<script setup>
import { computed, reactive, ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import AppHeader from '../../components/AppHeader.vue'
import TfDate from '../../components/TfDate.vue'
import TfPopup from '../../components/TfPopup.vue'
import TaskCard from '../../components/TaskCard.vue'
import EmptyState from '../../components/EmptyState.vue'
import MagneticButton from '../../components/MagneticButton.vue'
import { listCategories, updateTaskPlanDate, updateTaskStatus, updateTaskPriority, deleteTask } from '../../api/task'
import { listDemandPool, getDemandPoolStats, batchScheduleDemandPool } from '../../api/demandPool'
import { statuses, priorities, statusLabel, confirmAction, selectPriority } from '../../utils/task'
import { toast } from '../../utils/ui'

const router = useRouter()
const tasks = ref([]), total = ref(0), page = ref(0), loading = ref(false), hasLoaded = ref(false), error = ref('')
const keyword = ref(''), sort = ref('created'), showFilters = ref(false), busy = ref(false), categories = ref([]), selected = ref(new Set())
const filters = reactive({ status: '', priority: '', categoryId: null }), stats = ref({ total: 0, byStatus: {}, byPriority: {}})
const poolStatuses = statuses.filter(item => item.value !== 'DONE')
const planPopup = ref(null), planTask = ref(null), planValue = ref(''), batchMode = ref(false)
let sequence = 0
const filterCount = computed(() => Object.values(filters).filter(Boolean).length)
const allSelected = computed(() => Boolean(tasks.value.length) && tasks.value.every(task => selected.value.has(task.id)))
const planEnd = computed(() => batchMode.value ? '9999-12-31' : (planTask.value?.deadline || '9999-12-31'))
const statCards = computed(() => [
  { key: 'total', label: '需求总数', value: stats.value.total || 0 },
  { key: 'todo', label: '待处理', value: stats.value.byStatus?.TODO || 0 },
  { key: 'progress', label: '进行中', value: stats.value.byStatus?.IN_PROGRESS || 0 },
  { key: 'urgent', label: '紧急需求', value: stats.value.byPriority?.URGENT || 0 }
])
onMounted(() => { loadCategories(); reload() })
async function loadCategories() { try { categories.value = await listCategories() } catch { /* list can still render */ } }
function params() { return { ...Object.fromEntries(Object.entries(filters).filter(([, value]) => value !== '' && value !== null)), ...(keyword.value.trim() ? { keyword: keyword.value.trim() } : {}), sort: sort.value } }
async function reload() { selected.value = new Set(); await Promise.all([load(true), loadStats()]) }
async function loadStats() { try { stats.value = await getDemandPoolStats(params()) } catch { /* list error remains primary */ } }
async function load(reset = true) {
  const requestId = ++sequence, next = reset ? 1 : page.value + 1
  loading.value = true; error.value = ''
  try { const result = await listDemandPool({ ...params(), page: next, pageSize: 10 }); if (requestId !== sequence) return; tasks.value = reset ? result.records : [...tasks.value, ...result.records]; total.value = result.total; page.value = next; hasLoaded.value = true }
  catch (cause) { if (requestId === sequence) error.value = cause.message }
  finally { if (requestId === sequence) loading.value = false }
}
function resetFilters() { Object.assign(filters, { status: '', priority: '', categoryId: null }) }
function newTask() { router.push('/pages/task/edit?from=demand-pool') }
function openTask(id) { router.push(`/pages/task/detail?id=${id}&from=demand-pool`) }
function editTask(id) { router.push(`/pages/task/edit?id=${id}&from=demand-pool`) }
async function removeTask(task) { if (busy.value) return; if (!await confirmAction('删除需求', '删除后提醒与状态历史一并清除，确认删除？')) return; busy.value = true; try { await deleteTask(task.id); toast('需求已删除', 'success'); await reload() } catch { /* request displays failure */ } finally { busy.value = false } }
function toggleTask(id, checked) { const next = new Set(selected.value); checked ? next.add(id) : next.delete(id); selected.value = next }
function toggleAll(checked) { selected.value = checked ? new Set(tasks.value.map(task => task.id)) : new Set() }
function openPlan(task) { if (busy.value) return; batchMode.value = false; planTask.value = task; planValue.value = task.planDate || ''; planPopup.value.open() }
function openBatchPlan() { if (busy.value || !selected.value.size) return; batchMode.value = true; planTask.value = null; planValue.value = ''; planPopup.value.open() }
async function savePlan() {
  if (busy.value || !planValue.value) return
  busy.value = true
  try { const changing = !batchMode.value && Boolean(planTask.value?.planDate); if (batchMode.value) await batchScheduleDemandPool([...selected.value], planValue.value); else await updateTaskPlanDate(planTask.value.id, planValue.value); planPopup.value.close(); toast(changing ? '计划日期已更新' : '已安排到日程', 'success'); await reload() }
  catch (cause) { toast(cause.message) } finally { busy.value = false }
}
async function changeStatus(task, status) { if (busy.value) return; busy.value = true; try { if (!await confirmAction('变更任务状态', `确认将“${task.title}”设为${statusLabel(status)}？`)) return; await updateTaskStatus(task.id, status); await reload() } finally { busy.value = false } }
async function changePriority(task) { if (busy.value) return; busy.value = true; try { const value = await selectPriority(); if (value && value !== task.priority) { await updateTaskPriority(task.id, value); await reload() } } finally { busy.value = false } }
</script>

<style scoped>
.toolbar { display:flex; align-items:center; gap:12px; margin-bottom:18px; }.tf-search { flex:1; max-width:650px; }.filter-toggle,.sort-select { min-height:44px; padding:0 14px; background:white; border:1px solid var(--tf-line); color:var(--tf-ink); font:inherit; }.filter-toggle.selected { border-color:var(--tf-cobalt-blue); color:var(--tf-cobalt-deep); }.sort-select { border-radius:10px; }.filter-panel { display:grid; grid-template-columns:repeat(3,1fr); gap:16px; padding:18px 20px; margin-bottom:18px; }.filter-panel label { display:flex; align-items:center; justify-content:space-between; gap:10px; }.filter-panel select { max-width:65%; height:36px; border:0; color:var(--tf-cobalt-deep); background:transparent; }.filter-actions { grid-column:1/-1; display:flex; justify-content:flex-end; gap:12px; }.stats { display:grid; grid-template-columns:repeat(4,1fr); gap:14px; margin-bottom:20px; }.stat-card { padding:16px 20px; color:var(--tf-muted); }.stat-card strong { display:block; margin-top:6px; color:var(--tf-ink); font-size:28px; }.selection-bar { display:flex; align-items:center; gap:16px; padding:12px 16px; margin-bottom:14px; background:var(--tf-soft); border-radius:12px; }.selection-bar label,.task-select { font-size:13px; color:var(--tf-muted); }.selection-bar .tf-btn { margin-left:auto; min-height:38px; }.task-select { display:inline-flex; align-items:center; gap:5px; }.loading,.load-more { padding:24px; text-align:center; color:var(--tf-muted); }.plan-panel { padding:16px; }.panel-title,.plan-task-title { display:block; font-weight:650; }.plan-task-title { margin:10px 0; color:var(--tf-muted); font-weight:400; }.plan-buttons { display:flex; gap:12px; margin-top:16px; }.plan-buttons button { flex:1; min-height:40px; border:0; border-radius:9px; }.plan-buttons .primary { color:white; background:var(--tf-cobalt-deep); }@media(max-width:767px){.pool-page{padding:20px 16px 80px}.toolbar{flex-wrap:wrap}.tf-search{flex:0 0 100%;max-width:none}.filter-panel{grid-template-columns:1fr}.stats{grid-template-columns:repeat(2,1fr)}.selection-bar{flex-wrap:wrap}.selection-bar .tf-btn{margin-left:0}}
</style>
