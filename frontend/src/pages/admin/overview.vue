<template>
  <div class="admin-page overview-page">
    <div class="tf-heading page-heading">
      <div>
        <span class="tf-title">管理总览</span>
        <span class="tf-caption">平台核心数据与常用管理入口</span>
      </div>
      <TfAction v-if="ready" class="tf-btn tf-btn-plain refresh-btn" :disabled="loading" @click="load">
        <TfIcon type="refreshempty" size="15" color="currentColor" />
        {{ loading ? '刷新中…' : '刷新数据' }}
      </TfAction>
    </div>
    <EmptyState v-if="!ready" :title="guardError ? '权限校验失败' : '正在验证管理员身份…'" :error="guardError" :action="guardError ? '重试' : ''" @action="enter" />
    <template v-else>
      <section class="welcome-card tf-card" aria-labelledby="admin-welcome-title">
        <div class="welcome-copy">
          <span class="welcome-eyebrow">TaskFlow Admin</span>
          <span id="admin-welcome-title" class="welcome-title">欢迎回来，{{ adminName }}</span>
          <span class="welcome-desc">在这里查看平台核心数据、管理用户账号，并快速进入各项管理工作。</span>
          <div class="welcome-meta">
            <span class="meta-chip"><TfIcon type="staff" size="14" color="currentColor" />管理员</span>
            <span v-if="username" class="meta-chip"><TfIcon type="person" size="14" color="currentColor" />@{{ username }}</span>
          </div>
        </div>
        <div class="welcome-mark" aria-hidden="true"><TfIcon type="grid" size="40" color="#ffffff" /></div>
      </section>

      <section class="overview-section" aria-labelledby="admin-quick-title">
        <div class="section-heading">
          <div>
            <span id="admin-quick-title" class="section-title">快捷操作</span>
            <span class="section-desc">常用管理入口，快速前往对应页面</span>
          </div>
        </div>
        <div class="quick-grid">
          <TfAction class="quick-card tf-card tf-lift" @click="go('/pages/admin/users')">
            <span class="quick-icon quick-blue"><TfIcon type="staff" size="20" color="#038dec" /></span>
            <span class="quick-copy">
              <span class="quick-title">用户管理</span>
              <span class="quick-desc">查询用户资料，查看详情并启用或禁用账号</span>
            </span>
            <TfIcon type="right" size="15" color="#7b93a8" />
          </TfAction>
          <TfAction class="quick-card tf-card tf-lift" @click="go('/pages/admin/statistics')">
            <span class="quick-icon quick-amber"><TfIcon type="bars" size="20" color="#995900" /></span>
            <span class="quick-copy">
              <span class="quick-title">平台统计</span>
              <span class="quick-desc">查看全平台用户、任务与复盘核心指标</span>
            </span>
            <TfIcon type="right" size="15" color="#7b93a8" />
          </TfAction>
          <TfAction class="quick-card tf-card tf-lift" @click="go('/pages/workbench/index')">
            <span class="quick-icon quick-navy"><TfIcon type="house" size="20" color="#1c4a75" /></span>
            <span class="quick-copy">
              <span class="quick-title">用户工作台</span>
              <span class="quick-desc">返回普通用户端继续处理任务与复盘</span>
            </span>
            <TfIcon type="right" size="15" color="#7b93a8" />
          </TfAction>
        </div>
      </section>

      <section class="overview-section" aria-labelledby="admin-stats-title">
        <div class="section-heading">
          <div>
            <span id="admin-stats-title" class="section-title">平台数据概览</span>
            <span class="section-desc">来自平台实时统计接口</span>
          </div>
        </div>
        <span v-if="loading && !statistics" class="loading-hint" role="status">正在加载平台数据…</span>
        <EmptyState v-else-if="error && !statistics" title="平台统计加载失败" action="重试" error @action="load" />
        <template v-else-if="statistics">
          <span v-if="error" class="refresh-error" role="alert">
            刷新失败，当前展示上次加载的数据
            <TfAction class="tf-link" @click="load">重试</TfAction>
          </span>
          <div class="kpi-grid" :aria-busy="loading">
            <AdminMetricCard v-for="metric in platformMetrics" :key="metric.key" :metric="metric" :value="statistics[metric.key]" />
          </div>
          <p class="stats-note">统计包含正常与禁用账号的数据；手机端可下拉刷新当前页面。</p>
        </template>
        <EmptyState v-else title="暂无平台数据" description="当前没有可展示的统计数据，请稍后刷新" action="刷新" @action="load" />
      </section>
    </template>
  </div>
</template>
<script setup>
import { computed, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import EmptyState from '../../components/EmptyState.vue'
import AdminMetricCard from '../../components/AdminMetricCard.vue'
import { usePageScroll } from '../../composables/pageScroll'
import { getPlatformStatistics } from '../../api/admin'
import { checkAdmin } from '../../utils/admin'
import { toast } from '../../utils/ui'
import { platformMetrics } from '../../utils/adminMetrics'
import { useUserStore } from '../../store/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()
const ready = ref(false), guardError = ref(false), statistics = ref(null), loading = ref(false), error = ref(false)
const adminName = computed(() => userStore.displayName || '管理员')
const username = computed(() => userStore.user?.username || '')
let entryVersion = 0, requestVersion = 0, disposed = false

onMounted(() => {
  if (route.meta.guardError) guardError.value = true
  else { ready.value = true; load() }
})
usePageScroll(enter)
onBeforeUnmount(() => { disposed = true; ++entryVersion; ++requestVersion })

function go(path) {
  if (path !== route.path) router.push(path)
}
async function enter() {
  const version = ++entryVersion
  ++requestVersion; ready.value = false; guardError.value = false; statistics.value = null; loading.value = false; error.value = false
  try {
    const allowed = await checkAdmin()
    if (disposed || version !== entryVersion) return
    if (!allowed) {
      toast('无权访问管理员页面')
      router.replace('/pages/user/index')
      return
    }
    ready.value = true
    await load()
  } catch { if (!disposed && version === entryVersion) guardError.value = true }
}
async function load() {
  if (!ready.value) return
  const version = ++requestVersion
  loading.value = true; error.value = false
  try {
    const result = await getPlatformStatistics()
    if (!disposed && version === requestVersion) statistics.value = result
  } catch { if (!disposed && version === requestVersion) error.value = true }
  finally { if (!disposed && version === requestVersion) loading.value = false }
}
</script>
<style scoped>
.overview-page { font-size: 14px; }
.overview-page .tf-title { font-size: 22px; }
.overview-page .tf-caption { font-size: 13px; }
.page-heading { align-items: flex-end; margin-bottom: 18px; }
.refresh-btn { min-height: 38px; padding: 0 14px; font-size: 13px; gap: 6px; }
.welcome-card {
  position: relative;
  overflow: hidden;
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  padding: 24px 22px;
  background: linear-gradient(120deg, #ffffff 0%, #f7fbff 58%, #eaf5ff 100%);
  border-color: #d9e9f7;
}
.welcome-card::after {
  content: '';
  position: absolute;
  right: 104px;
  bottom: -70px;
  width: 180px;
  height: 180px;
  border-radius: 50%;
  background: rgba(3, 141, 236, .07);
  pointer-events: none;
}
.welcome-copy { position: relative; z-index: 1; display: flex; flex-direction: column; min-width: 0; }
.welcome-eyebrow { color: var(--tf-cobalt-deep); font-size: 12px; font-weight: 700; letter-spacing: .06em; }
.welcome-title { display: block; margin-top: 8px; color: #0f2f4d; font-size: 22px; font-weight: 750; line-height: 1.3; letter-spacing: -.02em; overflow-wrap: anywhere; }
.welcome-desc { display: block; margin-top: 8px; max-width: 520px; color: #526e85; font-size: 13px; line-height: 1.6; }
.welcome-meta { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 14px; }
.meta-chip { display: inline-flex; align-items: center; gap: 5px; padding: 4px 10px; border-radius: 999px; background: #eaf4fd; color: #17608f; font-size: 12px; font-weight: 600; max-width: 100%; overflow-wrap: anywhere; }
.welcome-mark {
  position: relative;
  z-index: 1;
  flex: none;
  width: 78px;
  height: 78px;
  display: grid;
  place-items: center;
  border-radius: 22px;
  background: linear-gradient(145deg, #17395a, #0f2237);
  box-shadow: 0 12px 24px rgba(15, 34, 55, .18);
}
.overview-section { margin-top: 22px; }
.section-heading { display: flex; align-items: flex-end; justify-content: space-between; gap: 12px; margin-bottom: 12px; }
.section-title { display: block; color: #102a43; font-size: 16px; font-weight: 700; }
.section-desc { display: block; margin-top: 3px; color: #6b8198; font-size: 12px; }
.quick-grid { display: grid; grid-template-columns: minmax(0, 1fr); gap: 12px; }
.quick-card { display: flex; align-items: center; gap: 12px; width: 100%; padding: 15px 16px; text-align: left; background: #fff; }
.quick-icon { flex: none; width: 40px; height: 40px; display: grid; place-items: center; border-radius: 12px; background: #eaf5ff; }
.quick-amber { background: #fff4e2; }
.quick-navy { background: #e9f1f9; }
.quick-copy { flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 3px; }
.quick-title { color: #163a5a; font-size: 14px; font-weight: 650; }
.quick-desc { color: #6b8198; font-size: 12px; line-height: 1.45; }
.kpi-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; }
.loading-hint { display: block; padding: 22px 4px; color: #6b8198; font-size: 13px; text-align: center; }
.refresh-error { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; margin-bottom: 10px; padding: 9px 12px; border: 1px solid #f3d9b0; border-radius: 10px; background: #fff8ec; color: #8a5a12; font-size: 12px; }
.stats-note { margin: 12px 0 0; color: #7b91a6; font-size: 12px; line-height: 1.5; }
@media (min-width: 768px) {
  .overview-page .tf-title { font-size: 26px; }
  .overview-page .tf-caption { font-size: 14px; }
  .page-heading { margin-bottom: 22px; }
  .welcome-card { padding: 28px 30px; }
  .welcome-title { font-size: 25px; }
  .welcome-desc { font-size: 14px; }
  .welcome-mark { width: 88px; height: 88px; border-radius: 24px; }
  .overview-section { margin-top: 26px; }
  .quick-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 14px; }
  .quick-card { padding: 17px 18px; }
  .kpi-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 14px; }
}
@media (max-width: 420px) {
  .welcome-mark { display: none; }
  .welcome-card { padding: 20px 18px; }
}
@media (min-width: 1280px) {
  .kpi-grid { grid-template-columns: repeat(5, minmax(0, 1fr)); }
}
</style>
