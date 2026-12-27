<template>
  <div class="admin-page users-page">
    <div class="tf-heading page-heading">
      <div>
        <span class="tf-title">用户管理</span>
        <span class="tf-caption">查询用户资料、查看详情并管理账号启用状态</span>
      </div>
      <span v-if="ready && !listError" class="heading-count">共 <strong>{{ total }}</strong> 位用户</span>
    </div>
    <EmptyState v-if="!ready" :title="guardError ? '权限校验失败' : '正在验证管理员身份…'" :error="guardError" :action="guardError ? '重试' : ''" @action="enter" />
    <template v-else>
      <div class="toolbar tf-card">
        <div class="tf-search search-box">
          <TfIcon type="search" size="19" color="#526e85" />
          <input v-model="keyword" aria-label="搜索用户" placeholder="搜索账号或昵称" enterkeyhint="search" @keyup.enter="search" />
          <TfAction @click="search">搜索</TfAction>
        </div>
        <div class="tf-segments" role="group" aria-label="账号状态">
          <TfAction v-for="option in statuses" :key="option.value" :aria-pressed="status === option.value" :class="{ 'is-active': status === option.value }" @click="filter(option.value)">{{ option.label }}</TfAction>
        </div>
      </div>

      <div v-if="loading && !records.length" class="list-panel tf-card loading-panel">
        <span class="loading" role="status"><span class="spinner" aria-hidden="true" />正在加载用户…</span>
      </div>
      <EmptyState v-else-if="listError && !records.length" title="用户列表加载失败" action="重试" error @action="load(false)" />
      <EmptyState v-else-if="!loading && !records.length" title="暂无匹配用户" description="试试其他关键词或状态" />
      <div v-else class="list-panel tf-card">
        <table class="user-table" role="table" aria-label="用户列表">
          <thead role="rowgroup">
            <tr role="row">
              <th class="col-id" scope="col" role="columnheader">用户 ID</th>
              <th class="col-user" scope="col" role="columnheader">用户</th>
              <th class="col-account" scope="col" role="columnheader">用户名</th>
              <th class="col-role" scope="col" role="columnheader">角色</th>
              <th class="col-status" scope="col" role="columnheader">账号状态</th>
              <th class="col-time" scope="col" role="columnheader">注册时间</th>
              <th class="col-actions" scope="col" role="columnheader">操作</th>
            </tr>
          </thead>
          <tbody role="rowgroup">
            <tr v-for="item in records" :key="item.id" class="user-row user-card" role="row" @click="openDetail(item.id)">
              <td class="cell-id" role="cell" data-label="用户 ID"><span class="id-chip">#{{ item.id }}</span></td>
              <td class="cell-user" role="cell" data-label="用户">
                <div class="user-cell">
                  <img class="user-avatar" :src="item.avatar || defaultAvatar" alt="" />
                  <div class="user-copy">
                    <TfAction class="user-name" @click.stop="openDetail(item.id)">{{ item.nickname || item.username }}</TfAction>
                    <span v-if="isSelf(item)" class="self-hint">当前账号 · 不能禁用自己</span>
                  </div>
                </div>
              </td>
              <td class="cell-account" role="cell" data-label="用户名"><span class="account">@{{ item.username }}</span></td>
              <td class="cell-role" role="cell" data-label="角色"><span class="role-tag" :class="{ admin: item.role === 'ADMIN' }">{{ item.role === 'ADMIN' ? '管理员' : '普通用户' }}</span></td>
              <td class="cell-status" role="cell" data-label="账号状态"><span class="status-pill" :class="{ disabled: item.status === 0 }"><i class="status-dot" aria-hidden="true" />{{ item.status === 1 ? '正常' : '已禁用' }}</span></td>
              <td class="cell-time" role="cell" data-label="注册时间"><span class="muted">{{ item.createTime || '—' }}</span></td>
              <td class="cell-actions" role="cell" data-label="操作">
                <div class="user-footer">
                  <TfAction class="tf-link" @click.stop="openDetail(item.id)">查看详情</TfAction>
                  <TfAction class="tf-link toggle-btn" :disabled="Boolean(busyId) || isSelf(item)" :class="{ danger: item.status === 1 }" @click.stop="toggle(item)">
                    {{ isSelf(item) ? '当前账号' : busyId === item.id ? '处理中…' : item.status === 1 ? '禁用' : '启用' }}
                  </TfAction>
                </div>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <div v-if="records.length" class="list-footer">
        <TfAction v-if="listError" class="retry" @click="load(failedMore)">{{ failedMore ? '加载更多失败，点击重试' : '刷新失败，点击重试' }}</TfAction>
        <TfAction v-else-if="records.length < total" class="tf-btn tf-btn-plain load-more" :disabled="loading" @click="load(true)">{{ loading ? '正在加载…' : `加载更多（${records.length} / ${total}）` }}</TfAction>
        <span v-else class="list-end">已加载全部用户（共 {{ total }} 位）</span>
      </div>
    </template>

    <TfPopup ref="detailPopup" center title="用户详情" @close="detailChanged">
      <div class="detail-card tf-card">
        <div class="detail-head">
          <div>
            <span class="detail-title">用户详情</span>
            <span class="detail-sub">{{ detail ? `@${detail.username}` : '查看用户资料与账号状态' }}</span>
          </div>
          <TfAction class="icon-close" aria-label="关闭用户详情" @click="closeDetail"><TfIcon type="closeempty" size="18" color="#526e85" /></TfAction>
        </div>
        <span v-if="detailLoading" class="loading" role="status"><span class="spinner" aria-hidden="true" />正在加载详情…</span>
        <EmptyState v-else-if="detailError" title="用户详情加载失败" action="重试" error @action="loadDetail(detailId)" />
        <template v-else-if="detail">
          <div class="detail-profile">
            <img class="detail-avatar" :src="detail.avatar || defaultAvatar" alt="" />
            <div class="detail-identity">
              <span class="detail-name">{{ detail.nickname || detail.username }}</span>
              <span class="detail-account">@{{ detail.username }}</span>
            </div>
            <div class="detail-badges">
              <span class="status-pill" :class="{ disabled: detail.status === 0 }"><i class="status-dot" aria-hidden="true" />{{ detail.status === 1 ? '正常' : '已禁用' }}</span>
              <span class="role-tag" :class="{ admin: detail.role === 'ADMIN' }">{{ detail.role === 'ADMIN' ? '管理员' : '普通用户' }}</span>
            </div>
          </div>
          <div class="detail-fields">
            <div class="detail-row"><span class="detail-label">用户 ID</span><span class="detail-value">{{ detail.id }}</span></div>
            <div class="detail-row"><span class="detail-label">账号</span><span class="detail-value">{{ detail.username }}</span></div>
            <div class="detail-row"><span class="detail-label">昵称</span><span class="detail-value">{{ detail.nickname || '—' }}</span></div>
            <div class="detail-row"><span class="detail-label">角色</span><span class="detail-value">{{ detail.role === 'ADMIN' ? '管理员' : '普通用户' }}</span></div>
            <div class="detail-row"><span class="detail-label">状态</span><span class="detail-value">{{ detail.status === 1 ? '正常' : '已禁用' }}</span></div>
            <div class="detail-row"><span class="detail-label">注册时间</span><span class="detail-value">{{ detail.createTime || '—' }}</span></div>
          </div>
        </template>
        <div class="detail-footer">
          <TfAction class="tf-btn tf-btn-plain" @click="closeDetail">关闭</TfAction>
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
const defaultAvatar = '/static/avatars/default.png'
const statuses = [{ value: '', label: '全部' }, { value: '1', label: '正常' }, { value: '0', label: '禁用' }]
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
.users-page { font-size: 14px; }
.users-page .tf-title { font-size: 22px; }
.users-page .tf-caption { font-size: 13px; }
.page-heading { align-items: flex-end; margin-bottom: 16px; }
.heading-count { flex: none; color: #6b8198; font-size: 12px; white-space: nowrap; }
.heading-count strong { color: #163a5a; font-size: 13px; font-variant-numeric: tabular-nums; }
.toolbar { display: flex; flex-wrap: wrap; align-items: center; gap: 12px; padding: 12px; margin-bottom: 14px; }
.search-box { flex: 1 1 260px; min-width: 0; border: 1px solid #dbe7f2; background: #f7fafd; }
.search-box:focus-within { border-color: var(--tf-cobalt-blue); box-shadow: 0 0 0 3px rgba(3, 141, 236, .12); background: #fff; }
.toolbar .tf-segments { flex: 0 0 auto; }
.list-panel { overflow: hidden; }
.loading-panel { padding: 28px 16px; }
.loading { display: flex; align-items: center; justify-content: center; gap: 8px; padding: 4px 0; color: #6b8198; font-size: 13px; }
.spinner { width: 15px; height: 15px; border: 2px solid #cfe3f5; border-top-color: var(--tf-cobalt-blue); border-radius: 50%; animation: spin .8s linear infinite; }
@keyframes spin { to { transform: rotate(360deg); } }
.user-table { width: 100%; border-collapse: collapse; table-layout: fixed; }
.user-table th {
  padding: 11px 14px;
  background: #f7fafd;
  border-bottom: 1px solid #e4edf5;
  color: #6b8198;
  font-size: 12px;
  font-weight: 600;
  text-align: left;
  white-space: nowrap;
}
.user-table td { padding: 12px 14px; border-bottom: 1px solid #eef3f8; vertical-align: middle; }
.user-table tbody tr:last-child td { border-bottom: 0; }
.col-id { width: 72px; }
.col-account { width: 132px; }
.col-role { width: 96px; }
.col-status { width: 100px; }
.col-time { width: 156px; }
.col-actions { width: 168px; }
.user-row { cursor: pointer; }
@media (hover: hover) and (pointer: fine) {
  .user-row:hover { background: #f8fbfe; }
}
.id-chip { display: inline-flex; padding: 3px 8px; border-radius: 7px; background: #eef5fc; color: #3f6383; font-size: 12px; font-weight: 600; font-variant-numeric: tabular-nums; white-space: nowrap; }
.user-cell { display: flex; align-items: center; gap: 10px; min-width: 0; }
.user-avatar { flex: none; width: 36px; height: 36px; border-radius: 50%; border: 1px solid #e1edf7; background: #e8f2fb; }
.user-copy { display: flex; flex: 1; flex-direction: column; gap: 2px; min-width: 0; }
.user-name { display: block; max-width: 100%; min-width: 0; color: #163a5a; font-size: 14px; font-weight: 650; text-align: left; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.user-name:hover { color: var(--tf-cobalt-deep); }
.self-hint { color: #7b91a6; font-size: 11px; line-height: 1.35; }
.account { display: block; min-width: 0; color: #4b667e; font-size: 13px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.muted { color: #6b8198; font-size: 12px; white-space: nowrap; }
.role-tag { display: inline-flex; align-items: center; padding: 3px 9px; border-radius: 999px; background: #eef4fa; color: #4a6680; font-size: 12px; font-weight: 600; white-space: nowrap; }
.role-tag.admin { background: #e8f3ff; color: #0b63a8; }
.status-pill { display: inline-flex; align-items: center; gap: 5px; padding: 3px 9px; border-radius: 999px; background: #e8f8f0; color: #007e56; font-size: 12px; font-weight: 600; white-space: nowrap; }
.status-pill.disabled { background: #fff1f0; color: #c03434; }
.status-dot { width: 6px; height: 6px; border-radius: 50%; background: currentColor; }
.user-footer { display: flex; align-items: center; gap: 8px; flex-wrap: nowrap; }
.user-footer .tf-link { flex-shrink: 0; margin: 0; padding: 0 6px; border-radius: 8px; font-size: 13px; white-space: nowrap; }
.user-footer .tf-link:hover { background: #eef6fd; }
.user-footer .danger { color: #b62d3a; }
.user-footer .danger:hover { background: #fff1f0; }
.list-footer { display: flex; justify-content: center; padding: 16px 0 4px; }
.load-more { min-height: 38px; padding: 0 18px; font-size: 13px; }
.retry { color: #d97706; font-size: 13px; font-weight: 600; }
.list-end { color: #8599ad; font-size: 12px; }

.detail-card { width: min(480px, calc(100vw - 32px)); max-height: 86vh; overflow-y: auto; padding: 20px; border-radius: 18px; font-size: 14px; color: #17324d; }
.detail-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; margin-bottom: 14px; }
.detail-title { display: block; color: #102a43; font-size: 18px; font-weight: 700; }
.detail-sub { display: block; margin-top: 3px; color: #6b8198; font-size: 12px; overflow-wrap: anywhere; }
.icon-close { flex: none; display: inline-flex; align-items: center; justify-content: center; width: 34px; height: 34px; border-radius: 9px; }
.icon-close:hover { background: #eef5fc; }
.detail-profile { display: flex; align-items: center; gap: 12px; padding: 12px 14px; margin-bottom: 12px; border-radius: 12px; background: #f6faff; }
.detail-avatar { flex: none; width: 46px; height: 46px; border-radius: 50%; border: 1px solid #e1edf7; background: #e8f2fb; }
.detail-identity { display: flex; flex-direction: column; gap: 2px; min-width: 0; }
.detail-name { color: #102a43; font-size: 15px; font-weight: 650; overflow-wrap: anywhere; }
.detail-account { color: #6b8198; font-size: 12px; overflow-wrap: anywhere; }
.detail-badges { margin-left: auto; flex: none; display: flex; flex-direction: column; align-items: flex-end; gap: 6px; }
.detail-fields { margin-top: 2px; }
.detail-row { display: flex; justify-content: space-between; gap: 14px; padding: 11px 2px; border-bottom: 1px solid #eef3f8; font-size: 13px; }
.detail-row:last-child { border-bottom: 0; }
.detail-label { flex: none; color: #6b8198; }
.detail-value { min-width: 0; color: #17324d; font-weight: 500; text-align: right; overflow-wrap: anywhere; }
.detail-footer { display: flex; justify-content: flex-end; margin-top: 14px; }
.detail-footer .tf-btn { min-height: 38px; padding: 0 18px; font-size: 13px; }

@media (min-width: 768px) {
  .users-page .tf-title { font-size: 26px; }
  .users-page .tf-caption { font-size: 14px; }
  .page-heading { margin-bottom: 20px; }
  .toolbar { padding: 14px 16px; margin-bottom: 16px; gap: 14px; }
  .heading-count { font-size: 13px; }
  .heading-count strong { font-size: 14px; }
}
@media (min-width: 768px) and (max-width: 1240px) {
  .col-time, .cell-time { display: none; }
  .col-id { width: 68px; }
  .col-account { width: 112px; }
  .col-role { width: 92px; }
  .col-status { width: 92px; }
  .col-actions { width: 160px; }
  .user-table th, .user-table td { padding-left: 12px; padding-right: 12px; }
  .user-footer .tf-link { padding: 0 5px; }
}
@media (min-width: 961px) and (max-width: 1150px) {
  .list-panel { overflow-x: auto; overflow-y: hidden; }
  .user-table { min-width: 716px; }
}
@media (max-width: 767px) {
  .toolbar { padding: 12px; gap: 10px; margin-bottom: 12px; }
  .search-box { flex-basis: 100%; }
  .toolbar .tf-segments { width: 100%; }
  .list-panel { background: transparent; border: 0; box-shadow: none; overflow: visible; }
  .list-panel.loading-panel { background: #fff; border: 1px solid var(--tf-line); box-shadow: var(--tf-shadow); }
  .user-table, .user-table tbody { display: block; width: 100%; }
  .user-table thead {
    display: block;
    position: absolute;
    width: 1px;
    height: 1px;
    margin: -1px;
    padding: 0;
    overflow: hidden;
    clip: rect(0 0 0 0);
    clip-path: inset(50%);
    white-space: nowrap;
    border: 0;
  }
  .user-table thead tr, .user-table thead th { display: block; width: 1px; height: 1px; padding: 0; border: 0; }
  .user-row {
    display: grid;
    grid-template-columns: minmax(0, 1fr) auto;
    grid-template-areas: "user status" "account role" "id time" "actions actions";
    gap: 8px 12px;
    padding: 14px;
    margin-bottom: 12px;
    background: #fff;
    border: 1px solid var(--tf-line);
    border-radius: 14px;
    box-shadow: var(--tf-shadow);
  }
  .user-row:last-child { margin-bottom: 0; }
  .user-row td { display: block; min-width: 0; padding: 0; border: 0; }
  .user-row .cell-user { grid-area: user; }
  .user-row .cell-status { grid-area: status; justify-self: end; align-self: start; }
  .user-row .cell-account { grid-area: account; }
  .user-row .cell-role { grid-area: role; justify-self: end; align-self: center; }
  .user-row .cell-id { grid-area: id; }
  .user-row .cell-time { grid-area: time; justify-self: end; align-self: center; }
  .user-row .cell-actions { grid-area: actions; padding-top: 10px; margin-top: 2px; border-top: 1px solid #eef3f8; }
  .user-row .cell-actions .user-footer { justify-content: space-between; }
  .user-row .user-footer .tf-link { min-height: 34px; padding: 0 8px; }
  .user-name { font-size: 15px; }
  .user-footer .tf-link { font-size: 13px; }
  .heading-count { display: none; }
  .detail-card { padding: 18px 16px; }
}
</style>
