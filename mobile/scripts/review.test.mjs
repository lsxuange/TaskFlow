import test from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import vm from 'node:vm'
import { ref, reactive, computed } from 'vue'

const defer=()=>{let resolve,reject;const promise=new Promise((yes,no)=>{resolve=yes;reject=no});return {promise,resolve,reject}}
const utility=await readFile(new URL('../utils/review.js',import.meta.url),'utf8')
async function page(name,overrides={}) {
  const source=await readFile(new URL(`../pages/review/${name}.vue`,import.meta.url),'utf8')
  const script=source.match(/<script setup>([\s\S]*?)<\/script>/)[1].replace(/^import .*$/gm,'')
  const hooks={},navigation=[]
  const context=vm.createContext({ref,reactive,computed,console,
    onLoad:fn=>hooks.load=fn,onShow:fn=>hooks.show=fn,onUnload:fn=>hooks.unload=fn,onReachBottom:fn=>hooks.bottom=fn,onPullDownRefresh:fn=>hooks.refresh=fn,
    getCurrentPages:()=>[{},{}],getToken:()=> 'token',todayShanghai:()=> '2030-04-15',
    parseDate:value=>/^\d{4}-\d{2}-\d{2}$/.test(value||'')&&new Date(value+'T00:00:00Z').toISOString().slice(0,10)===value,
    uni:{navigateTo:({url})=>navigation.push(url),redirectTo:({url})=>navigation.push(url),navigateBack:()=>navigation.push('back'),switchTab:({url})=>navigation.push(url),reLaunch:()=>{},stopPullDownRefresh:()=>{}},
    listReviews:async()=>({records:[],total:0}),getDailyReview:async()=>null,getReviewTasks:async()=>({planned:[]}),
    getReview:async id=>({id:Number(id),reviewType:'DAILY',reviewDate:'2030-04-15'}),createReview:async()=>({id:1}),updateReview:async()=>({id:1}),deleteReview:async()=>{},
    listTasks:async()=>({records:[],total:0}),getTask:async id=>({id:Number(id),title:'任务'}),confirmAction:async()=>true,...overrides
  })
  vm.runInContext(utility.replace(/^import .*$/gm,'').replaceAll('export ',''),context)
  vm.runInContext(script,context)
  return {context,hooks,navigation,run:code=>vm.runInContext(code,context)}
}

test('review list ignores stale filters and retries the same failed page',async()=>{
  const stale=defer();let fail=true;const requests=[]
  const p=await page('list',{listReviews:async q=>{requests.push(q.page);if(q.reviewType==='DAILY')return stale.promise;if(q.page===2&&fail)throw Error('offline');return {records:[{id:q.page}],total:2}}})
  p.run("filters.reviewType='DAILY'");const old=p.run('load(true)');p.run("filters.reviewType='TASK'");await p.run('load(true)')
  stale.resolve({records:[{id:99}],total:100});await old;assert.equal(p.run('items.value[0].id'),1)
  await p.run('load(false)');assert.equal(p.run('page.value'),1);fail=false;await p.run('load(false)');assert.equal(p.run('items.value.length'),2);assert.deepEqual(requests,[1,1,2,2])
})
test('invalid date range blocks list query',async()=>{
  let calls=0;const p=await page('list',{listReviews:async()=>{calls++;return {records:[],total:0}}})
  p.run("filters.startDate='2030-04-16';filters.endDate='2030-04-15'");await p.run('load(true)');assert.equal(calls,0);assert.match(p.run('error.value'),/开始日期/)
})
test('daily date change ignores stale conflict and task responses, excluding own id',async()=>{
  const old=defer(),oldTasks=defer()
  const p=await page('edit',{getDailyReview:day=>day==='2030-04-15'?old.promise:Promise.resolve({id:7}),getReviewTasks:day=>day==='2030-04-15'?oldTasks.promise:Promise.resolve({planned:[{id:2}]})})
  p.run('id.value=7');const first=p.run('loadDate()');p.run("form.reviewDate='2030-04-16'");await p.run('loadDate()');old.resolve({id:99});oldTasks.resolve({planned:[{id:99}]});await first
  assert.equal(p.run('conflict.value'),null);assert.equal(p.run('related.value.planned[0].id'),2);assert.equal(p.run('checking.value'),false)
})
test('409 retains draft and offers explicit navigation to existing record',async()=>{
  const p=await page('edit',{createReview:async()=>{throw Object.assign(Error('已有复盘'),{statusCode:409})},getDailyReview:async()=>({id:12})})
  p.run("ready.value=true;form.lessons='保留我的草稿'");await p.run('save()')
  assert.equal(p.run('form.lessons'),'保留我的草稿');assert.equal(p.run('conflict.value.id'),12);assert.equal(p.navigation.length,0)
  await p.run('openConflict()');assert.deepEqual(p.navigation,['/pages/review/edit?id=12'])
})
test('save blocks duplicate clicks, handles failed precheck, and returns on success',async()=>{
  const pending=defer();let calls=0
  const p=await page('edit',{createReview:()=>{calls++;return pending.promise}})
  p.run("ready.value=true;checkError.value='offline'");await p.run('save()');assert.equal(calls,0)
  p.run("checkError.value=''");const first=p.run('save()');await p.run('save()');assert.equal(calls,1);pending.resolve({id:1});await first;assert.deepEqual(p.navigation,['back'])
})
test('task selection search isolates stale responses and retries failed next page',async()=>{
  const old=defer();let fail=true
  const p=await page('edit',{listTasks:async q=>{if(q.keyword==='old')return old.promise;if(q.page===2&&fail)throw Error('offline');return {records:[{id:q.page,title:'任务'}],total:2}}})
  p.run("taskKeyword.value='old'");const first=p.run('loadTasks(true)');p.run("taskKeyword.value='new'");await p.run('loadTasks(true)');old.resolve({records:[{id:99}],total:20});await first
  await p.run('loadTasks(false)');assert.equal(p.run('taskPage.value'),1);fail=false;await p.run('loadTasks(false)');assert.equal(p.run('taskItems.value.length'),2)
  p.run("taskPopup.value={close(){}};chooseTask({id:2,title:'任务二'})");assert.equal(p.run('form.taskId'),2);p.run('clearTask()');assert.equal(p.run('form.taskId'),null)
})
test('payload preserves omitted values and explicitly clears fields without changing type',async()=>{
  const p=await page('edit')
  const value=p.run("reviewPayload({reviewType:'TASK',reviewDate:'2030-04-15',title:'事件',taskId:null,lessons:''},{reviewType:'TASK',reviewDate:'2030-04-15',title:'事件',taskId:3,lessons:'旧内容'})")
  assert.deepEqual(JSON.parse(JSON.stringify(value)),{lessons:null,taskId:null})
  assert.match(p.run("validateReview({reviewType:'TASK',reviewDate:'2030-04-15',title:' '})"),/标题/)
})
test('detail confirms delete, prevents double clicks, and handles missing records',async()=>{
  const pending=defer();let calls=0
  const p=await page('detail',{deleteReview:()=>{calls++;return pending.promise}})
  p.run('id.value=5');const first=p.run('remove()');await Promise.resolve();await p.run('remove()');assert.equal(calls,1);pending.resolve();await first;assert.deepEqual(p.navigation,['back'])
  const missing=await page('detail',{getReview:async()=>{throw Object.assign(Error('已删除'),{statusCode:404})}});missing.run('id.value=5');await missing.run('load()');assert.equal(missing.run('unavailable.value'),true)
})
test('editor initializes from task entry and existing review without mutable type',async()=>{
  const p=await page('edit');p.hooks.load({type:'TASK',taskId:'42'});await new Promise(resolve=>setImmediate(resolve));assert.equal(p.run('form.taskId'),42);assert.equal(p.run('taskTitle.value'),'任务')
  const edit=await page('edit');edit.hooks.load({id:'7',type:'TASK'});await new Promise(resolve=>setImmediate(resolve));assert.equal(edit.run('form.reviewType'),'DAILY');assert.equal(edit.run('id.value'),7)
})
test('precheck network failure retains inputs and prevents save until retry succeeds',async()=>{
  let failed=true,calls=0
  const p=await page('edit',{getDailyReview:async()=>{if(failed)throw Error('offline');return null},createReview:async()=>{calls++}})
  p.run("ready.value=true;form.lessons='草稿'");await p.run('loadDate()');await p.run('save()');assert.equal(calls,0);assert.equal(p.run('form.lessons'),'草稿')
  failed=false;await p.run('loadDate()');await p.run('save()');assert.equal(calls,1)
})
test('cancel opening conflict and cancel deletion leave records and navigation unchanged',async()=>{
  let calls=0;const p=await page('edit',{confirmAction:async()=>false});p.run('conflict.value={id:9}');await p.run('openConflict()');assert.equal(p.navigation.length,0)
  const detail=await page('detail',{confirmAction:async()=>false,deleteReview:async()=>{calls++}});await detail.run('remove()');assert.equal(calls,0);assert.equal(detail.navigation.length,0)
})
test('direct-entry save or delete falls back to review tab without a previous page',async()=>{
  const p=await page('edit',{getCurrentPages:()=>[{}]});p.run('ready.value=true');await p.run('save()');assert.deepEqual(p.navigation,['/pages/review/list'])
  const detail=await page('detail',{getCurrentPages:()=>[{}]});detail.run('id.value=5');await detail.run('remove()');assert.deepEqual(detail.navigation,['/pages/review/list'])
})
