<template>
  <AppHeader />
  <div class="edit-page tf-page">
    <div class="tf-heading"><span class="tf-title">{{ id ? '编辑任务' : '新建任务' }}</span></div>
    <EmptyState v-if="loadError" title="表单加载失败" :description="loadError" action="重试" error @action="load" />
    <div v-else-if="loading" class="loading">正在加载表单…</div>
    <template v-else-if="ready">
      <div class="form-card tf-card">
        <div class="field"><span class="field-label">任务名称 *</span><input v-model="form.title" class="text-input" placeholder="准备完成什么事情？" :maxlength="200" :disabled="saving" /><span v-if="errors.title" class="field-error">{{ errors.title }}</span><span class="counter">{{ form.title.length }}/200</span></div>
        <div class="field"><span class="field-label">任务描述</span><textarea v-model="form.description" class="text-area" placeholder="记录目标、步骤或补充信息" :maxlength="2000" :disabled="saving" rows="1" /><span v-if="errors.description" class="field-error">{{ errors.description }}</span><span class="counter">{{ form.description.length }}/2000</span></div>
        <div class="field">
          <span class="field-label">任务分类</span>
          <label class="category-select picker-field">
            {{ categoryOptions[categoryIndex]?.name || '无分类' }}<span>选择 ›</span>
            <select v-model="form.categoryId" aria-label="任务分类" :disabled="saving">
              <option v-for="category in categoryOptions" :key="category.id ?? 'none'" :value="category.id">{{ category.name }}</option>
            </select>
          </label>
        </div>
        <div class="field">
          <span class="field-label">优先级</span>
          <div class="priority-options tf-segments" role="group" aria-label="任务优先级">
            <TfAction v-for="priority in priorities" :key="priority.value" :disabled="saving" :class="{ 'is-active': form.priority === priority.value }"
              :aria-pressed="form.priority === priority.value" @click="form.priority = priority.value">{{ priority.label }}</TfAction>
          </div>
        </div>
        <div v-for="date in dateFields" :key="date.key" class="field"><span class="field-label">{{ date.label }}</span><TfDate v-model="form[date.key]" :label="date.label" :disabled="saving" clearable /><span v-if="errors[date.key]" class="field-error">{{ errors[date.key] }}</span></div>
        <div class="field"><span class="field-label">注意事项</span><textarea v-model="form.attentionNotes" class="text-area attention-input" placeholder="容易遗漏的细节、需要提前准备的事项" :maxlength="2000" :disabled="saving" rows="1" /><span v-if="errors.attentionNotes" class="field-error">{{ errors.attentionNotes }}</span><span class="counter">{{ form.attentionNotes.length }}/2000</span></div>
      </div>
      <div class="save-bar">
        <TfAction class="tf-btn tf-btn-plain cancel-button" :disabled="saving" @click="returnToTasks">取消</TfAction>
        <TfAction class="tf-btn tf-btn-primary save-button" :disabled="saving" @click="save">{{ saving ? '保存中…' : '保存任务' }}</TfAction>
      </div>
    </template>
  </div>
</template>
<script setup>
import TfDate from '../../components/TfDate.vue'
import { useRoute, onBeforeRouteLeave, onBeforeRouteUpdate } from 'vue-router'
import { useBack } from '../../utils/navigation'
import { toast } from '../../utils/ui'
import { computed, reactive, ref, onMounted } from 'vue'
import EmptyState from '../../components/EmptyState.vue'
import { createTask, getTask, updateTask, listCategories } from '../../api/task'
import { priorities, validateTask, taskPayload, confirmAction } from '../../utils/task'
import { getToken } from '../../utils/storage'
import { parseDate } from '../../utils/schedule'

const route = useRoute()
const id = ref(null), original = ref(null), categories = ref([]), errors = ref({}), loading = ref(false), saving = ref(false), ready = ref(false), loadError = ref('')
const form = reactive({ title: '', description: '', attentionNotes: '', categoryId: null, priority: 'MEDIUM', planDate: '', deadline: '', reminderDate: '' })
const categoryOptions = computed(() => [{ id: null, name: '无分类' }, ...categories.value])
const categoryIndex = computed(() => Math.max(0, categoryOptions.value.findIndex(item => item.id === form.categoryId)))
const dateFields = [{ key: 'planDate', label: '计划日期' }, { key: 'deadline', label: '截止日期' }, { key: 'reminderDate', label: '提醒日期' }]
let initial = '', leaving = false, confirmingBack = false
onMounted(() => {
  const query = route.query

  if (query.id && !/^\d+$/.test(query.id)) { loadError.value = '任务 ID 无效'; return }
  id.value = query.id || null
  if (!id.value && query.source === 'calendar' && parseDate(query.planDate)) form.planDate = query.planDate
  document.title = `${id.value ? '编辑任务' : '新建任务'} · TaskFlow`
  load()
})
async function canLeave() {
  if (leaving || !getToken()) return true
  if (saving.value || confirmingBack) return false
  if (!ready.value || initial === JSON.stringify(form)) return true
  confirmingBack = true
  try { return await confirmAction('放弃修改', '当前内容尚未保存，是否放弃修改？') }
  finally { confirmingBack = false }
}
onBeforeRouteLeave(canLeave)
onBeforeRouteUpdate(canLeave)
async function load() {
  loading.value = true; loadError.value = ''
  try {
    const [categoryData, task] = await Promise.all([listCategories(), id.value ? getTask(id.value) : Promise.resolve(null)])
    categories.value = categoryData; original.value = task
    if (task) for (const key of Object.keys(form)) form[key] = task[key] ?? (key === 'categoryId' ? null : '')
    initial = JSON.stringify(form); ready.value = true
  } catch (cause) { loadError.value = cause.message }
  finally { loading.value = false }
}
const returnToTasks = useBack(route.query.from === 'demand-pool' ? '/pages/demand-pool/index' : '/pages/task/list')
function back() { leaving = true; returnToTasks() }
async function save() {
  if (saving.value) return
  errors.value = validateTask(form, original.value)
  if (Object.keys(errors.value).length) { toast('请检查表单提示'); return }
  saving.value = true
  try {
    const data = taskPayload(form, original.value)
    if (id.value) await updateTask(id.value, data)
    else await createTask(data)
    back(); setTimeout(() => toast('保存成功', 'success'), 180)
  } catch { /* request shows failure; preserve unsaved input */ } finally { saving.value = false }
}
</script>
<style scoped>
.edit-page { padding: 0.875rem 0.875rem calc(5.625rem + env(safe-area-inset-bottom)); }
.form-card { padding: 0.9375rem; }
.field { margin-bottom: 1.0625rem; }
.field:last-child { margin-bottom: 0; }
.text-input, .text-area { width: 100%; box-sizing: border-box; padding: 0.75rem; border: 0.03125rem solid #e5e9f1; border-radius: 0.5rem; background: #f8faff; font-size: 0.875rem; }
.text-input { height: 2.75rem; }
.text-area { min-height: calc(6.8125rem + 2px); line-height: 1.6; }
.attention-input { background: #fffbf5; }
.counter { display: block; margin-top: 0.25rem; text-align: right; color: #86909c; font-size: 0.6875rem; }
.field .picker-field { display: flex; width: 100%; justify-content: space-between; padding: 12px; background: #f6fbff; border-radius: 10px; white-space: normal; overflow-wrap: anywhere; }
.category-select { position: relative; line-height: 1.45; }
.category-select select { position: absolute; inset: 0; width: 100%; opacity: 0; cursor: pointer; }
.category-select:focus-within { outline: 2px solid var(--tf-cobalt-blue); }
.picker-field span { flex: none; color: var(--tf-cobalt-deep); }
.priority-options { display: flex; }
.priority-options .tf-action { flex: 1; min-width: 0; padding: 8px 4px; }
.save-bar { position: fixed; z-index: 10; bottom: 0; left: 0; right: 0; display: flex; gap: 12px; padding: 12px 16px calc(12px + env(safe-area-inset-bottom)); background: white; border-top: 1px solid var(--tf-line); }
.cancel-button { flex: 1; }
.save-button { flex: 2; }
.loading { padding: 30px; text-align: center; color: var(--tf-muted); }
@media (min-width: 768px) {
  .edit-page { --tf-content-width: 880px; padding: 32px 28px 56px; }
  .form-card { display: grid; grid-template-columns: repeat(6, minmax(0,1fr)); gap: 18px; padding: 26px; }
  .field { grid-column: span 2; min-width: 0; margin: 0; }
  .field:nth-child(-n+2), .field:last-child { grid-column: 1 / -1; }
  .field:nth-child(3), .field:nth-child(4) { grid-column: span 3; }
  .text-area { min-height: 116px; }
  .counter, .picker-field span { font-size: 12px; color: var(--tf-muted); }
  .save-bar { position: static; justify-content: flex-end; padding: 18px 0; border: 0; background: transparent; }
  .save-bar .tf-btn { flex: none; min-width: 112px; }
}
</style>
