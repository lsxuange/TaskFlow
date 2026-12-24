<template>
  <AppHeader />
  <view class="notifications tf-page">
    <view class="tf-heading">
      <view><text class="tf-title">通知中心</text><text class="tf-caption">{{ unread }} 条未读</text></view>
      <TfAction class="tf-btn tf-btn-plain" :disabled="busy || !unread" @click="readAll">全部已读</TfAction>
    </view>
    <view class="tf-segments" role="group" aria-label="通知筛选">
      <TfAction v-for="tab in tabs" :key="tab.value" :class="{ 'is-active': filter === tab.value }" :aria-pressed="filter === tab.value" @click="select(tab.value)">{{ tab.label }}</TfAction>
    </view>
    <EmptyState v-if="error" title="通知加载失败" :description="error" action="重试" error @action="load(true)" />
    <EmptyState v-else-if="loaded && !items.length" title="暂无通知" />
    <view v-for="item in items" :key="item.id" class="notice tf-card tf-lift" @click="open(item, false)">
      <view class="notice-top">
        <TfAction class="notice-title" :disabled="busy" @click.stop="open(item, false)">{{ item.title }}</TfAction>
        <text v-if="!item.isRead" class="unread">未读</text>
      </view>
      <text class="type">{{ typeLabel(item.type) }}</text>
      <text class="content">{{ item.content }}</text>
      <view class="notice-top">
        <text class="date">{{ item.createTime }}</text>
        <TfAction class="tf-link" :disabled="busy" @click.stop="open(item, true)">详情</TfAction>
      </view>
    </view>
    <uni-load-more v-if="items.length || loading" :status="loading ? 'loading' : items.length < total ? 'more' : 'noMore'" :content-text="{ contentdown: '加载更多', contentrefresh: '加载中…', contentnomore: '已经到底了' }" @clickLoadMore="load(false)" />
    <uni-popup ref="popup" type="center">
      <view v-if="selected" class="detail tf-card" role="dialog" aria-label="通知详情">
        <text class="type">{{ typeLabel(selected.type) }}</text>
        <text class="detail-title">{{ selected.title }}</text>
        <text class="full-content">{{ selected.content }}</text>
        <text v-if="!selected.taskId" class="deleted">关联任务已删除</text>
        <text class="date">{{ selected.createTime }}</text>
        <TfAction v-if="selected.taskId" class="tf-btn tf-btn-primary" :disabled="busy" @click="openTask(selected)">查看任务</TfAction>
        <TfAction class="tf-btn tf-btn-plain" @click="popup.close()">关闭</TfAction>
      </view>
    </uni-popup>
  </view>
</template>
<script setup>
import { ref } from 'vue'
import { onLoad, onShow, onReachBottom, onPullDownRefresh } from '@dcloudio/uni-app'
import EmptyState from '../../components/EmptyState.vue'
import { listNotifications, getNotification, getUnreadCount, markNotificationRead, markAllNotificationsRead } from '../../api/notification'
import { getToken } from '../../utils/request'
const tabs = [{value:'',label:'全部'},{value:'false',label:'未读'}]
const typeLabel=(type)=>({TODAY_TASK:'今日任务',DUE_SOON:'即将到期',OVERDUE:'逾期提醒',TASK_REMINDER:'自定义提醒',TASK_DONE:'任务完成'}[type]||type)
const filter=ref(''),items=ref([]),total=ref(0),page=ref(0),unread=ref(0),loading=ref(false),loaded=ref(false),error=ref(''),busy=ref(false),selected=ref(null),popup=ref(null)
let sequence=0
let entryId=null
onLoad((query)=>{if(/^\d+$/.test(query.notificationId||''))entryId=query.notificationId})
onShow(async()=>{
  if(!getToken()){uni.reLaunch({url:'/pages/login/index'});return}
  await load(true)
  if(entryId){const id=entryId;entryId=null;await open({id},false)}
})
onReachBottom(()=>load(false))
onPullDownRefresh(async()=>{await load(true);uni.stopPullDownRefresh()})
function select(value){filter.value=value;load(true)}
async function load(reset){
  if(!reset&&(loading.value||items.value.length>=total.value))return
  const request=++sequence,next=reset?1:page.value+1
  if(reset)items.value=[]
  loading.value=true;error.value=''
  try{
    const [result,count]=await Promise.all([
      listNotifications({page:next,pageSize:10,...(filter.value?{isRead:filter.value}:{})}),
      getUnreadCount()
    ])
    if(request!==sequence)return
    items.value=reset?result.records:[...items.value,...result.records]
    total.value=result.total;page.value=next;unread.value=count.count;loaded.value=true
  }catch(e){if(request===sequence)error.value=e.message}
  finally{if(request===sequence)loading.value=false}
}
async function open(item,detailOnly=false){
  if(busy.value)return
  busy.value=true
  try{
    const notice=await getNotification(item.id)
    if(!notice.isRead){await markNotificationRead(item.id);notice.isRead=true}
    await load(true)
    if(!detailOnly&&notice.taskId){openTask(notice);return}
    selected.value=notice
    popup.value.open()
  }catch{}finally{busy.value=false}
}
function openTask(item){popup.value?.close();uni.navigateTo({url:`/pages/task/detail?id=${item.taskId}`})}
async function readAll(){
  if(busy.value||!unread.value)return
  busy.value=true
  try{await markAllNotificationsRead();await load(true)}
  catch{}finally{busy.value=false}
}
</script>
<style scoped>
.notifications { --tf-content-width: 880px; }
.notifications .tf-segments { margin-bottom: 16px; }
.notice { padding: 18px 22px 10px; margin-bottom: 14px; }
.notice-top { display: flex; align-items: center; justify-content: space-between; gap: 12px; }
.notice .notice-title { display: block; min-width: 0; text-align: left; white-space: normal; overflow-wrap: anywhere; font-size: 16px; font-weight: 650; }
.unread { flex: none; padding: 3px 9px; color: var(--tf-warning); background: var(--tf-warm); border-radius: 8px; font-size: 12px; }
.type { display: inline-block; margin-top: 6px; color: var(--tf-cobalt-deep); font-size: 13px; }
.content, .date { color: var(--tf-muted); }
.date { font-size: 13px; }
.notice .content { display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; overflow-wrap: anywhere; margin: 8px 0; }
.full-content { white-space: pre-wrap; overflow-wrap: anywhere; }
.deleted { color: #a44a3f; }
.detail { width: min(460px, calc(100vw - 36px)); max-height: 80vh; overflow-y: auto; padding: 22px; display: flex; flex-direction: column; gap: 14px; }
.detail-title { font-size: 18px; font-weight: 700; overflow-wrap: anywhere; }
.detail .tf-btn { flex-shrink: 0; }
@media (max-width: 767px) { .notifications { padding: 20px 16px 36px; } .notice { padding: 16px 16px 10px; } }
</style>
