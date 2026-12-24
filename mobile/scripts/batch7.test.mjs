import test from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import vm from 'node:vm'
import { ref, reactive, computed } from 'vue'

const tick = async () => { for (let i=0;i<10;i++) await Promise.resolve() }
const defer = () => { let resolve, reject; const promise = new Promise((yes,no) => { resolve=yes; reject=no }); return { promise,resolve,reject } }
async function script(file, overrides = {}) {
  let source = await readFile(new URL(file, import.meta.url),'utf8')
  if (source.includes('<script setup>')) source = source.split('<script setup>')[1].split('</script>')[0]
  source = source.replace(/^import .*$/gm,'').replace(/^export /gm,'')
  const hooks={}, events=[], store={ token:'token', user:{ id:1,role:'ADMIN',nickname:'Original' },setUser(profile){this.user=profile} }
  const context=vm.createContext({ ref,reactive,computed,defineExpose:()=>{},onShow:fn=>hooks.show=fn,onPullDownRefresh:fn=>hooks.pull=fn,onReachBottom:fn=>hooks.bottom=fn,onUnload:fn=>hooks.unload=fn,
    useUserStore:()=>store,checkAdmin:async()=>true,listUsers:async()=>({ records:[],total:0 }),getUser:async id=>({id}),setUserStatus:async(id,status)=>({id,status}),getPlatformStatistics:async()=>({userTotal:4}),updateProfile:async data=>({...store.user,...data}),confirmAction:async()=>true,
    uni:{showToast:value=>events.push(['toast',value]),reLaunch:value=>events.push(['login',value]),switchTab:value=>events.push(['tab',value]),stopPullDownRefresh:()=>events.push(['stop'])},...overrides })
  vm.runInContext(source,context)
  return {context,hooks,events,store,run:code=>vm.runInContext(code,context),get:code=>vm.runInContext(code,context)}
}
const users = overrides => script('../pages/admin/users.vue',overrides)

test('user list and platform statistics use separate APIs and routes',async()=>{
  let lists=0,stats=0
  const overrides={listUsers:async()=>{lists++;return {records:[],total:0}},getPlatformStatistics:async()=>{stats++;return {userTotal:9}}}
  const u=await users(overrides);await u.hooks.show();assert.equal(lists,1);assert.equal(stats,0)
  const s=await script('../pages/admin/statistics.vue',overrides);await s.hooks.show();assert.equal(lists,1);assert.equal(stats,1)
  await s.hooks.show();assert.equal(stats,2)
  const pages=JSON.parse(await readFile(new URL('../pages.json',import.meta.url),'utf8')).pages
  assert.equal(pages.length,14)
  for(const path of ['pages/admin/users','pages/admin/statistics']) assert.equal(pages.find(p=>p.path===path).style.enablePullDownRefresh,true)
})
test('both pages stop before data requests when role guard denies and allow retry on guard failure',async()=>{
  for(const file of ['users','statistics']) {
    let allow=false,calls=0
    const p=await script(`../pages/admin/${file}.vue`,{checkAdmin:async()=>{if(!allow)throw Error('offline');return true},listUsers:async()=>{calls++;return {records:[],total:0}},getPlatformStatistics:async()=>{calls++;return {userTotal:0}}})
    await p.hooks.show();assert.equal(calls,0);assert.equal(p.get('guardError.value'),true)
    allow=true;await p.run('enter()');assert.equal(calls,1);assert.equal(p.get('ready.value'),true)
    p.context.checkAdmin=async()=>false;await p.hooks.show();assert.equal(calls,1);assert.equal(p.get('ready.value'),false)
  }
})
test('guard refreshes server profile, redirects guests and denies a stale cached admin role',async()=>{
  let calls=0
  const p=await script('../utils/admin.js',{getProfile:async()=>{calls++;return {id:1,role:'USER'}}})
  p.store.token='';assert.equal(await p.run('checkAdmin()'),false);assert.equal(calls,0);assert.equal(p.events[0][0],'login')
  p.store.token='token';assert.equal(await p.run('checkAdmin()'),false);assert.equal(calls,1);assert.equal(p.store.user.role,'USER');assert.equal(p.events.at(-1)[0],'tab')
  p.context.getProfile=async()=>({id:1,role:'ADMIN'});assert.equal(await p.run('checkAdmin()'),true)
})
test('search/filter races discard old pages and submit both keyword and status',async()=>{
  const old=defer(), recent=defer(), requests=[]
  const p=await users({listUsers:params=>{requests.push(params);return requests.length===1?old.promise:recent.promise}})
  const entering=p.hooks.show();await tick()
  p.run("keyword.value=' hello '; filter('0')");recent.resolve({records:[{id:3}],total:1});await tick()
  old.resolve({records:[{id:2}],total:8});await entering
  assert.equal(p.get('records.value[0].id'),3);assert.equal(p.get('total.value'),1)
  assert.equal(requests[1].keyword,'hello');assert.equal(requests[1].status,'0');assert.equal(requests[1].page,1)
})
test('pagination failure retains data, retry uses same next page and suppresses duplicate rows',async()=>{
  let fail=true, requests=[]
  const p=await users({listUsers:async params=>{requests.push(params.page);if(params.page===1)return {records:[{id:1}],total:3};if(fail)throw Error('offline');return {records:[{id:1},{id:2}],total:3}}})
  await p.hooks.show();p.hooks.bottom();await tick()
  assert.equal(p.get('listError.value'),true);assert.equal(p.get('records.value.length'),1);assert.equal(p.get('page.value'),1)
  fail=false;await p.run('load(failedMore.value)');assert.equal(p.get('records.value.length'),2);assert.deepEqual(requests,[1,2,2])
})
test('detail errors retry independently, late response cannot overwrite a different or closed detail',async()=>{
  const pending=defer();let calls=0
  const p=await users({getUser:async id=>{if(id===2)return pending.promise;if(++calls===1)throw Error('offline');return {id}}})
  p.run('detailPopup.value={open(){},close(){}};openDetail(1)');await tick();assert.equal(p.get('detailError.value'),true)
  await p.run('loadDetail(1)');assert.equal(p.get('detail.value.id'),1)
  p.run('openDetail(2);openDetail(3)');await tick();pending.resolve({id:2});await tick();assert.equal(p.get('detail.value.id'),3)
  p.run('closeDetail()');assert.equal(p.get('detail.value'),null)
})
test('status confirmation cancel, self protection and double clicks never issue extra mutations',async()=>{
  const confirm=defer(), save=defer();let calls=0
  const p=await users({confirmAction:()=>confirm.promise,setUserStatus:()=>{calls++;return save.promise}})
  await p.hooks.show();await p.run('toggle({id:1,status:1})');assert.equal(calls,0)
  const changing=p.run("toggle({id:2,status:1,username:'test'})");await p.run('toggle({id:2,status:1})');assert.equal(calls,0)
  confirm.resolve(false);await changing;assert.equal(calls,0);assert.equal(p.get('busyId.value'),null)
  p.context.confirmAction=async()=>true
  const second=p.run('toggle({id:2,status:1})');await tick();await p.run('toggle({id:2,status:1})');assert.equal(calls,1)
  save.resolve({id:2,status:0});await second;assert.equal(p.get('busyId.value'),null)
})
test('successful status update refreshes filtered first page and open detail; failure keeps existing status',async()=>{
  const queries=[]
  const p=await users({listUsers:async params=>{queries.push(params);return {records:[],total:0}}})
  await p.hooks.show();p.run("status.value='1';detailId.value=2;detail.value={id:2,status:1}")
  await p.run('toggle({id:2,status:1})');assert.equal(p.get('detail.value.status'),0);assert.equal(queries.at(-1).page,1);assert.equal(queries.at(-1).status,'1')
  p.context.setUserStatus=async()=>{throw Error('offline')};await p.run('toggle({id:2,status:0})');assert.equal(p.get('detail.value.status'),0)
})
test('statistics failure is retryable and newer refresh wins; pull refresh always stops',async()=>{
  const old=defer();let calls=0
  const p=await script('../pages/admin/statistics.vue',{getPlatformStatistics:()=>{calls++;if(calls===1)throw Error('offline');if(calls===2)return old.promise;return Promise.resolve({userTotal:7})}})
  await p.hooks.show();assert.equal(p.get('error.value'),true)
  const second=p.run('load()');await p.hooks.pull();assert.equal(p.get('statistics.value.userTotal'),7)
  old.resolve({userTotal:2});await second;assert.equal(p.get('statistics.value.userTotal'),7);assert.equal(p.events.at(-1)[0],'stop')
})
test('unloaded admin pages ignore pending responses',async()=>{
  for(const name of ['users','statistics']) {
    const response=defer()
    const p=await script(`../pages/admin/${name}.vue`,{listUsers:()=>response.promise,getPlatformStatistics:()=>response.promise})
    const entering=p.hooks.show();await tick();p.hooks.unload();response.resolve({records:[{id:9}],total:1,userTotal:9});await entering
    assert.equal(name==='users'?p.get('records.value.length'):p.get('statistics.value'),name==='users'?0:null)
  }
})
test('nickname rejects whitespace/overlength, skips unchanged, sends only nickname and updates store',async()=>{
  const payloads=[],p=await script('../components/ProfileEditor.vue',{updateProfile:async data=>{payloads.push(data);return {id:1,role:'ADMIN',nickname:data.nickname}}})
  p.run('popup.value={open(){},close(){}};open()');await p.run('save()');assert.equal(payloads.length,0)
  for(const value of ['   ','x'.repeat(51)]) { p.context.value=value;p.run('nickname.value=value');await p.run('save()');assert.ok(p.get('error.value')) }
  p.run("nickname.value='New nickname'");await p.run('save()');assert.equal(payloads.length,1);assert.deepEqual(Object.keys(payloads[0]),['nickname']);assert.equal(p.store.user.nickname,'New nickname')
})
test('nickname failure retains input and confirmed store; pending save prevents duplicate submission',async()=>{
  const response=defer();let calls=0
  const p=await script('../components/ProfileEditor.vue',{updateProfile:()=>{calls++;return response.promise}})
  p.run("popup.value={open(){},close(){}};open();nickname.value='new'")
  const saving=p.run('save()');await p.run('save()');assert.equal(calls,1)
  response.reject(Error('offline'));await saving;assert.equal(p.get('nickname.value'),'new');assert.equal(p.store.user.nickname,'Original');assert.equal(p.get('error.value'),'offline')
})
test('nickname response from an old session cannot replace a newly logged in user',async()=>{
  const response=defer(),p=await script('../components/ProfileEditor.vue',{updateProfile:()=>response.promise})
  p.run("popup.value={open(){},close(){}};open();nickname.value='new'");const saving=p.run('save()')
  p.store.token='other';p.store.user={id:8,nickname:'Other'};response.resolve({id:1,nickname:'new'});await saving;assert.equal(p.store.user.nickname,'Other')
})
test('confirmed status stays updated when follow-up refresh fails',async()=>{
  let calls=0
  const p=await users({listUsers:async()=>{if(++calls>1)throw Error('offline');return {records:[{id:2,status:1}],total:1}}})
  await p.hooks.show();await p.run('toggle({id:2,status:1})')
  assert.equal(p.get('records.value[0].status'),0);assert.equal(p.get('listError.value'),true)
})
