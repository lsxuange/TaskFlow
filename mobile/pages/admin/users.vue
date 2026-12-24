<template>
  <AppHeader />
  <view class="tf-page admin-page">
    <view class="tf-heading"><view><text class="tf-title">用户管理</text><text class="tf-caption">查询用户资料与账号状态</text></view></view>
    <EmptyState v-if="!ready" :title="guardError ? '权限校验失败' : '正在验证管理员身份…'" :error="guardError" :action="guardError ? '重试' : ''" @action="enter" />
    <template v-else>
      <view class="filters">
        <view class="tf-card tf-search">
          <uni-icons type="search" size="19" color="#526e85" />
          <input v-model="keyword" aria-label="搜索用户" placeholder="搜索账号或昵称" confirm-type="search" @confirm="search" />
          <TfAction @click="search">搜索</TfAction>
        </view>
        <view class="tf-segments" role="group" aria-label="账号状态">
          <TfAction v-for="option in statuses" :key="option.value" :aria-pressed="status === option.value" :class="{ 'is-active': status === option.value }" @click="filter(option.value)">{{ option.label }}</TfAction>
        </view>
      </view>
      <text class="section-hint">共 {{ total }} 位用户 · 点击卡片查看详情</text>
      <text v-if="loading && !records.length" class="muted loading">正在加载用户…</text>
      <EmptyState v-if="listError && !records.length" title="用户列表加载失败" action="重试" error @action="load(false)" />
      <EmptyState v-else-if="!loading && !listError && !records.length" title="暂无匹配用户" description="试试其他关键词或状态" />
      <view v-for="item in records" :key="item.id" class="tf-card user-card tf-lift" @click="openDetail(item.id)">
        <view class="user-line"><TfAction class="user-name" @click.stop="openDetail(item.id)">{{ item.nickname || item.username }}</TfAction><text class="badge" :class="{ disabled: item.status === 0 }">{{ item.status === 1 ? '正常' : '已禁用' }}</text></view>
        <text class="muted account">@{{ item.username }} · {{ item.role === 'ADMIN' ? '管理员' : '普通用户' }}</text>
        <view class="user-footer">
          <text class="muted">{{ item.createTime }} 注册</text>
          <TfAction class="tf-link" :disabled="Boolean(busyId) || isSelf(item)" :class="{ danger: item.status === 1 }" @click.stop="toggle(item)">
            {{ isSelf(item) ? '当前账号' : busyId === item.id ? '处理中…' : item.status === 1 ? '禁用' : '启用' }}
          </TfAction>
        </view>
        <text v-if="isSelf(item)" class="self-hint">不能禁用自己的账号</text>
      </view>
      <TfAction v-if="records.length && listError" class="retry" @click="load(failedMore)">{{ failedMore ? '加载更多失败，点击重试' : '刷新失败，点击重试' }}</TfAction>
      <TfAction v-else-if="records.length && records.length < total" class="tf-link" :disabled="loading" @click="load(true)">{{ loading ? '正在加载…' : '加载更多' }}</TfAction>
      <text v-else-if="records.length" class="list-end">已加载全部用户</text>
    </template>
    <uni-popup ref="detailPopup" type="bottom" background-color="#FFFFFF" border-radius="20px 20px 0 0" :safe-area="true" @change="detailChanged">
      <view class="detail-sheet">
        <view class="sheet-heading"><text>用户详情</text><TfAction class="tf-link" @click="closeDetail">关闭</TfAction></view>
        <text v-if="detailLoading" class="muted loading">正在加载详情…</text>
        <EmptyState v-else-if="detailError" title="用户详情加载失败" action="重试" error @action="loadDetail(detailId)" />
        <view v-else-if="detail" class="detail-fields">
          <view v-for="field in detailFields" :key="field.key" class="detail-row"><text class="muted">{{ field.label }}</text><text>{{ detail[field.key] || '—' }}</text></view>
          <view class="detail-row"><text class="muted">角色</text><text>{{ detail.role === 'ADMIN' ? '管理员' : '普通用户' }}</text></view>
          <view class="detail-row"><text class="muted">状态</text><text>{{ detail.status === 1 ? '正常' : '已禁用' }}</text></view>
        </view>
      </view>
    </uni-popup>
  </view>
</template>

<script setup>
import { ref } from 'vue'
import { onShow, onPullDownRefresh, onReachBottom, onUnload } from '@dcloudio/uni-app'
import EmptyState from '../../components/EmptyState.vue'
import { listUsers, getUser, setUserStatus } from '../../api/admin'
import { checkAdmin } from '../../utils/admin'
import { confirmAction } from '../../utils/task'
import { useUserStore } from '../../store/user'

const userStore = useUserStore()
const ready = ref(false), guardError = ref(false), keyword = ref(''), status = ref('')
const records = ref([]), total = ref(0), page = ref(0), loading = ref(false), listError = ref(false), failedMore = ref(false), busyId = ref(null)
const detailPopup = ref(null), detail = ref(null), detailId = ref(null), detailLoading = ref(false), detailError = ref(false)
const statuses = [{ value: '', label: '全部' }, { value: '1', label: '正常' }, { value: '0', label: '禁用' }]
const detailFields = [{ key: 'id', label: '用户 ID' }, { key: 'username', label: '账号' }, { key: 'nickname', label: '昵称' }, { key: 'createTime', label: '注册时间' }]
let listVersion = 0, detailVersion = 0, entryVersion = 0, appliedKeyword = '', disposed = false
const isSelf = item => String(item.id) === String(userStore.user?.id)
onShow(enter)
onPullDownRefresh(async () => { try { await enter() } finally { uni.stopPullDownRefresh() } })
onReachBottom(() => { if (ready.value && !loading.value && !listError.value && records.value.length < total.value) load(true) })
onUnload(() => { disposed = true; ++entryVersion; ++listVersion; ++detailVersion })
async function enter() {
  const version = ++entryVersion
  ++listVersion; loading.value = false; ready.value = false; guardError.value = false
  try {
    if (!await checkAdmin() || disposed || version !== entryVersion) return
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
function detailChanged(event) { if (!event.show) { ++detailVersion; detailId.value = null; detail.value = null } }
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
    uni.showToast({ title: `账号已${action}`, icon: 'success' })
    await load(false)
  } catch { /* request layer displays errors; no optimistic status changes */ }
  finally { busyId.value = null }
}
</script>

<style scoped>
.admin-page { padding: 28rpx 28rpx 60rpx; }
.muted { font-size: 13px; color: var(--tf-muted); }
.filters { display: flex; flex-wrap: wrap; align-items: center; gap: 14px; }
.filters .tf-search { flex: 1 1 300px; min-width: 0; }
.filters .tf-segments { flex: 0 1 280px; }
.section-hint { display: block; padding: 24rpx 4rpx 14rpx; font-size: 24rpx; color: #86909c; }.loading { display: block; padding: 32rpx 0; text-align: center; }
.user-card { padding: 28rpx; margin-bottom: 20rpx; }.user-line { display: flex; align-items: center; justify-content: space-between; gap: 16rpx; }.user-name { min-width: 0; overflow-wrap: anywhere; font-size: 30rpx; font-weight: 600; }.badge { flex-shrink: 0; color: #00a870; background: #e8f8f0; border-radius: 10rpx; padding: 5rpx 14rpx; font-size: 22rpx; }.badge.disabled { color: #f53f3f; background: #fff1f0; }.account { display: block; margin-top: 12rpx; overflow-wrap: anywhere; }
.user-footer { display: flex; align-items: center; justify-content: space-between; gap: 8px; margin-top: 12px; }
.user-footer .tf-link { flex-shrink: 0; }
.user-footer .danger { color: #b62d3a; }
.self-hint { display: block; margin-top: 7px; font-size: 12px; color: var(--tf-muted); }
.retry { display: block; color: #d97706; }.list-end { display: block; text-align: center; padding: 24rpx; font-size: 24rpx; color: #86909c; }
.detail-sheet { padding: 32rpx; max-height: 80vh; overflow-y: auto; }.sheet-heading { display: flex; align-items: center; justify-content: space-between; font-size: 34rpx; font-weight: 600; }.sheet-heading button { margin: 0; }.detail-fields { margin-top: 24rpx; }.detail-row { display: flex; justify-content: space-between; gap: 24rpx; padding: 22rpx 0; border-bottom: 1rpx solid #f0f2f5; font-size: 27rpx; }.detail-row .muted { flex-shrink: 0; }.detail-row text:last-child { text-align: right; overflow-wrap: anywhere; min-width: 0; }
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
