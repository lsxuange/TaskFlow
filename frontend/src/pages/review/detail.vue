<template>
  <AppHeader />
  <div class="detail tf-page">
    <div class="tf-heading"><span class="tf-title">复盘详情</span><TfAction class="tf-link" :disabled="busy" @click="backFromReview">返回</TfAction></div>
    <EmptyState v-if="error" title="复盘不可用" :description="error" :action="unavailable?'返回':'重试'" error @action="unavailable?backFromReview():load()"/>
    <span v-else-if="!review" class="muted">加载中…</span>
    <template v-else>
      <div class="tf-card card"><span class="type">{{ review.reviewType==='DAILY'?'每日复盘':'事项复盘' }}</span><span class="title">{{ reviewTitle(review) }}</span><span class="muted">复盘日期 {{ review.reviewDate }}</span><TfAction v-if="review.taskId" class="tf-link task" @click="openTask">关联任务：{{ review.taskTitle }} ›</TfAction><span v-else-if="review.reviewType==='TASK'" class="muted">未关联任务</span></div>
      <div class="tf-card card"><div v-for="[key,label] in reviewFields(review.reviewType)" :key="key" class="section"><span class="label">{{ label }}</span><span class="content" :class="{muted:!review[key]}">{{ review[key] || '未填写' }}</span></div></div>
      <span class="muted time">创建于 {{ review.createTime }}<span v-if="review.updateTime!==review.createTime"> · 更新于 {{ review.updateTime }}</span></span>
      <div class="actions">
        <TfAction class="tf-btn tf-btn-primary" :disabled="busy" @click="edit">编辑复盘</TfAction>
        <TfAction class="tf-btn danger" :disabled="busy" @click="remove">删除复盘</TfAction>
      </div>
    </template>
  </div>
</template>

<script setup>
import { useRouter, useRoute } from 'vue-router'
import { useBack } from '../../utils/navigation'
import { ref, onMounted, onBeforeUnmount } from 'vue'
import EmptyState from '../../components/EmptyState.vue'
import { getReview, deleteReview } from '../../api/review'
import { confirmAction } from '../../utils/task'
import { reviewTitle, reviewFields } from '../../utils/review'

const router = useRouter()
const route = useRoute()
const backFromReview = useBack('/pages/review/list')
const id=ref(null),review=ref(null),error=ref(''),unavailable=ref(false),busy=ref(false)
let sequence=0
id.value = /^[1-9]\d*$/.test(route.query.id || '') ? route.query.id : null
onMounted(load)
onBeforeUnmount(()=>sequence++)
async function load() {
  const seq = ++sequence
  error.value = ''
  unavailable.value = !id.value
  if (unavailable.value) {
    error.value = '无效的复盘编号'
    return
  }
  try {
    const value = await getReview(id.value)
    if (seq === sequence) review.value = value
  } catch (cause) {
    if (seq !== sequence) return
    review.value = null
    error.value = cause.message
    unavailable.value = [403, 404].includes(cause.statusCode)
  }
}
function edit(){if(!busy.value)router.push(`/pages/review/edit?id=${id.value}`)}
function openTask(){router.push(`/pages/task/detail?id=${review.value.taskId}`)}
async function remove(){if(busy.value)return;busy.value=true;try{if(!await confirmAction('删除复盘','删除后无法恢复，确认删除这条复盘？'))return;await deleteReview(id.value);backFromReview()}catch{}finally{busy.value=false}}
</script>
<style scoped>
.detail{padding:0.875rem}.card{padding:0.875rem;margin-bottom:0.6875rem}.type{font-size:0.75rem;color:#038dec}.title,.muted,.label,.content,.task{display:block;overflow-wrap:anywhere}.title{font-size:1.125rem;font-weight:700;margin:0.5rem 0}.muted{font-size:0.75rem;color:#86909c;line-height:1.7}.task{margin-top:0.6875rem;width:100%;text-align:left;display:flex;justify-content:flex-start;align-items:flex-start}.link{color:#038dec}.section{margin-bottom:0.9375rem}.section:last-child{margin-bottom:0}.label{font-size:0.875rem;font-weight:650;margin-bottom:0.4375rem}.content{white-space:pre-wrap;line-height:1.8;font-size:0.875rem}.content.muted{font-size:0.78125rem}.actions{display:flex;gap:0.625rem;margin:0.9375rem 0}.actions button{flex:1;font-size:0.875rem}.danger{color:#b33a32}.time{padding:0 0.25rem}
.actions .danger { color: #a82b34; background: #fff0f0; }
.detail .muted { color: var(--tf-muted); }
.detail .link, .detail .type { color: var(--tf-cobalt-deep); }
@media (min-width: 768px) {
  .detail { --tf-content-width: 840px; padding: 32px 28px 56px; }
  .card { padding: 24px 30px; margin-bottom: 18px; }
  .section { margin-bottom: 20px; }
  .title { font-size: 24px; }
  .label { font-size: 16px; }
  .content { font-size: 15px; }
  .actions { justify-content: flex-end; gap: 12px; }
  .actions .tf-action { flex: none; }
}
</style>
