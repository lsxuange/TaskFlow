<template>
  <AppHeader />
  <div class="tf-page platform-page">
    <div class="tf-heading"><div><span class="tf-title">平台统计</span><span class="tf-caption">全平台用户、任务与复盘概览</span></div></div>
    <EmptyState v-if="!ready" :title="guardError ? '权限校验失败' : '正在验证管理员身份…'" :error="guardError" :action="guardError ? '重试' : ''" @action="enter" />
    <template v-else>
      <span v-if="loading" class="hint">正在更新平台数据…</span>
      <EmptyState v-if="error" title="平台统计加载失败" action="重试" error @action="load" />
      <div v-if="statistics" class="metric-grid">
        <div v-for="metric in metrics" :key="metric.key" class="tf-card metric" :class="metric.tone"><div class="metric-icon"><TfIcon :type="metric.icon" size="24" :color="metric.color" /></div><span class="metric-value"><CountUp :value="statistics[metric.key]" /></span><span class="metric-label">{{ metric.label }}</span></div>
      </div>
      <span class="hint">统计包含正常与禁用账号的数据。下拉可刷新。</span>
    </template>
  </div>
</template>
<script setup>
import { useRouter, useRoute } from 'vue-router'
import { usePageScroll } from '../../composables/pageScroll'
import { toast } from '../../utils/ui'
import { ref, onMounted, onBeforeUnmount } from 'vue'
import EmptyState from '../../components/EmptyState.vue'
import CountUp from '../../components/CountUp.vue'
import { getPlatformStatistics } from '../../api/admin'
import { checkAdmin } from '../../utils/admin'

const router = useRouter()
const route = useRoute()
const ready = ref(false), guardError = ref(false), statistics = ref(null), loading = ref(false), error = ref(false)
const metrics = [
  { key: 'userTotal', label: '用户总数', icon: 'staff', tone: 'wide', color: '#038dec' },
  { key: 'userEnabledCount', label: '正常用户', icon: 'person', tone: 'green', color: '#00a870' },
  { key: 'userDisabledCount', label: '禁用用户', icon: 'locked', tone: 'red', color: '#f53f3f' },
  { key: 'taskTotalCount', label: '任务总数', icon: 'list', tone: 'blue', color: '#038dec' },
  { key: 'reviewTotalCount', label: '复盘总数', icon: 'compose', tone: 'amber', color: '#d97706' }
]
let entryVersion = 0, requestVersion = 0, disposed = false
onMounted(() => {
  if (route.meta.guardError) guardError.value = true
  else { ready.value = true; load() }
})
usePageScroll(enter)
onBeforeUnmount(() => { disposed = true; ++entryVersion; ++requestVersion })
async function enter() {
  const version = ++entryVersion
  ++requestVersion; ready.value = false; guardError.value = false; statistics.value = null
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
.metric-grid { display: grid; grid-template-columns: repeat(2,minmax(0,1fr)); gap: var(--tf-gap); }
.metric { padding: 20px; }
.metric.wide { grid-column: 1 / -1; background: linear-gradient(120deg, var(--tf-soft), white); }
.metric-icon { width: 42px; height: 42px; display: grid; place-items: center; border-radius: 13px; background: var(--tf-soft); }
.green .metric-icon { background: #e8f8f0; }
.red .metric-icon { background: #fff1f0; }
.amber .metric-icon { background: var(--tf-warm); }
.metric-value { display: block; font-size: 30px; font-weight: 700; margin: 12px 0 4px; overflow-wrap: anywhere; }
.metric-label, .hint { color: var(--tf-muted); font-size: 14px; }
.hint { display: block; padding: 18px 0; }
@media (min-width: 960px) {
  .metric-grid { grid-template-columns: 1.2fr repeat(4,minmax(0,1fr)); }
  .metric.wide { grid-column: auto; }
}
@media (max-width: 767px) { .platform-page { padding: 20px 16px 36px; } }
</style>
