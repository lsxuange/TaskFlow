<template>
  <uni-popup ref="popup" type="bottom" background-color="#FFFFFF" border-radius="20px 20px 0 0" :is-mask-click="!saving" :safe-area="true">
    <view class="category-sheet">
      <view class="sheet-heading"><text>分类管理</text><TfAction class="tf-link" :disabled="saving" @click="popup.close()">关闭</TfAction></view>
      <scroll-view scroll-y class="category-list">
        <text v-if="loading" class="hint">分类加载中…</text>
        <EmptyState v-else-if="loadError" title="分类加载失败" action="重试" error @action="load" />
        <EmptyState v-else-if="!categories.length" title="暂无分类" description="在下方创建你的第一个分类" />
        <view v-for="category in categories" v-else :key="category.id" class="category-row">
          <view class="category-copy"><text>{{ category.name }}</text><text class="hint">{{ category.taskCount }} 项任务 · 排序 {{ category.sortOrder }} · {{ category.color || '无颜色' }}</text></view>
          <TfAction class="tf-link" :disabled="saving" @click="edit(category)">编辑</TfAction><TfAction class="danger tf-link" :disabled="saving" @click="remove(category)">删除</TfAction>
        </view>
      </scroll-view>
      <view class="form-heading"><text>{{ form.id ? '编辑分类' : '新建分类' }}</text><TfAction v-if="form.id" class="tf-link" :disabled="saving" @click="reset">取消编辑</TfAction></view>
      <input v-model="form.name" :disabled="saving" class="category-input" placeholder="分类名称（1~50 字符）" :maxlength="50" />
      <input v-model="form.color" :disabled="saving" class="category-input" placeholder="颜色（可选，如 #038DEC）" :maxlength="20" />
      <input v-model="form.sortOrder" :disabled="saving" class="category-input" placeholder="排序值（整数，越小越靠前）" type="text" :maxlength="11" />
      <text class="hint">排序值越小越靠前；相同排序值按创建顺序排列。</text>
      <text v-if="formError" class="field-error">{{ formError }}</text>
      <TfAction class="save-category tf-btn tf-btn-primary" :disabled="saving" @click="save">{{ saving ? '保存中…' : form.id ? '保存分类' : '添加分类' }}</TfAction>
    </view>
  </uni-popup>
</template>
<script setup>
import { reactive, ref } from 'vue'
import EmptyState from './EmptyState.vue'
import { listCategories, createCategory, updateCategory, deleteCategory } from '../api/task'
import { confirmAction } from '../utils/task'
const popup = ref(null), categories = ref([]), saving = ref(false), loading = ref(false), loadError = ref(false), formError = ref('')
const form = reactive({ id: null, name: '', color: '', sortOrder: '0' })
function reset() { Object.assign(form, { id: null, name: '', color: '', sortOrder: '0' }); formError.value = '' }
function open() { reset(); popup.value.open(); load() }
defineExpose({ open })
async function load() {
  loading.value = true; loadError.value = false
  try { categories.value = await listCategories() } catch { loadError.value = true } finally { loading.value = false }
}
function edit(category) { Object.assign(form, { ...category, color: category.color || '', sortOrder: String(category.sortOrder) }); formError.value = '' }
async function save() {
  if (saving.value) return
  formError.value = ''
  if (!form.name.trim() || form.name.length > 50) { formError.value = '分类名称需为 1~50 字符'; return }
  const order = Number(form.sortOrder)
  if (!/^-?\d+$/.test(form.sortOrder) || !Number.isInteger(order) || order < -2147483648 || order > 2147483647) { formError.value = '排序值需为有效整数'; return }
  saving.value = true
  try {
    const data = { name: form.name, color: form.color || null, sortOrder: order }
    if (form.id) await updateCategory(form.id, data)
    else await createCategory(data)
    reset(); await load(); uni.showToast({ title: '分类已保存', icon: 'success' })
  } catch { /* request shows conflict or validation failure */ } finally { saving.value = false }
}
async function remove(category) {
  if (saving.value) return
  saving.value = true
  try {
    if (!await confirmAction('删除分类', `确认删除“${category.name}”？其中的任务保留并设为无分类。`)) return
    await deleteCategory(category.id)
    if (form.id === category.id) reset()
    await load()
  } catch { /* request shows failure */ } finally { saving.value = false }
}
</script>
<style scoped>
.category-sheet { padding: 30rpx; max-height: 85vh; overflow-y: auto; }
.sheet-heading, .form-heading { display: flex; justify-content: space-between; align-items: center; font-size: 32rpx; font-weight: 650; }
.sheet-heading button { margin: 0; }
.category-list { max-height: 30vh; margin: 20rpx 0; }
.category-row { display: flex; flex-wrap: wrap; gap: 10rpx; align-items: center; padding: 20rpx 0; border-bottom: 1rpx solid #e5e6eb; }
.category-copy { flex: 1; min-width: 0; overflow-wrap: anywhere; }
.category-row .tf-link { flex-shrink: 0; padding: 0 8px; }
.category-row .danger { color: #b62d3a; }
.hint { display: block; font-size: 13px; color: var(--tf-muted); margin-top: 4px; }
.form-heading { font-size: 15px; margin: 14px 0 10px; }
.category-input { height: 44px; padding: 0 12px; margin-bottom: 10px; font-size: 14px; border-radius: 10px; background: #f6fbff; border: 1px solid var(--tf-line); }
.category-input:focus-within { border-color: var(--tf-cobalt-blue); }
.category-sheet .save-category { width: 100%; margin-top: 16px; }
@media (min-width: 768px) { .category-sheet { max-width: 640px; margin: auto; padding: 24px; } }
</style>
