<template>
  <AppHeader />
  <div class="pool-page tf-page">
    <div class="pool-hero">
      <div class="tf-heading">
        <div><span class="tf-title">需求池</span><span v-if="hasLoaded && !error" class="tf-caption">把还没排进日程的想法，留在一片清晰的水面上</span></div>
        <MagneticButton @click="newTask"><TfIcon type="plusempty" size="17" color="currentColor" />新建需求</MagneticButton>
      </div>
      <div class="wave-lines" aria-hidden="true"><span /><span /><span /></div>
    </div>
    <div class="toolbar">
      <div class="tf-search tf-card"><TfIcon type="search" size="19" color="#526e85" /><input v-model="keyword" aria-label="搜索需求" placeholder="搜索需求名称或描述" maxlength="200" @keyup.enter="reload" /><TfAction @click="reload">搜索</TfAction></div>
      <TfAction class="filter-toggle" :class="{ selected: showFilters || filterCount }" @click="showFilters = !showFilters"><TfIcon type="settings" size="17" color="currentColor" />筛选{{ filterCount ? ` (${filterCount})` : '' }}</TfAction>
      <select v-model="sort" aria-label="排序方式" class="sort-select" @change="reload"><option value="created">最新创建</option><option value="priority">优先级</option></select>
    </div>
    <div v-if="showFilters" class="filter-panel tf-card"><label>状态<select v-model="filters.status"><option value="">全部状态</option><option v-for="item in poolStatuses" :key="item.value" :value="item.value">{{ item.label }}</option></select></label><label>优先级<select v-model="filters.priority"><option value="">全部优先级</option><option v-for="item in priorities" :key="item.value" :value="item.value">{{ item.label }}</option></select></label><label>分类<select v-model="filters.categoryId"><option :value="null">全部分类</option><option v-for="item in categories" :key="item.id" :value="item.id">{{ item.name }}</option></select></label><div class="filter-actions"><TfAction class="tf-btn tf-btn-plain" @click="resetFilters">重置</TfAction><TfAction class="tf-btn tf-btn-primary" @click="reload">应用筛选</TfAction></div></div>
    <div v-if="hasLoaded && !error" class="stats"><div v-for="item in statCards" :key="item.key" class="stat-card tf-card"><span>{{ item.label }}</span><strong>{{ item.value }}</strong></div></div>
    <EmptyState v-if="error" title="需求池加载失败" :description="error" action="重试" error @action="reload" />
    <div v-else-if="loading && !hasLoaded" class="loading" role="status">正在加载需求池…</div>
    <template v-else>
      <div v-if="tasks.length" class="selection-bar"><label><input type="checkbox" :checked="allSelected" @change="toggleAll($event.target.checked)" /> 全选当前页</label><span v-if="selected.size">已选 {{ selected.size }} 项</span><TfAction v-if="selected.size" class="tf-btn tf-btn-primary" @click="openBatchPlan">批量安排/改期</TfAction></div>
      <EmptyState v-if="!tasks.length && hasLoaded" title="需求池还是空的" description="新建的普通任务会先留在这里，安排后就会出现在日程中。" action="创建第一个需求" @action="newTask" />
      <div v-else class="pond" :class="{ dragging: Boolean(draggingTask) }" @dragover.prevent="onPondDragOver" @drop.prevent="onPondDrop">
        <div class="pond-label"><span>未安排需求</span><small>拖动卡片可以整理顺序；拖到右侧日程区安排日期</small></div>
        <div class="pond-grid">
          <div v-for="task in tasks" :key="task.id" class="pond-card-wrap" draggable="true" @dragstart="startDrag(task, $event)" @dragend="endDrag" @dragover.prevent="dragOverTask(task, $event)" @drop.prevent="dropOnTask(task, $event)">
            <TaskCard :task="task" :busy="busy" @open="openTask" @status="changeStatus" @priority="changePriority">
              <template #actions><label class="task-select" @click.stop><input type="checkbox" :checked="selected.has(task.id)" @change="toggleTask(task.id, $event.target.checked)" /> 选择</label><TfAction :disabled="busy" @click.stop="openPlan(task)">{{ task.planDate ? '修改日期' : '安排日期' }}</TfAction><TfAction :disabled="busy" @click.stop="editTask(task.id)">编辑</TfAction><TfAction class="danger" :disabled="busy" @click.stop="removeTask(task)">删除</TfAction></template>
            </TaskCard>
          </div>
        </div>
        <div v-if="draggingTask" class="drop-hint" aria-live="polite">正在整理「{{ draggingTask.title }}」</div>
      </div>
      <TfAction v-if="tasks.length < total" class="load-more" :disabled="loading" @click="load(false)">{{ loading ? '加载中…' : '加载更多' }}</TfAction>
      <div class="schedule-drop" :class="{ active: scheduleDragOver }" @dragover.prevent="scheduleDragOver = true" @dragleave="scheduleDragOver = false" @drop.prevent="dropToSchedule"><div class="drop-icon"><TfIcon type="calendar" size="23" color="currentColor" /></div><div><strong>拖到这里，安排进日程</strong><span>松开后选择计划日期，不会自动改变任务状态</span></div></div>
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
const filters = reactive({ status: '', priority: '', categoryId: null }), stats = ref({ total: 0, byStatus: {}, byPriority: {} })
const poolStatuses = statuses.filter(item => item.value !== 'DONE')
const planPopup = ref(null), planTask = ref(null), planValue = ref(''), batchMode = ref(false), draggingTask = ref(null), scheduleDragOver = ref(false)
let sequence = 0
const filterCount = computed(() => Object.values(filters).filter(Boolean).length)
const allSelected = computed(() => Boolean(tasks.value.length) && tasks.value.every(task => selected.value.has(task.id)))
const planEnd = computed(() => batchMode.value ? '9999-12-31' : (planTask.value?.deadline || '9999-12-31'))
const statCards = computed(() => [{ key: 'total', label: '池中需求', value: stats.value.total || 0 }, { key: 'todo', label: '待处理', value: stats.value.byStatus?.TODO || 0 }, { key: 'progress', label: '进行中', value: stats.value.byStatus?.IN_PROGRESS || 0 }, { key: 'urgent', label: '紧急需求', value: stats.value.byPriority?.URGENT || 0 }])
onMounted(() => { loadCategories(); reload() })
async function loadCategories() { try { categories.value = await listCategories() } catch { /* list can still render */ } }
function params() { return { ...Object.fromEntries(Object.entries(filters).filter(([, value]) => value !== '' && value !== null)), ...(keyword.value.trim() ? { keyword: keyword.value.trim() } : {}), sort: sort.value } }
async function reload() { selected.value = new Set(); await Promise.all([load(true), loadStats()]) }
async function loadStats() { try { stats.value = await getDemandPoolStats(params()) } catch { /* list error remains primary */ } }
async function load(reset = true) { const requestId = ++sequence, next = reset ? 1 : page.value + 1; loading.value = true; error.value = ''; try { const result = await listDemandPool({ ...params(), page: next, pageSize: 10 }); if (requestId !== sequence) return; tasks.value = reset ? result.records : [...tasks.value, ...result.records]; total.value = result.total; page.value = next; hasLoaded.value = true } catch (cause) { if (requestId === sequence) error.value = cause.message } finally { if (requestId === sequence) loading.value = false } }
function resetFilters() { Object.assign(filters, { status: '', priority: '', categoryId: null }) }
function newTask() { router.push('/pages/task/edit?from=demand-pool') }
function openTask(id) { router.push(`/pages/task/detail?id=${id}&from=demand-pool`) }
function editTask(id) { router.push(`/pages/task/edit?id=${id}&from=demand-pool`) }
async function removeTask(task) { if (busy.value) return; if (!await confirmAction('删除需求', '删除后提醒与状态历史一并清除，确认删除？')) return; busy.value = true; try { await deleteTask(task.id); toast('需求已删除', 'success'); await reload() } catch { /* request displays failure */ } finally { busy.value = false } }
function toggleTask(id, checked) { const next = new Set(selected.value); checked ? next.add(id) : next.delete(id); selected.value = next }
function toggleAll(checked) { selected.value = checked ? new Set(tasks.value.map(task => task.id)) : new Set() }
function openPlan(task) { if (busy.value) return; batchMode.value = false; planTask.value = task; planValue.value = task.planDate || ''; planPopup.value.open() }
function openBatchPlan() { if (busy.value || !selected.value.size) return; batchMode.value = true; planTask.value = null; planValue.value = ''; planPopup.value.open() }
function startDrag(task, event) { if (busy.value) return; draggingTask.value = task; event.dataTransfer.effectAllowed = 'move'; event.dataTransfer.setData('text/plain', String(task.id)) }
function endDrag() { draggingTask.value = null; scheduleDragOver.value = false }
function onPondDragOver() { scheduleDragOver.value = false }
function dragOverTask(task, event) { if (draggingTask.value && task.id !== draggingTask.value.id) event.currentTarget.classList.add('drag-target') }
function dropOnTask(task, event) { event.currentTarget.classList.remove('drag-target'); if (!draggingTask.value || task.id === draggingTask.value.id) return endDrag(); const from = tasks.value.findIndex(item => item.id === draggingTask.value.id), to = tasks.value.findIndex(item => item.id === task.id); const next = [...tasks.value]; next.splice(from, 1); next.splice(to, 0, draggingTask.value); tasks.value = next; toast('已调整视觉顺序', 'success'); endDrag() }
function onPondDrop() { if (draggingTask.value) { toast('已留在需求池中', 'success'); endDrag() } }
function dropToSchedule() { if (!draggingTask.value) return; const task = draggingTask.value; endDrag(); openPlan(task) }
async function savePlan() { if (busy.value || !planValue.value) return; busy.value = true; try { const changing = !batchMode.value && Boolean(planTask.value?.planDate); if (batchMode.value) await batchScheduleDemandPool([...selected.value], planValue.value); else await updateTaskPlanDate(planTask.value.id, planValue.value); planPopup.value.close(); toast(changing ? '计划日期已更新' : '已安排到日程', 'success'); await reload() } catch (cause) { toast(cause.message) } finally { busy.value = false } }
async function changeStatus(task, status) { if (busy.value) return; busy.value = true; try { if (!await confirmAction('变更任务状态', `确认将“${task.title}”设为${statusLabel(status)}？`)) return; await updateTaskStatus(task.id, status); await reload() } finally { busy.value = false } }
async function changePriority(task) { if (busy.value) return; busy.value = true; try { const value = await selectPriority(); if (value && value !== task.priority) { await updateTaskPriority(task.id, value); await reload() } } finally { busy.value = false } }
</script>

<style scoped>
.pool-hero { position: relative; margin: -4px 0 18px; padding: 0 0 14px; overflow: hidden; }.pool-hero .tf-heading { position: relative; z-index: 1; margin-bottom: 0; }.wave-lines { position: absolute; right: 2%; bottom: -42px; width: 360px; height: 100px; opacity: .72; transform: rotate(-3deg); }.wave-lines span { position: absolute; inset: 0; border-top: 1px solid rgba(3,141,236,.23); border-radius: 50%; }.wave-lines span:nth-child(2) { top: 19px; left: -30px; width: 390px; opacity: .7; }.wave-lines span:nth-child(3) { top: 39px; left: 30px; width: 300px; opacity: .55; }.toolbar { display:flex; align-items:center; gap:12px; margin-bottom:18px; }.tf-search { flex:1; max-width:650px; }.filter-toggle,.sort-select { min-height:44px; padding:0 14px; background:white; border:1px solid var(--tf-line); color:var(--tf-ink); font:inherit; }.filter-toggle.selected { border-color:var(--tf-cobalt-blue); color:var(--tf-cobalt-deep); }.sort-select { border-radius:10px; }.filter-panel { display:grid; grid-template-columns:repeat(3,1fr); gap:16px; padding:18px 20px; margin-bottom:18px; }.filter-panel label { display:flex; align-items:center; justify-content:space-between; gap:10px; }.filter-panel select { max-width:65%; height:36px; border:0; color:var(--tf-cobalt-deep); background:transparent; }.filter-actions { grid-column:1/-1; display:flex; justify-content:flex-end; gap:12px; }.stats { display:grid; grid-template-columns:repeat(4,1fr); gap:14px; margin-bottom:20px; }.stat-card { padding:16px 20px; color:var(--tf-muted); }.stat-card strong { display:block; margin-top:6px; color:var(--tf-ink); font-size:28px; }.selection-bar { display:flex; align-items:center; gap:16px; padding:12px 16px; margin-bottom:14px; background:var(--tf-soft); border-radius:12px; }.selection-bar label,.task-select { font-size:13px; color:var(--tf-muted); }.selection-bar .tf-btn { margin-left:auto; min-height:38px; }.pond { position: relative; padding:20px; border:1px solid rgba(139,201,232,.68); border-radius:20px; background:linear-gradient(145deg, rgba(221,244,255,.78), rgba(242,251,255,.96)); box-shadow:inset 0 1px 0 rgba(255,255,255,.9), 0 10px 30px rgba(24,107,151,.06); }.pond::before { content:''; position:absolute; inset:0; pointer-events:none; opacity:.6; border-radius:inherit; background:radial-gradient(ellipse at 85% 5%, rgba(255,255,255,.9), transparent 32%), repeating-radial-gradient(ellipse at 70% 10%, transparent 0 28px, rgba(3,141,236,.045) 29px 30px); }.pond-label { position:relative; z-index:1; display:flex; justify-content:space-between; align-items:baseline; gap:12px; margin-bottom:14px; color:var(--tf-ink); font-size:16px; font-weight:700; }.pond-label small { color:var(--tf-muted); font-size:12px; font-weight:400; }.pond-grid { position:relative; z-index:1; display:grid; grid-template-columns:repeat(2,minmax(0,1fr)); gap:14px; }.pond-card-wrap { min-width:0; }.pond-card-wrap.drag-target { outline:2px dashed var(--tf-cobalt-blue); outline-offset:5px; border-radius:17px; }.pond-card-wrap .task-card { height:100%; margin-bottom:0; background:rgba(255,255,255,.94); }.drop-hint { position:relative; z-index:1; margin-top:12px; padding:9px; border-radius:10px; background:rgba(3,141,236,.1); color:var(--tf-cobalt-deep); text-align:center; font-size:13px; }.schedule-drop { position:relative; z-index:1; display:flex; align-items:center; gap:12px; min-height:72px; padding:14px 18px; margin-top:16px; border:1px dashed #86bfdc; border-radius:15px; background:rgba(255,255,255,.7); color:var(--tf-cobalt-deep); transition:background .18s,border-color .18s,transform .18s; }.schedule-drop.active { border-color:var(--tf-cobalt-blue); background:#fff; transform:translateY(-2px); }.drop-icon { display:grid; place-items:center; width:40px; height:40px; border-radius:12px; background:var(--tf-soft); }.schedule-drop strong,.schedule-drop span { display:block; }.schedule-drop span { margin-top:3px; color:var(--tf-muted); font-size:12px; }.loading,.load-more { padding:24px; text-align:center; color:var(--tf-muted); }.plan-panel { padding:16px; }.panel-title,.plan-task-title { display:block; font-weight:650; }.plan-task-title { margin:10px 0; color:var(--tf-muted); font-weight:400; }.plan-buttons { display:flex; gap:12px; margin-top:16px; }.plan-buttons button { flex:1; min-height:40px; border:0; border-radius:9px; }.plan-buttons .primary { color:white; background:var(--tf-cobalt-deep); }.danger { color:#a53642 !important; }@media(max-width:900px){.pond-grid{grid-template-columns:1fr}}@media(max-width:767px){.pool-page{padding:20px 16px 80px}.toolbar{flex-wrap:wrap}.tf-search{flex:0 0 100%;max-width:none}.filter-panel{grid-template-columns:1fr}.stats{grid-template-columns:repeat(2,1fr)}.selection-bar{flex-wrap:wrap}.selection-bar .tf-btn{margin-left:0}.pond{padding:14px;border-radius:17px}.pond-label{display:block}.pond-label small{display:block;margin-top:4px}.schedule-drop{align-items:flex-start}}
</style>
