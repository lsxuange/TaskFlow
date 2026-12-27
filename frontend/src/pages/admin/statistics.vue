<template>
  <div class="admin-page platform-page">
    <div class="tf-heading page-heading">
      <div>
        <span class="tf-title">平台统计</span>
        <span class="tf-caption">全平台用户、任务与复盘概览</span>
      </div>
      <TfAction v-if="ready && statistics && !error" class="tf-btn tf-btn-plain refresh-btn" :disabled="loading" @click="load">
        <TfIcon type="refreshempty" size="15" color="currentColor" />
        {{ loading ? '刷新中…' : '刷新数据' }}
      </TfAction>
    </div>
    <EmptyState v-if="!ready" :title="guardError ? '权限校验失败' : '正在验证管理员身份…'" :error="guardError" :action="guardError ? '重试' : ''" @action="enter" />
    <template v-else>
      <EmptyState v-if="error" title="平台统计加载失败" action="重试" error @action="load" />
      <span v-else-if="loading && !statistics" class="loading-hint" role="status">正在加载平台数据…</span>
      <template v-else-if="statistics">
        <span v-if="loading" class="updating-hint" role="status">正在更新平台数据…</span>
        <div class="metric-grid" :aria-busy="loading">
          <AdminMetricCard v-for="metric in platformMetrics" :key="metric.key" :metric="metric" :value="statistics[metric.key]" />
        </div>
        <div class="stats-note tf-card">
          <span class="note-icon"><TfIcon type="info" size="17" color="#038dec" /></span>
          <div class="note-copy">
            <span class="note-title">统计说明</span>
            <span class="note-desc">统计包含正常与禁用账号的数据；数据来自平台实时统计接口，手机端可下拉刷新当前页面。</span>
          </div>
        </div>
      </template>
      <EmptyState v-else title="暂无平台统计数据" description="当前没有可展示的统计数据，请稍后刷新" action="刷新" @action="load" />
    </template>
  </div>
</template>
<script setup>
import { useRouter, useRoute } from 'vue-router'
import { usePageScroll } from '../../composables/pageScroll'
import { toast } from '../../utils/ui'
import { ref, onMounted, onBeforeUnmount } from 'vue'
import EmptyState from '../../components/EmptyState.vue'
import AdminMetricCard from '../../components/AdminMetricCard.vue'
import { getPlatformStatistics } from '../../api/admin'
import { checkAdmin } from '../../utils/admin'
import { platformMetrics } from '../../utils/adminMetrics'

const router = useRouter()
const route = useRoute()
const ready = ref(false), guardError = ref(false), statistics = ref(null), loading = ref(false), error = ref(false)
let entryVersion = 0, requestVersion = 0, disposed = false
onMounted(() => {
  if (route.meta.guardError) guardError.value = true
  else { ready.value = true; load() }
})
usePageScroll(enter)
onBeforeUnmount(() => { disposed = true; ++entryVersion; ++requestVersion })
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
    ready.value = true; await load()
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
.platform-page { font-size: 14px; }
.platform-page .tf-title { font-size: 22px; }
.platform-page .tf-caption { font-size: 13px; }
.page-heading { align-items: flex-end; margin-bottom: 18px; }
.refresh-btn { min-height: 38px; padding: 0 14px; font-size: 13px; gap: 6px; }
.metric-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 12px; }
.loading-hint { display: block; padding: 26px 4px; color: #6b8198; font-size: 13px; text-align: center; }
.updating-hint { display: block; margin-bottom: 10px; color: #6b8198; font-size: 12px; }
.stats-note { display: flex; align-items: flex-start; gap: 10px; margin-top: 18px; padding: 14px 16px; }
.note-icon { flex: none; width: 34px; height: 34px; display: grid; place-items: center; border-radius: 10px; background: #eaf5ff; }
.note-copy { display: flex; flex-direction: column; gap: 3px; min-width: 0; }
.note-title { color: #163a5a; font-size: 13px; font-weight: 650; }
.note-desc { color: #6b8198; font-size: 12px; line-height: 1.55; }
@media (min-width: 768px) {
  .platform-page .tf-title { font-size: 26px; }
  .platform-page .tf-caption { font-size: 14px; }
  .page-heading { margin-bottom: 22px; }
  .metric-grid { grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 14px; }
}
@media (min-width: 1280px) {
  .metric-grid { grid-template-columns: repeat(5, minmax(0, 1fr)); }
}
</style>
