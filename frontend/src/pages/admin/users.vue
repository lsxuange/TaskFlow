<template>
  <AppHeader />
  <div class="tf-page admin-page">
    <div class="tf-heading"><div><span class="tf-title">用户管理</span><span class="tf-caption">查询用户资料与账号状态</span></div></div>
    <EmptyState v-if="!ready" :title="guardError ? '权限校验失败' : '正在验证管理员身份…'" :error="guardError" :action="guardError ? '重试' : ''" @action="enter" />
    <template v-else>
      <div class="filters">
        <div class="tf-card tf-search">
          <TfIcon type="search" size="19" color="#526e85" />
          <input v-model="keyword" aria-label="搜索用户" placeholder="搜索账号或昵称" enterkeyhint="search" @keyup.enter="search" />
          <TfAction @click="search">搜索</TfAction>
        </div>
        <div class="tf-segments" role="group" aria-label="账号状态">
          <TfAction v-for="option in statuses" :key="option.value" :aria-pressed="status === option.value" :class="{ 'is-active': status === option.value }" @click="filter(option.value)">{{ option.label }}</TfAction>
        </div>
      </div>
      <span class="section-hint">共 {{ total }} 位用户 · 点击卡片查看详情</span>
      <span v-if="loading && !records.length" class="muted loading">正在加载用户…</span>
      <EmptyState v-if="listError && !records.length" title="用户列表加载失败" action="重试" error @action="load(false)" />
      <EmptyState v-else-if="!loading && !listError && !records.length" title="暂无匹配用户" description="试试其他关键词或状态" />
      <div v-for="item in records" :key="item.id" class="tf-card user-card tf-lift" @click="openDetail(item.id)">
        <div class="user-line"><TfAction class="user-name" @click.stop="openDetail(item.id)">{{ item.nickname || item.username }}</TfAction><span class="badge" :class="{ disabled: item.status === 0 }">{{ item.status === 1 ? '正常' : '已禁用' }}</span></div>
        <span class="muted account">@{{ item.username }} · {{ item.role === 'ADMIN' ? '管理员' : '普通用户' }}</span>
        <div class="user-footer">
          <span class="muted">{{ item.createTime }} 注册</span>
          <TfAction class="tf-link" :disabled="Boolean(busyId) || isSelf(item)" :class="{ danger: item.status === 1 }" @click.stop="toggle(item)">
            {{ isSelf(item) ? '当前账号' : busyId === item.id ? '处理中…' : item.status === 1 ? '禁用' : '启用' }}
          </TfAction>
        </div>
        <span v-if="isSelf(item)" class="self-hint">不能禁用自己的账号</span>
      </div>
      <TfAction v-if="records.length && listError" class="retry" @click="load(failedMore)">{{ failedMore ? '加载更多失败，点击重试' : '刷新失败，点击重试' }}</TfAction>
      <TfAction v-else-if="records.length && records.length < total" class="tf-link" :disabled="loading" @click="load(true)">{{ loading ? '正在加载…' : '加载更多' }}</TfAction>
      <span v-else-if="records.length" class="list-end">已加载全部用户</span>
    </template>
    <TfPopup ref="detailPopup" title="用户详情" background="#FFFFFF" radius="20px 20px 0 0" @close="detailChanged">
      <div class="detail-sheet">
        <div class="sheet-heading"><span>用户详情</span><TfAction class="tf-link" @click="closeDetail">关闭</TfAction></div>
        <span v-if="detailLoading" class="muted loading">正在加载详情…</span>
        <EmptyState v-else-if="detailError" title="用户详情加载失败" action="重试" error @action="loadDetail(detailId)" />
        <div v-else-if="detail" class="detail-fields">
          <div v-for="field in detailFields" :key="field.key" class="detail-row"><span class="muted">{{ field.label }}</span><span>{{ detail[field.key] || '—' }}</span></div>
          <div class="detail-row"><span class="muted">角色</span><span>{{ detail.role === 'ADMIN' ? '管理员' : '普通用户' }}</span></div>
          <div class="detail-row"><span class="muted">状态</span><span>{{ detail.status === 1 ? '正常' : '已禁用' }}</span></div>
        </div>
      </div>
    </TfPopup>
  </div>
</template>

<script setup>
import TfPopup from '../../components/TfPopup.vue'
import { useRouter, useRoute } from 'vue-router'
import { usePageScroll } from '../../composables/pageScroll'
import { toast } from '../../utils/ui'
import { ref, onMounted, onBeforeUnmount } from 'vue'
import EmptyState from '../../components/EmptyState.vue'
import { listUsers, getUser, setUserStatus } from '../../api/admin'
import { checkAdmin } from '../../utils/admin'
import { confirmAction } from '../../utils/task'
import { useUserStore } from '../../store/user'

const router = useRouter()
const route = useRoute()

const userStore = useUserStore()
const ready = ref(false), guardError = ref(false), keyword = ref(''), status = ref('')
const records = ref([]), total = ref(0), page = ref(0), loading = ref(false), listError = ref(false), failedMore = ref(false), busyId = ref(null)
const detailPopup = ref(null), detail = ref(null), detailId = ref(null), detailLoading = ref(false), detailError = ref(false)
const statuses = [{ value: '', label: '全部' }, { value: '1', label: '正常' }, { value: '0', label: '禁用' }]
const detailFields = [{ key: 'id', label: '用户 ID' }, { key: 'username', label: '账号' }, { key: 'nickname', label: '昵称' }, { key: 'createTime', label: '注册时间' }]
let listVersion = 0, detailVersion = 0, entryVersion = 0, appliedKeyword = '', disposed = false
const isSelf = item => String(item.id) === String(userStore.user?.id)
onMounted(() => {
  if (route.meta.guardError) guardError.value = true
  else { ready.value = true; load() }
})
usePageScroll(enter, () => { if (ready.value && !loading.value && !listError.value && records.value.length < total.value) load(true) })
onBeforeUnmount(() => { disposed = true; ++entryVersion; ++listVersion; ++detailVersion })
async function enter() {
  const version = ++entryVersion
  ++listVersion; loading.value = false; ready.value = false; guardError.value = false
  try {
    const allowed = await checkAdmin()
    if (disposed || version !== entryVersion) return
    if (!allowed) {
      toast('无权访问管理员页面')
      router.replace('/pages/user/index')
      return
    }
    ready.value = true
    await load(false)
  } catch { if (!disposed && version === entryVersion) guardError.value = true }
}
function search() { appliedKeyword = keyword.value.trim(); load(false, true) }
function filter(value) { status.value = value; appliedKeyword = keyword.value.trim(); load(false, true) }
async function load(more = false, clear = false) {
  if (!ready.value || (more && loading.value)) return
  const version = ++listVersion, next = more ? page.value + 1 : 1
  if (clear) { records.value = []; total.value = 0; page.value = 0 }
  loading.value = true; listError.value = false; failedMore.value = more
  try {
    const params = { page: next, pageSize: 10, keyword: appliedKeyword }
    if (status.value !== '') params.status = status.value
    const result = await listUsers(params)
    if (version !== listVersion || disposed) return
    records.value = more ? [...records.value, ...result.records.filter(item => !records.value.some(old => old.id === item.id))] : result.records
    total.value = result.total; page.value = next
  } catch { if (version === listVersion && !disposed) listError.value = true }
  finally { if (version === listVersion && !disposed) loading.value = false }
}
function openDetail(id) { detailId.value = id; detailPopup.value.open(); loadDetail(id) }
function closeDetail() { ++detailVersion; detailId.value = null; detail.value = null; detailPopup.value.close() }
function detailChanged() { ++detailVersion; detailId.value = null; detail.value = null }
async function loadDetail(id) {
  const version = ++detailVersion
  detail.value = null; detailLoading.value = true; detailError.value = false
  try {
    const result = await getUser(id)
    if (version === detailVersion && !disposed) detail.value = result
  } catch { if (version === detailVersion && !disposed) detailError.value = true }
  finally { if (version === detailVersion && !disposed) detailLoading.value = false }
}
async function toggle(item) {
  if (busyId.value || isSelf(item)) return
  busyId.value = item.id
  try {
    const target = item.status === 1 ? 0 : 1, action = target ? '启用' : '禁用'
    if (!await confirmAction(`${action}账号`, `确认${action}账号 ${item.username}？${target ? '启用后可正常登录。' : '禁用后该用户无法登录，已有登录将失效。'}`) || disposed) return
    const updated = await setUserStatus(item.id, target)
    if (disposed) return
    // The write is confirmed even if the subsequent list refresh fails.
    records.value = records.value.map(record => record.id === item.id ? updated : record)
    if (detailId.value === item.id) { ++detailVersion; detail.value = updated; detailLoading.value = false; detailError.value = false }
    toast(`账号已${action}`, 'success')
    await load(false)
  } catch { /* request layer displays errors; no optimistic status changes */ }
  finally { busyId.value = null }
}
</script>

<style scoped>
.admin-page { padding: 0.875rem 0.875rem 1.875rem; }
.muted { font-size: 13px; color: var(--tf-muted); }
.filters { display: flex; flex-wrap: wrap; align-items: center; gap: 14px; }
.filters .tf-search { flex: 1 1 300px; min-width: 0; }
.filters .tf-segments { flex: 0 1 280px; }
.section-hint { display: block; padding: 0.75rem 0.125rem 0.4375rem; font-size: 0.75rem; color: #86909c; }.loading { display: block; padding: 1rem 0; text-align: center; }
.user-card { padding: 0.875rem; margin-bottom: 0.625rem; }.user-line { display: flex; align-items: center; justify-content: space-between; gap: 0.5rem; }.user-name { min-width: 0; overflow-wrap: anywhere; font-size: 0.9375rem; font-weight: 600; }.badge { flex-shrink: 0; color: #00a870; background: #e8f8f0; border-radius: 0.3125rem; padding: 0.15625rem 0.4375rem; font-size: 0.6875rem; }.badge.disabled { color: #f53f3f; background: #fff1f0; }.account { display: block; margin-top: 0.375rem; overflow-wrap: anywhere; }
.user-footer { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-top: 12px; }
.user-footer .tf-link { flex-shrink: 0; }
.user-footer .danger { color: #b62d3a; }
.self-hint { display: block; margin-top: 7px; font-size: 12px; color: var(--tf-muted); }
.retry { display: block; color: #d97706; }.list-end { display: block; text-align: center; padding: 0.75rem; font-size: 0.75rem; color: #86909c; }
.detail-sheet { padding: 1rem; max-height: 80vh; overflow-y: auto; }.sheet-heading { display: flex; align-items: center; justify-content: space-between; font-size: 1.0625rem; font-weight: 600; }.sheet-heading button { margin: 0; }.detail-fields { margin-top: 0.75rem; }.detail-row { display: flex; justify-content: space-between; gap: 0.75rem; padding: 0.6875rem 0; border-bottom: 0.03125rem solid #f0f2f5; font-size: 0.84375rem; }.detail-row .muted { flex-shrink: 0; }.detail-row span:last-child { text-align: right; overflow-wrap: anywhere; min-width: 0; }
.user-line .user-name { text-align: left; white-space: normal; font-weight: 650; }
.admin-page .muted, .admin-page .section-hint, .admin-page .list-end { color: var(--tf-muted); }
@media screen and (min-width: 768px) {
  .admin-page { padding: 32px 28px 56px; display: grid; grid-template-columns: repeat(2, minmax(0,1fr)); align-content: start; gap: 16px; }
  .admin-page > :not(.user-card) { grid-column: 1 / -1; }
  .tf-heading, .user-card { margin-bottom: 0; }
  .filters { gap: 22px; }
  .detail-sheet { max-width: 620px; margin: auto; }
}
</style>
