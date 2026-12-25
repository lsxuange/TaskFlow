<template>
  <AppHeader />
  <div class="notifications tf-page">
    <div class="tf-heading">
      <div><span class="tf-title">通知中心</span><span class="tf-caption">{{ unread }} 条未读</span></div>
      <TfAction class="tf-btn tf-btn-plain" :disabled="busy || !unread" @click="readAll">全部已读</TfAction>
    </div>
    <div class="tf-segments" role="group" aria-label="通知筛选">
      <TfAction v-for="tab in tabs" :key="tab.value" :class="{ 'is-active': filter === tab.value }" :aria-pressed="filter === tab.value" @click="select(tab.value)">{{ tab.label }}</TfAction>
    </div>
    <EmptyState v-if="error" title="通知加载失败" :description="error" action="重试" error @action="load(true)" />
    <EmptyState v-else-if="loaded && !items.length" title="暂无通知" />
    <div v-for="item in items" :key="item.id" class="notice tf-card tf-lift" @click="open(item, false)">
      <div class="notice-top">
        <TfAction class="notice-title" :disabled="busy" @click.stop="open(item, false)">{{ item.title }}</TfAction>
        <span v-if="!item.isRead" class="unread">未读</span>
      </div>
      <span class="type">{{ typeLabel(item.type) }}</span>
      <span class="content">{{ item.content }}</span>
      <div class="notice-top">
        <span class="date">{{ item.createTime }}</span>
        <TfAction class="tf-link" :disabled="busy" @click.stop="open(item, true)">详情</TfAction>
      </div>
    </div>
    <ElButton v-if="items.length || loading" text class="notice-more" :loading="loading" :disabled="items.length >= total" @click="load(false)">
      {{ loading ? '加载中…' : items.length < total ? '加载更多' : '已经到底了' }}
    </ElButton>
    <TfPopup ref="popup" center title="通知详情">
      <div v-if="selected" class="detail tf-card">
        <span class="type">{{ typeLabel(selected.type) }}</span>
        <span class="detail-title">{{ selected.title }}</span>
        <span class="full-content">{{ selected.content }}</span>
        <span v-if="!selected.taskId" class="deleted">关联任务已删除</span>
        <span class="date">{{ selected.createTime }}</span>
        <TfAction v-if="selected.taskId" class="tf-btn tf-btn-primary" :disabled="busy" @click="openTask(selected)">查看任务</TfAction>
        <TfAction class="tf-btn tf-btn-plain" @click="popup.close()">关闭</TfAction>
      </div>
    </TfPopup>
  </div>
</template>
<script setup>
import { ElButton } from 'element-plus'
import TfPopup from '../../components/TfPopup.vue'
import { useRouter, useRoute } from 'vue-router'
import { usePageScroll } from '../../composables/pageScroll'
import { ref, onMounted } from 'vue'
import EmptyState from '../../components/EmptyState.vue'
import { listNotifications, getNotification, getUnreadCount, markNotificationRead, markAllNotificationsRead } from '../../api/notification'

const router = useRouter()
const route = useRoute()
const tabs = [{value:'',label:'全部'},{value:'false',label:'未读'}]
const typeLabel=(type)=>({TODAY_TASK:'今日任务',DUE_SOON:'即将到期',OVERDUE:'逾期提醒',TASK_REMINDER:'自定义提醒',TASK_DONE:'任务完成'}[type]||type)
const filter=ref(''),items=ref([]),total=ref(0),page=ref(0),unread=ref(0),loading=ref(false),loaded=ref(false),error=ref(''),busy=ref(false),selected=ref(null),popup=ref(null)
let sequence=0
onMounted(async () => {
  const id = route.query.notificationId
  // Consume the one-shot deep link before pushing a task so Back stays on the list.
  if (id) await router.replace(route.path)
  await load(true)
  if (/^\d+$/.test(id || '') && popup.value) await open({ id }, false)
})
usePageScroll(() => load(true), ()=>load(false))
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
    if (!popup.value) return
    if(!detailOnly&&notice.taskId){openTask(notice);return}
    selected.value=notice
    popup.value.open()
  }catch{}finally{busy.value=false}
}
function openTask(item){popup.value?.close();router.push(`/pages/task/detail?id=${item.taskId}`)}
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
