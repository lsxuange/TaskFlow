<template>
  <AppHeader />
  <view class="pool-page tf-page">
    <view class="tf-heading"><view><text class="tf-title">需求池</text><text v-if="loaded && !error" class="tf-caption">共 {{ stats.total }} 项未完成任务</text></view><MagneticButton @click="newTask"><uni-icons type="plusempty" size="17" color="currentColor" />新建需求</MagneticButton></view>
    <view class="toolbar"><view class="tf-search tf-card"><uni-icons type="search" size="19" color="#526e85" /><input v-model="keyword" aria-label="搜索需求" placeholder="搜索需求名称或描述" maxlength="200" confirm-type="search" @confirm="reload" /><TfAction @click="reload">搜索</TfAction></view><TfAction class="filter-toggle" @click="showFilters = !showFilters">筛选{{ filterCount ? ` (${filterCount})` : '' }}</TfAction></view>
    <view v-if="showFilters" class="filter-panel tf-card"><view v-for="field in filterFields" :key="field.key" class="filter-row"><text>{{ field.label }}</text><picker :range="field.options" range-key="label" :value="field.options.findIndex(item => item.value === filters[field.key])" @change="filters[field.key] = field.options[$event.detail.value].value"><text class="filter-value">{{ field.options.find(item => item.value === filters[field.key])?.label || field.options[0].label }}</text></picker></view><view class="filter-actions"><TfAction class="tf-btn tf-btn-plain" @click="resetFilters">重置</TfAction><TfAction class="tf-btn tf-btn-primary" @click="reload">应用筛选</TfAction></view></view>
    <view v-if="loaded && !error" class="stats"><view v-for="item in statCards" :key="item.key" class="stat-card tf-card"><text>{{ item.label }}</text><text class="stat-value">{{ item.value }}</text></view></view>
    <EmptyState v-if="error" title="需求池加载失败" :description="error" action="重试" error @action="reload" />
    <view v-else-if="loading && !loaded" class="loading">正在加载需求池…</view>
    <template v-else><view v-if="tasks.length" class="selection-bar"><label><checkbox :checked="allSelected" @click="toggleAll" />全选当前页</label><text v-if="selected.size">已选 {{ selected.size }} 项</text><TfAction v-if="selected.size" class="tf-btn tf-btn-primary" @click="openBatchPlan">批量安排/改期</TfAction></view><EmptyState v-if="!tasks.length && loaded" title="需求池为空" description="未完成任务会一直保留在需求池，也可以安排到日程。" action="创建第一个需求" @action="newTask" /><view v-else class="task-list"><TaskCard v-for="task in tasks" :key="task.id" :task="task" :busy="busy" @open="openTask" @status="changeStatus" @priority="changePriority"><template #actions><label class="task-select" @click.stop><checkbox :checked="selected.has(task.id)" @click.stop="toggleTask(task.id)" />选择</label><TfAction :disabled="busy" @click.stop="openPlan(task)">{{ task.planDate ? '修改日期' : '安排日期' }}</TfAction><TfAction :disabled="busy" @click.stop="editTask(task.id)">编辑</TfAction><TfAction :disabled="busy" @click.stop="removeTask(task)">删除</TfAction></template></TaskCard></view><TfAction v-if="tasks.length < total" class="load-more" :disabled="loading" @click="load(false)">{{ loading ? '加载中…' : '加载更多' }}</TfAction></template>
    <uni-popup ref="planPopup" type="bottom" background-color="#fff" :safe-area="true" :is-mask-click="!busy"><view class="plan-panel"><text class="panel-title">{{ batchMode ? `批量安排 ${selected.size} 项` : (planTask?.planDate ? '修改计划日期' : '安排日期') }}</text><text v-if="planTask" class="plan-task-title">{{ planTask.title }}</text><uni-datetime-picker v-model="planValue" type="date" :clear-icon="false" :disabled="busy" :start="'1000-01-01'" :end="planEnd" /><view class="plan-buttons"><button :disabled="busy" @click="planPopup.close()">取消</button><button class="primary" :disabled="busy" @click="savePlan">确认安排</button></view></view></uni-popup>
  </view>
</template>

<script setup>
import { computed, reactive, ref } from 'vue'
import { onShow, onPullDownRefresh } from '@dcloudio/uni-app'
import { useRouter } from 'vue-router'
import AppHeader from '../../components/AppHeader.vue'
import TaskCard from '../../components/TaskCard.vue'
import EmptyState from '../../components/EmptyState.vue'
import MagneticButton from '../../components/MagneticButton.vue'
import { listCategories, updateTaskPlanDate, updateTaskStatus, updateTaskPriority, deleteTask } from '../../api/task'
import { listDemandPool, getDemandPoolStats, batchScheduleDemandPool } from '../../api/demandPool'
import { statuses, priorities, statusLabel, confirmAction, selectPriority } from '../../utils/task'
import { getToken } from '../../utils/request'

const tasks = ref([]), total = ref(0), page = ref(0), loading = ref(false), loaded = ref(false), error = ref(''), categories = ref([]), keyword = ref(''), showFilters = ref(false), busy = ref(false), selected = ref(new Set())
const filters = reactive({ status: '', priority: '', categoryId: null }), stats = ref({ total: 0, byStatus: {}, byPriority: {} }), planPopup = ref(null), planTask = ref(null), planValue = ref(''), batchMode = ref(false)
const filterFields = computed(() => [{ key: 'status', label: '状态', options: [{ value: '', label: '全部状态' }, ...statuses.filter(item => item.value !== 'DONE')] }, { key: 'priority', label: '优先级', options: [{ value: '', label: '全部优先级' }, ...priorities] }, { key: 'categoryId', label: '分类', options: [{ value: null, label: '全部分类' }, ...categories.value.map(item => ({ value: item.id, label: item.name }))] }])
const filterCount = computed(() => Object.values(filters).filter(Boolean).length), allSelected = computed(() => tasks.value.length > 0 && tasks.value.every(item => selected.value.has(item.id))), planEnd = computed(() => planTask.value?.deadline || '9999-12-31')
const statCards = computed(() => [{ key: 'total', label: '需求总数', value: stats.value.total || 0 }, { key: 'todo', label: '待处理', value: stats.value.byStatus?.TODO || 0 }, { key: 'progress', label: '进行中', value: stats.value.byStatus?.IN_PROGRESS || 0 }, { key: 'urgent', label: '紧急需求', value: stats.value.byPriority?.URGENT || 0 }])
let sequence = 0
onShow(() => { if (!getToken()) { uni.reLaunch({ url: '/pages/login/index' }); return }; loadCategories(); reload() })
onPullDownRefresh(async () => { try { await reload() } finally { uni.stopPullDownRefresh() } })
async function loadCategories() { try { categories.value = await listCategories() } catch { /* list remains usable */ } }
function params() { return Object.fromEntries(Object.entries({ ...filters, ...(keyword.value.trim() ? { keyword: keyword.value.trim() } : {}) }).filter(([, value]) => value !== '' && value !== null)) }
async function reload() { selected.value = new Set(); await Promise.all([load(true), loadStats()]) }
async function loadStats() { try { stats.value = await getDemandPoolStats(params()) } catch { /* list error is primary */ } }
async function load(reset = true) { if (!reset && (loading.value || tasks.value.length >= total.value)) return; const id = ++sequence, next = reset ? 1 : page.value + 1; loading.value = true; error.value = ''; try { const result = await listDemandPool({ ...params(), page: next, pageSize: 10 }); if (id !== sequence) return; tasks.value = reset ? result.records : [...tasks.value, ...result.records]; total.value = result.total; page.value = next; loaded.value = true } catch (cause) { if (id === sequence) error.value = cause.message } finally { if (id === sequence) loading.value = false } }
function resetFilters() { Object.assign(filters, { status: '', priority: '', categoryId: null }) }
function newTask() { uni.navigateTo({ url: '/pages/task/edit?from=demand-pool' }) }
function openTask(id) { uni.navigateTo({ url: `/pages/task/detail?id=${id}&from=demand-pool` }) }
function editTask(id) { uni.navigateTo({ url: `/pages/task/edit?id=${id}&from=demand-pool` }) }
async function removeTask(task) { if (busy.value) return; if (!await confirmAction('删除需求', '删除后提醒与状态历史一并清除，确认删除？')) return; busy.value = true; try { await deleteTask(task.id); uni.showToast({ title: '需求已删除', icon: 'success' }); await reload() } catch { /* request displays failure */ } finally { busy.value = false } }
function toggleTask(id) { const next = new Set(selected.value); next.has(id) ? next.delete(id) : next.add(id); selected.value = next }
function toggleAll() { selected.value = allSelected.value ? new Set() : new Set(tasks.value.map(item => item.id)) }
function openPlan(task) { if (busy.value) return; batchMode.value = false; planTask.value = task; planValue.value = task.planDate || ''; planPopup.value.open() }
function openBatchPlan() { if (busy.value || !selected.value.size) return; batchMode.value = true; planTask.value = null; planValue.value = ''; planPopup.value.open() }
async function savePlan() { if (busy.value || !planValue.value) return; busy.value = true; try { const changing = !batchMode.value && Boolean(planTask.value?.planDate); if (batchMode.value) await batchScheduleDemandPool([...selected.value], planValue.value); else await updateTaskPlanDate(planTask.value.id, planValue.value); planPopup.value.close(); uni.showToast({ title: changing ? '计划日期已更新' : '已安排到日程', icon: 'success' }); await reload() } catch (cause) { uni.showToast({ title: cause.message, icon: 'none' }) } finally { busy.value = false } }
async function changeStatus(task, status) { if (busy.value) return; busy.value = true; try { if (!await confirmAction('变更任务状态', `确认将“${task.title}”设为${statusLabel(status)}？`)) return; await updateTaskStatus(task.id, status); await reload() } finally { busy.value = false } }
async function changePriority(task) { if (busy.value) return; busy.value = true; try { const value = await selectPriority(); if (value && value !== task.priority) { await updateTaskPriority(task.id, value); await reload() } } finally { busy.value = false } }
</script>

<style scoped>
.toolbar{display:flex;align-items:center;gap:12px;margin-bottom:18px}.tf-search{flex:1}.filter-toggle{min-height:44px;padding:0 14px;background:#fff;border:1px solid var(--tf-line);color:var(--tf-ink)}.filter-panel{padding:10px 20px 18px;margin-bottom:18px}.filter-row{display:flex;align-items:center;justify-content:space-between;min-height:48px;border-bottom:1px solid var(--tf-line)}.filter-row picker{max-width:65%}.filter-value{color:var(--tf-cobalt-deep)}.filter-actions{display:flex;justify-content:flex-end;gap:12px;margin-top:16px}.stats{display:grid;grid-template-columns:repeat(2,1fr);gap:10px;margin-bottom:18px}.stat-card{padding:14px}.stat-card text:first-child{display:block;color:var(--tf-muted);font-size:13px}.stat-value{display:block;margin-top:5px;font-size:24px;font-weight:700}.selection-bar{display:flex;align-items:center;gap:12px;padding:12px;margin-bottom:14px;background:var(--tf-soft);border-radius:12px}.selection-bar .tf-btn{margin-left:auto;min-height:38px}.task-select{display:inline-flex;align-items:center;color:var(--tf-muted);font-size:13px}.loading,.load-more{text-align:center;padding:24px;color:var(--tf-muted)}.plan-panel{padding:32rpx 28rpx}.panel-title,.plan-task-title{display:block;font-weight:650}.plan-task-title{margin:18rpx 0;color:var(--tf-muted);font-weight:400}.plan-buttons{display:flex;gap:24rpx;margin-top:32rpx}.plan-buttons button{flex:1;font-size:28rpx}.plan-buttons .primary{color:#fff;background:var(--tf-cobalt-deep)}
</style>
