<template>
  <AppHeader />
  <view class="detail tf-page">
    <view class="tf-heading"><text class="tf-title">复盘详情</text><TfAction class="tf-link" :disabled="busy" @click="backFromReview">返回</TfAction></view>
    <EmptyState v-if="error" title="复盘不可用" :description="error" :action="unavailable?'返回':'重试'" error @action="unavailable?backFromReview():load()"/>
    <text v-else-if="!review" class="muted">加载中…</text>
    <template v-else>
      <view class="tf-card card"><text class="type">{{ review.reviewType==='DAILY'?'每日复盘':'事项复盘' }}</text><text class="title">{{ reviewTitle(review) }}</text><text class="muted">复盘日期 {{ review.reviewDate }}</text><TfAction v-if="review.taskId" class="tf-link task" @click="openTask">关联任务：{{ review.taskTitle }} ›</TfAction><text v-else-if="review.reviewType==='TASK'" class="muted">未关联任务</text></view>
      <view class="tf-card card"><view v-for="[key,label] in reviewFields(review.reviewType)" :key="key" class="section"><text class="label">{{ label }}</text><text class="content" :class="{muted:!review[key]}">{{ review[key] || '未填写' }}</text></view></view>
      <text class="muted time">创建于 {{ review.createTime }}<text v-if="review.updateTime!==review.createTime"> · 更新于 {{ review.updateTime }}</text></text>
      <view class="actions">
        <TfAction class="tf-btn tf-btn-primary" :disabled="busy" @click="edit">编辑复盘</TfAction>
        <TfAction class="tf-btn danger" :disabled="busy" @click="remove">删除复盘</TfAction>
      </view>
    </template>
  </view>
</template>

<script setup>
import { ref } from 'vue'
import { onLoad, onShow, onUnload } from '@dcloudio/uni-app'
import EmptyState from '../../components/EmptyState.vue'
import { getReview, deleteReview } from '../../api/review'
import { getToken } from '../../utils/request'
import { confirmAction } from '../../utils/task'
import { reviewTitle, reviewFields, backFromReview } from '../../utils/review'
const id=ref(null),review=ref(null),error=ref(''),unavailable=ref(false),busy=ref(false)
let sequence=0
onLoad(query=>{id.value=/^[1-9]\d*$/.test(query.id||'')?query.id:null})
onShow(()=>{if(!getToken()){uni.reLaunch({url:'/pages/login/index'});return}load()})
onUnload(()=>sequence++)
async function load(){const seq=++sequence;error.value='';unavailable.value=false;try{if(!id.value){unavailable.value=true;throw Error('无效的复盘编号')}const value=await getReview(id.value);if(seq===sequence)review.value=value}catch(e){if(seq===sequence){review.value=null;error.value=e.message;unavailable.value=unavailable.value||[403,404].includes(e.statusCode)}}}
function edit(){if(!busy.value)uni.navigateTo({url:`/pages/review/edit?id=${id.value}`})}
function openTask(){uni.navigateTo({url:`/pages/task/detail?id=${review.value.taskId}`})}
async function remove(){if(busy.value)return;busy.value=true;try{if(!await confirmAction('删除复盘','删除后无法恢复，确认删除这条复盘？'))return;await deleteReview(id.value);backFromReview()}catch{}finally{busy.value=false}}
</script>
<style scoped>
.detail{padding:28rpx}.card{padding:28rpx;margin-bottom:22rpx}.type{font-size:24rpx;color:#038dec}.title,.muted,.label,.content,.task{display:block;overflow-wrap:anywhere}.title{font-size:36rpx;font-weight:700;margin:16rpx 0}.muted{font-size:24rpx;color:#86909c;line-height:1.7}.task{margin-top:22rpx}.link{color:#038dec}.section{margin-bottom:30rpx}.section:last-child{margin-bottom:0}.label{font-size:28rpx;font-weight:650;margin-bottom:14rpx}.content{white-space:pre-wrap;line-height:1.8;font-size:28rpx}.content.muted{font-size:25rpx}.actions{display:flex;gap:20rpx;margin:30rpx 0}.actions button{flex:1;font-size:28rpx}.danger{color:#b33a32}.time{padding:0 8rpx}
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
