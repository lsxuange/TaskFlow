<template>
  <AppHeader />
  <view class="reviews tf-page">
    <view class="tf-heading">
      <text class="tf-title">复盘</text>
      <TfAction class="tf-btn tf-btn-primary" @click="create"><uni-icons type="plusempty" size="16" color="currentColor" />新建复盘</TfAction>
    </view>
    <view class="today tf-card tf-lift" @click="openToday">
      <view class="journal-icon"><uni-icons type="compose" size="26" color="currentColor" /></view>
      <view class="today-copy"><text class="card-title">今日复盘</text><text class="muted">{{ todayError ? '今日复盘加载失败' : today ? (today.summary || '今日复盘已记录') : '今天有哪些收获？' }}</text></view>
      <TfAction class="tf-link" @click.stop="openToday">{{ todayError ? '重试' : today ? '查看' : '去写' }} <uni-icons type="right" size="14" color="currentColor" /></TfAction>
    </view>
    <view class="filters">
      <view class="tf-segments" role="group" aria-label="复盘类型">
        <TfAction v-for="tab in tabs" :key="tab.value" :aria-pressed="filters.reviewType === tab.value" :class="{ 'is-active': filters.reviewType === tab.value }" @click="selectType(tab.value)">{{ tab.label }}</TfAction>
      </view>
      <view class="tf-search tf-card">
        <uni-icons type="search" size="19" color="#526e85" />
        <input v-model="filters.keyword" maxlength="200" aria-label="搜索复盘" placeholder="搜索标题或复盘内容" confirm-type="search" @confirm="load(true)"/>
        <TfAction @click="load(true)">搜索</TfAction>
      </view>
      <view class="dates">
        <picker mode="date" :value="filters.startDate || todayShanghai()" @change="setDate('startDate',$event.detail.value)"><TfAction aria-label="开始日期">{{ filters.startDate || '开始日期' }}</TfAction></picker><text>至</text>
        <picker mode="date" :value="filters.endDate || todayShanghai()" @change="setDate('endDate',$event.detail.value)"><TfAction aria-label="结束日期">{{ filters.endDate || '结束日期' }}</TfAction></picker>
        <TfAction class="tf-link" :disabled="!filters.startDate && !filters.endDate" @click="clearDates">清除</TfAction>
      </view>
    </view>
    <EmptyState v-if="error && !items.length" title="复盘加载失败" :description="error" action="重试" error @action="load(true)"/>
    <EmptyState v-else-if="loaded && !loading && !items.length" title="暂无复盘" description="写下收获、问题和下一步改进" action="新建复盘" @action="create"/>
    <view v-if="items.length" class="entries">
      <view v-for="item in items" :key="item.id" class="item tf-card tf-lift" @click="open(item.id)">
        <view class="entry-heading">
          <text class="type">{{ item.reviewType === 'DAILY' ? '每日复盘' : '事项复盘' }}</text>
          <text class="muted">{{ item.reviewDate }}</text>
        </view>
        <TfAction class="card-title" @click.stop="open(item.id)">{{ reviewTitle(item) }}</TfAction>
        <text v-if="item.summary" class="summary">{{ item.summary }}</text>
        <text v-if="item.taskTitle" class="muted">关联任务：{{ item.taskTitle }}</text>
      </view>
    </view>
    <TfAction v-if="error && items.length" class="error more" @click="load(false)">{{ error }} · 点击重试</TfAction>
    <text v-else-if="loading" class="more" role="status">加载中…</text>
    <TfAction v-else-if="items.length && items.length < total" class="tf-link more" @click="load(false)">加载更多</TfAction>
    <text v-else-if="items.length" class="more">已显示全部复盘</text>
  </view>
</template>

<script setup>
import { ref, reactive } from 'vue'
import { onShow, onReachBottom, onPullDownRefresh, onUnload } from '@dcloudio/uni-app'
import EmptyState from '../../components/EmptyState.vue'
import { listReviews, getDailyReview } from '../../api/review'
import { todayShanghai } from '../../utils/task'
import { reviewTitle } from '../../utils/review'
import { getToken } from '../../utils/request'
const tabs=[{value:'',label:'全部'},{value:'DAILY',label:'每日复盘'},{value:'TASK',label:'事项复盘'}]
const filters=reactive({reviewType:'',keyword:'',startDate:'',endDate:''})
const items=ref([]),today=ref(null),todayError=ref(''),page=ref(0),total=ref(0),loading=ref(false),loaded=ref(false),error=ref('')
let sequence=0,todaySequence=0
onShow(()=>{if(!getToken()){uni.reLaunch({url:'/pages/login/index'});return}load(true);loadToday()})
onUnload(()=>{sequence++;todaySequence++})
onReachBottom(()=>load(false))
onPullDownRefresh(async()=>{await Promise.all([load(true),loadToday()]);uni.stopPullDownRefresh()})
async function loadToday(){const seq=++todaySequence;todayError.value='';try{const value=await getDailyReview(todayShanghai());if(seq===todaySequence)today.value=value}catch(e){if(seq===todaySequence)todayError.value=e.message}}
async function load(reset){
  if(!reset&&(loading.value||items.value.length>=total.value))return
  const seq=++sequence,next=reset?1:page.value+1
  error.value=''
  if(reset){items.value=[];loaded.value=false}
  if(filters.startDate&&filters.endDate&&filters.startDate>filters.endDate){loading.value=false;error.value='开始日期不能晚于结束日期';return}
  loading.value=true
  try{const query=Object.fromEntries(Object.entries(filters).filter(([,v])=>v));const result=await listReviews({...query,page:next,pageSize:10});if(seq!==sequence)return;items.value=reset?result.records:[...items.value,...result.records];total.value=result.total;page.value=next;loaded.value=true}
  catch(e){if(seq===sequence)error.value=e.message}finally{if(seq===sequence)loading.value=false}
}
function selectType(value){filters.reviewType=value;load(true)}
function setDate(key,value){filters[key]=value;load(true)}
function clearDates(){filters.startDate='';filters.endDate='';load(true)}
function open(id){uni.navigateTo({url:`/pages/review/detail?id=${id}`})}
async function openToday(){if(todayError.value){await loadToday();return}if(today.value)open(today.value.id);else uni.navigateTo({url:`/pages/review/edit?type=DAILY&date=${todayShanghai()}`})}
function create(){uni.showActionSheet({itemList:['每日复盘','事项复盘'],success:({tapIndex})=>uni.navigateTo({url:`/pages/review/edit?type=${tapIndex===0?'DAILY':'TASK'}`})})}
</script>
<style scoped>
.today, .filters, .dates, .entry-heading { display: flex; align-items: center; gap: 16px; }
.today { padding: 22px 24px; background: linear-gradient(110deg, #fff 55%, #fef6e6); }
.journal-icon { display: grid; place-items: center; width: 48px; height: 48px; border-radius: 14px; background: var(--tf-warm); color: var(--tf-warning); }
.today-copy { min-width: 0; flex: 1; }
.today-copy .muted { white-space: nowrap; text-overflow: ellipsis; overflow: hidden; }
.today .tf-link { flex-shrink: 0; }
.filters { justify-content: space-between; flex-wrap: wrap; margin: 22px 0; }
.tf-search { flex: 1 1 280px; min-width: 0; }
.dates { gap: 10px; color: var(--tf-muted); font-size: 13px; }
.dates picker { padding: 10px; border-radius: 10px; background: white; border: 1px solid var(--tf-line); }
.entries { display: grid; grid-template-columns: repeat(2,minmax(0,1fr)); gap: var(--tf-gap); }
.item { padding: 22px; }
.entry-heading { justify-content: space-between; margin-bottom: 12px; }
.type { padding: 4px 9px; border-radius: 8px; color: var(--tf-cobalt-deep); background: var(--tf-soft); font-size: 13px; }
.today .card-title, .item .card-title { display: block; white-space: normal; text-align: left; overflow-wrap: anywhere; font-weight: 650; font-size: 17px; }
.muted { display: block; font-size: 13px; color: var(--tf-muted); overflow-wrap: anywhere; }
.summary { display: -webkit-box; -webkit-line-clamp: 3; -webkit-box-orient: vertical; overflow: hidden; margin: 10px 0; white-space: pre-wrap; overflow-wrap: anywhere; font-size: 14px; line-height: 1.7; color: #42637e; }
.reviews .more { display: block; text-align: center; color: var(--tf-muted); font-size: 14px; margin: 18px auto; }
.reviews .error { color: #b33a32; }
@media (max-width: 767px) {
  .reviews { padding: 20px 16px 36px; }
  .today, .item { padding: 16px; }
  .entries { grid-template-columns: minmax(0,1fr); }
  .filters { flex-direction: column; align-items: stretch; gap: 12px; margin: 16px 0; }
  .tf-search { flex: auto; }
  .dates { justify-content: space-between; gap: 4px; }
  .dates picker { padding: 10px 6px; }
}
</style>
