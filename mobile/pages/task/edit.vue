<template>
  <AppHeader />
  <view class="edit-page tf-page">
    <view class="tf-heading"><text class="tf-title">{{ id ? '编辑任务' : '新建任务' }}</text></view>
    <EmptyState v-if="loadError" title="表单加载失败" :description="loadError" action="重试" error @action="load" />
    <view v-else-if="loading" class="loading">正在加载表单…</view>
    <template v-else-if="ready">
      <view class="form-card tf-card">
        <view class="field"><text class="field-label">任务名称 *</text><input v-model="form.title" class="text-input" placeholder="准备完成什么事情？" :maxlength="200" :disabled="saving" /><text v-if="errors.title" class="field-error">{{ errors.title }}</text><text class="counter">{{ form.title.length }}/200</text></view>
        <view class="field"><text class="field-label">任务描述</text><textarea v-model="form.description" class="text-area" placeholder="记录目标、步骤或补充信息" :maxlength="2000" :disabled="saving" auto-height /><text v-if="errors.description" class="field-error">{{ errors.description }}</text><text class="counter">{{ form.description.length }}/2000</text></view>
        <view class="field">
          <text class="field-label">任务分类</text>
          <picker :range="categoryOptions" range-key="name" :value="categoryIndex" :disabled="saving" @change="form.categoryId = categoryOptions[$event.detail.value].id">
            <TfAction class="picker-field" :disabled="saving">{{ categoryOptions[categoryIndex]?.name || '无分类' }}<text>选择 ›</text></TfAction>
          </picker>
        </view>
        <view class="field">
          <text class="field-label">优先级</text>
          <view class="priority-options tf-segments" role="group" aria-label="任务优先级">
            <TfAction v-for="priority in priorities" :key="priority.value" :disabled="saving" :class="{ 'is-active': form.priority === priority.value }"
              :aria-pressed="form.priority === priority.value" @click="form.priority = priority.value">{{ priority.label }}</TfAction>
          </view>
        </view>
        <view v-for="date in dateFields" :key="date.key" class="field"><text class="field-label">{{ date.label }}</text><uni-datetime-picker v-model="form[date.key]" type="date" :disabled="saving" :clear-icon="true" /><text v-if="errors[date.key]" class="field-error">{{ errors[date.key] }}</text></view>
        <view class="field"><text class="field-label">注意事项</text><textarea v-model="form.attentionNotes" class="text-area attention-input" placeholder="容易遗漏的细节、需要提前准备的事项" :maxlength="2000" :disabled="saving" auto-height /><text v-if="errors.attentionNotes" class="field-error">{{ errors.attentionNotes }}</text><text class="counter">{{ form.attentionNotes.length }}/2000</text></view>
      </view>
      <view class="save-bar">
        <TfAction class="tf-btn tf-btn-plain cancel-button" :disabled="saving" @click="requestBack">取消</TfAction>
        <TfAction class="tf-btn tf-btn-primary save-button" :disabled="saving" @click="save">{{ saving ? '保存中…' : '保存任务' }}</TfAction>
      </view>
    </template>
  </view>
</template>
<script setup>
import { computed, reactive, ref } from 'vue'
import { onLoad, onBackPress } from '@dcloudio/uni-app'
import EmptyState from '../../components/EmptyState.vue'
import { createTask, getTask, updateTask, listCategories } from '../../api/task'
import { priorities, validateTask, taskPayload, confirmAction } from '../../utils/task'
import { getToken } from '../../utils/request'
import { parseDate } from '../../utils/schedule'
const id = ref(null), original = ref(null), categories = ref([]), errors = ref({}), loading = ref(false), saving = ref(false), ready = ref(false), loadError = ref(''), returnUrl = ref('/pages/task/list')
const form = reactive({ title: '', description: '', attentionNotes: '', categoryId: null, priority: 'MEDIUM', planDate: '', deadline: '', reminderDate: '' })
const categoryOptions = computed(() => [{ id: null, name: '无分类' }, ...categories.value])
const categoryIndex = computed(() => Math.max(0, categoryOptions.value.findIndex(item => item.id === form.categoryId)))
const dateFields = [{ key: 'planDate', label: '计划日期' }, { key: 'deadline', label: '截止日期' }, { key: 'reminderDate', label: '提醒日期' }]
let initial = '', leaving = false, confirmingBack = false
onLoad((query) => {
  if (!getToken()) { uni.reLaunch({ url: '/pages/login/index' }); return }
  if (query.id && !/^\d+$/.test(query.id)) { loadError.value = '任务 ID 无效'; return }
  id.value = query.id || null
  returnUrl.value = query.from === 'demand-pool' ? '/pages/demand-pool/index' : '/pages/task/list'
  if (!id.value && query.source === 'calendar' && parseDate(query.planDate)) form.planDate = query.planDate
  uni.setNavigationBarTitle({ title: id.value ? '编辑任务' : '新建任务' }); load()
})
onBackPress(() => {
  if (leaving) return false
  if (saving.value) return true
  if (ready.value && initial !== JSON.stringify(form)) { requestBack(); return true }
  return false
})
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
function back() { leaving = true; uni.navigateBack({ fail: () => uni.navigateTo({ url: returnUrl.value }) }) }
async function requestBack() {
  if (saving.value || confirmingBack) return
  confirmingBack = true
  try {
    if (initial !== JSON.stringify(form) && !await confirmAction('放弃修改', '当前内容尚未保存，是否放弃修改？')) return
    back()
  } finally { confirmingBack = false }
}
async function save() {
  if (saving.value) return
  errors.value = validateTask(form, original.value)
  if (Object.keys(errors.value).length) { uni.showToast({ title: '请检查表单提示', icon: 'none' }); return }
  saving.value = true
  try {
    const data = taskPayload(form, original.value)
    if (id.value) await updateTask(id.value, data)
    else await createTask(data)
    back(); setTimeout(() => uni.showToast({ title: '保存成功', icon: 'success' }), 180)
  } catch { /* request shows failure; preserve unsaved input */ } finally { saving.value = false }
}
</script>
<style scoped>
.edit-page { padding: 28rpx 28rpx calc(180rpx + env(safe-area-inset-bottom)); }
.form-card { padding: 30rpx; }
.field { margin-bottom: 34rpx; }
.field:last-child { margin-bottom: 0; }
.text-input, .text-area { width: 100%; box-sizing: border-box; padding: 24rpx; border: 1rpx solid #e5e9f1; border-radius: 16rpx; background: #f8faff; font-size: 28rpx; }
.text-input { height: 88rpx; }
.text-area { min-height: 170rpx; line-height: 1.6; }
.attention-input { background: #fffbf5; }
.counter { display: block; margin-top: 8rpx; text-align: right; color: #86909c; font-size: 22rpx; }
.field .picker-field { display: flex; width: 100%; justify-content: space-between; padding: 12px; background: #f6fbff; border-radius: 10px; white-space: normal; overflow-wrap: anywhere; }
.picker-field text { flex: none; color: var(--tf-cobalt-deep); }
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
  .text-area { min-height: 90px; }
  .counter, .picker-field text { font-size: 12px; color: var(--tf-muted); }
  .save-bar { position: static; justify-content: flex-end; padding: 18px 0; border: 0; background: transparent; }
  .save-bar .tf-btn { flex: none; min-width: 112px; }
}
</style>
