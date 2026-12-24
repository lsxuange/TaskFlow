import test from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import vm from 'node:vm'
import { ref, computed } from 'vue'

const defer=()=>{let resolve,reject;const promise=new Promise((yes,no)=>{resolve=yes;reject=no});return {promise,resolve,reject}}
async function page(name,overrides={}){
  const source=await readFile(new URL(`../pages/${name}/${name==='workbench'?'index':'list'}.vue`,import.meta.url),'utf8')
  const script=source.match(/<script setup>([\s\S]*?)<\/script>/)[1].replace(/^import .*$/gm,'')
  const navigations=[],hooks={}
  const context=vm.createContext({
    ref,computed,console,
    onLoad:fn=>hooks.load=fn,onShow:fn=>hooks.show=fn,onReachBottom:fn=>hooks.bottom=fn,onPullDownRefresh:fn=>hooks.refresh=fn,
    getToken:()=> 'test-token',
    uni:{navigateTo:value=>navigations.push(value.url),reLaunch:()=>{},stopPullDownRefresh:()=>{}},
    getUnreadCount:async()=>({count:0}),listNotifications:async()=>({records:[],total:0}),
    getNotification:async id=>({id,isRead:false,taskId:null}),markNotificationRead:async()=>{},markAllNotificationsRead:async()=>{},
    useUserStore:()=>({displayName:'测试用户'}),todayShanghai:()=> '2030-04-15',
    getDashboardSummary:async()=>({todayTodoCount:0}),updateTaskStatus:async()=>{},updateTaskPriority:async()=>{},
    confirmAction:async()=>true,statusLabel:x=>x,selectPriority:async()=>null,
    ...overrides
  })
  vm.runInContext(script,context)
  return {context,hooks,navigations,run:code=>vm.runInContext(code,context)}
}

test('notification filter changes discard slow old responses and keep the latest page',async()=>{
  const old=defer(),current=defer()
  const p=await page('notification',{listNotifications:query=>query.isRead==='false'?current.promise:old.promise})
  const first=p.run('load(true)')
  p.run("filter.value='false'")
  const second=p.run('load(true)')
  current.resolve({records:[{id:2}],total:1});await second
  old.resolve({records:[{id:1}],total:20});await first
  assert.equal(p.run('items.value[0].id'),2)
  assert.equal(p.run('total.value'),1)
  assert.equal(p.run('loading.value'),false)
})

test('notification pagination failure preserves prior items and retry requests the same next page',async()=>{
  let fail=true
  const requested=[]
  const p=await page('notification',{listNotifications:async query=>{
    requested.push(query.page)
    if(query.page===2&&fail)throw Error('offline')
    return {records:[{id:query.page}],total:2}
  }})
  await p.run('load(true)')
  await p.run('load(false)')
  assert.equal(p.run('items.value.length'),1)
  assert.equal(p.run('page.value'),1)
  fail=false
  await p.run('load(false)')
  assert.equal(p.run('items.value.length'),2)
  assert.deepEqual(requested,[1,2,2])
})

test('notification body marks read before task navigation; detail always opens popup and refreshes unread filter',async()=>{
  const order=[],p=await page('notification',{
    getNotification:async id=>({id,taskId:42,isRead:false}),
    markNotificationRead:async()=>order.push('read'),
    listNotifications:async()=>{order.push('refresh');return {records:[],total:0}}
  })
  p.run("filter.value='false';popup.value={open:()=>{},close:()=>{}}")
  await p.run('open({id:1},false)')
  assert.deepEqual(order,['read','refresh'])
  assert.deepEqual(p.navigations,['/pages/task/detail?id=42'])
  await p.run('open({id:1},true)')
  assert.equal(p.navigations.length,1)
  assert.equal(p.run('selected.value.taskId'),42)
  assert.equal(p.run('items.value.length'),0)
})

test('failed mark-read never navigates, and deleted tasks open retained detail',async()=>{
  let fail=true,opens=0
  const p=await page('notification',{
    getNotification:async id=>({id,taskId:fail?42:null,isRead:false,content:'保留正文'}),
    markNotificationRead:async()=>{if(fail)throw Error('offline')}
  })
  p.context.popupFixture={open:()=>opens++,close:()=>{}}
  p.run('popup.value=popupFixture')
  await p.run('open({id:1})')
  assert.equal(p.navigations.length,0);assert.equal(opens,0)
  fail=false
  await p.run('open({id:1})')
  assert.equal(p.run('selected.value.taskId'),null);assert.equal(opens,1)
})

test('read-all is guarded while pending and refreshes the unread list',async()=>{
  const pending=defer();let calls=0
  const p=await page('notification',{markAllNotificationsRead:()=>{calls++;return pending.promise}})
  p.run("unread.value=2;filter.value='false';items.value=[{id:1},{id:2}]")
  const first=p.run('readAll()');await p.run('readAll()')
  assert.equal(calls,1)
  pending.resolve({updatedCount:2});await first
  assert.equal(p.run('items.value.length'),0)
  assert.equal(p.run('unread.value'),0)
  assert.equal(p.run('busy.value'),false)
})

test('dashboard keeps newest aggregate response and navigation targets a non-tab notification page',async()=>{
  const old=defer(),current=defer();let calls=0
  const p=await page('workbench',{getDashboardSummary:()=>++calls===1?old.promise:current.promise})
  const first=p.run('load()'),second=p.run('load()')
  current.resolve({todayTodoCount:2});await second
  old.resolve({todayTodoCount:1});await first
  assert.equal(p.run('summary.value.todayTodoCount'),2)
  p.run('openNotifications();openNotice({id:7})')
  assert.deepEqual(p.navigations,['/pages/notification/list','/pages/notification/list?notificationId=7'])
})
