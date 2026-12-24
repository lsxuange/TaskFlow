import test from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import vm from 'node:vm'
import { ref, reactive, computed } from 'vue'

const defer = () => { let resolve, reject; const promise = new Promise((yes, no) => { resolve = yes; reject = no }); return { promise, resolve, reject } }
const defaults = () => ({ reminderEnabled: true, todayReminderEnabled: true, dueSoonReminderEnabled: true, overdueReminderEnabled: true, defaultTaskView: 'LIST' })
const tick = async () => { for (let i = 0; i < 8; i++) await Promise.resolve() }
async function store(overrides = {}) {
  const source = (await readFile(new URL('../store/settings.js', import.meta.url), 'utf8')).replace(/^import .*$/gm, '').replace(/^export /gm, '')
  const storage = new Map([['user', { id: 1 }]]), listeners = {}, timers = new Map(), toasts = []
  let token = 'token-1', timerId = 0
  const context = vm.createContext({ ref, defineStore: (_, setup) => setup, USER_KEY: 'user', getToken: () => token,
    setTimeout: fn => { timers.set(++timerId, fn); return timerId }, clearTimeout: id => timers.delete(id),
    uni: { getStorageSync: key => storage.get(key), setStorageSync: (key, value) => storage.set(key, JSON.parse(JSON.stringify(value))), $on: (name, fn) => { listeners[name] = fn }, showToast: value => toasts.push(value) },
    getSettings: async () => defaults(), patchSettings: async data => ({ ...defaults(), ...data }), ...overrides })
  vm.runInContext(source, context)
  const settings = vm.runInContext('useSettingsStore()', context)
  return { settings, storage, listeners, toasts, context, setToken: next => { token = next }, runTimers: async () => { const callbacks = [...timers.values()]; timers.clear(); callbacks.forEach(fn => fn()); await tick() }, timers }
}
test('settings debounce merges changes and serializes saves without losing newer edits', async () => {
  const first = defer(), second = defer(), requests = []
  const p = await store({ patchSettings: data => { requests.push(data); return requests.length === 1 ? first.promise : second.promise } })
  const s = p.settings; await s.load()
  s.change('todayReminderEnabled', false); s.change('defaultTaskView', 'BOARD')
  assert.equal(p.timers.size, 1); await p.runTimers(); assert.equal(requests.length, 1)
  assert.equal(requests[0].todayReminderEnabled, false); assert.equal(requests[0].defaultTaskView, 'BOARD')
  s.change('reminderEnabled', false); await p.runTimers(); assert.equal(requests.length, 1)
  first.resolve({ ...defaults(), todayReminderEnabled: false, defaultTaskView: 'BOARD' }); await tick()
  assert.equal(requests.length, 2); assert.equal(s.value.value.reminderEnabled, false)
  second.resolve({ ...defaults(), todayReminderEnabled: false, defaultTaskView: 'BOARD', reminderEnabled: false }); await tick()
  assert.equal(s.saving.value, false); assert.equal(s.confirmed.value.reminderEnabled, false)
  assert.equal(p.storage.get('taskflow_settings').value.defaultTaskView, 'BOARD')
})
test('failed save rolls back to confirmed values, clears pending work, and never loops retries', async () => {
  const save = defer(); let requests = 0
  const p = await store({ patchSettings: () => { requests++; return save.promise } }); const s = p.settings; await s.load()
  s.change('reminderEnabled', false); await p.runTimers(); s.change('defaultTaskView', 'BOARD')
  save.reject(new Error('offline')); await tick(); await p.runTimers()
  assert.equal(s.value.value.reminderEnabled, true); assert.equal(s.value.value.defaultTaskView, 'LIST'); assert.equal(s.error.value, 'offline'); assert.equal(requests, 1)
})
test('failed settings load disables editing and falls back only to the same account cache', async () => {
  let offline = true
  const p = await store({ getSettings: async () => { if (offline) throw Error('offline'); return defaults() } })
  p.storage.set('taskflow_settings', { owner: 1, value: { ...defaults(), defaultTaskView: 'BOARD' } })
  const s = p.settings; assert.equal(await s.load(), false); assert.equal(s.confirmed.value.defaultTaskView, 'BOARD')
  s.change('reminderEnabled', false); assert.equal(s.value.value.reminderEnabled, true)
  offline = false; assert.equal(await s.load(true), true); assert.equal(s.confirmed.value.defaultTaskView, 'LIST')
  p.setToken('token-2'); p.storage.set('user', { id: 2 }); offline = true
  await s.load(); assert.equal(s.confirmed.value.defaultTaskView, 'LIST')
})
test('old account load and save responses cannot update the new account or its cache', async () => {
  const oldLoad = defer(), oldSave = defer(); let calls = 0
  const p = await store({ getSettings: () => ++calls === 1 ? oldLoad.promise : Promise.resolve(defaults()), patchSettings: () => oldSave.promise })
  const s = p.settings, loading = s.load()
  p.setToken('token-2'); p.storage.set('user', { id: 2 }); p.listeners['taskflow:login-changed']()
  await s.load(); oldLoad.resolve({ ...defaults(), defaultTaskView: 'BOARD' }); await loading
  assert.equal(s.confirmed.value.defaultTaskView, 'LIST'); assert.equal(p.storage.get('taskflow_settings').owner, 2)
  s.change('defaultTaskView', 'BOARD'); await p.runTimers()
  p.setToken('token-3'); p.storage.set('user', { id: 3 }); p.listeners['taskflow:login-changed'](); await s.load()
  oldSave.resolve({ ...defaults(), defaultTaskView: 'BOARD' }); await tick()
  assert.equal(s.confirmed.value.defaultTaskView, 'LIST'); assert.equal(p.storage.get('taskflow_settings').owner, 3); assert.equal(p.toasts.length, 0)
})
test('auth reset cancels debounce and clears in-memory preferences', async () => {
  let calls = 0; const p = await store({ patchSettings: async () => { calls++; return defaults() } }); const s = p.settings
  await s.load(); s.change('defaultTaskView', 'BOARD'); p.setToken(''); p.listeners['taskflow:auth-cleared'](); await p.runTimers()
  assert.equal(calls, 0); assert.equal(s.loaded.value, false); assert.equal(s.value.value.defaultTaskView, 'LIST')
})
test('relogin reloads the persisted default even after local settings cache is cleared', async () => {
  const p = await store({ getSettings: async () => ({ ...defaults(), defaultTaskView: 'BOARD' }) }); const s = p.settings
  await s.load(); s.change('defaultTaskView', 'LIST')
  p.setToken(''); p.storage.delete('taskflow_settings'); p.listeners['taskflow:settings-reset']()
  p.setToken('new-login-same-user'); p.listeners['taskflow:login-changed'](); await s.load()
  assert.equal(s.confirmed.value.defaultTaskView, 'BOARD'); assert.equal(s.value.value.defaultTaskView, 'BOARD')
})
test('entering task page during debounce waits for confirmed preferences instead of using the old default', async () => {
  const save = defer(); const p = await store({ patchSettings: () => save.promise }); const s = p.settings
  await s.load(); s.change('defaultTaskView', 'BOARD')
  let completed = false; const entering = s.load().then(value => { completed = true; return value })
  await tick(); assert.equal(completed, false); await p.runTimers(); assert.equal(completed, false)
  save.resolve({ ...defaults(), defaultTaskView: 'BOARD' }); assert.equal(await entering, true)
  assert.equal(s.confirmed.value.defaultTaskView, 'BOARD')
})
test('stale protected 401 and network failure cannot clear the new login or display obsolete errors', async () => {
  const source = (await readFile(new URL('../utils/request.js', import.meta.url), 'utf8')).replace('import.meta.env.VITE_API_BASE_URL', "''").replace(/^export default /gm, '').replace(/^export /gm, '')
  const storage = new Map([['taskflow_token', 'old'], ['taskflow_user', { id: 1 }], ['taskflow_settings', { owner: 1 }]])
  const requests = [], toasts = [], events = []
  const context = vm.createContext({ setTimeout, uni: { getStorageSync: k => storage.get(k), removeStorageSync: k => storage.delete(k), request: r => requests.push(r), showToast: x => toasts.push(x), $emit: e => events.push(e), reLaunch: () => { throw Error('stale redirect') } } })
  vm.runInContext(source, context)
  const first = vm.runInContext("request({url:'/settings'})", context), firstResult = assert.rejects(first, error => error.staleSession === true)
  const second = vm.runInContext("request({url:'/settings'})", context), secondResult = assert.rejects(second, error => error.staleSession === true)
  storage.set('taskflow_token', 'new'); storage.set('taskflow_user', { id: 2 }); storage.set('taskflow_settings', { owner: 2 })
  requests[0].success({ statusCode: 401, data: { code: 401 } }); requests[1].fail({})
  await Promise.all([firstResult, secondResult]); assert.equal(storage.get('taskflow_token'), 'new'); assert.equal(toasts.length, 0); assert.equal(events.length, 0)
  vm.runInContext('clearAuthStorage()', context); assert.equal(storage.size, 0)
})

async function page(path, overrides = {}) {
  const source = await readFile(new URL(`../pages/${path}.vue`, import.meta.url), 'utf8')
  const script = source.match(/<script setup>([\s\S]*?)<\/script>/)[1].replace(/^import .*$/gm, '')
  const hooks = {}, navigations = [], settings = { confirmed: defaults(), defaultVersion: 0, load: async () => true }
  const context = vm.createContext({ ref, reactive, computed, console, getToken: () => 'token',
    onShow: fn => { hooks.show = fn }, onPullDownRefresh: fn => { hooks.refresh = fn }, onReachBottom: () => {},
    uni: { navigateTo: value => navigations.push(value.url), reLaunch: () => {}, stopPullDownRefresh: () => {} },
    getOverview: async () => ({ totalCount: 0 }), getTaskTrend: async () => [], getPriorityDistribution: async () => [], getReviewStatistics: async () => ({ totalCount: 0 }), priorityLabel: x => x,
    useSettingsStore: () => settings, listTasks: async () => ({ records: [], total: 0 }), getTaskBoard: async () => ({ counts: {} }), listCategories: async () => [],
    statuses: [], priorities: [], ...overrides })
  vm.runInContext(script, context)
  return { hooks, navigations, settings, run: code => vm.runInContext(code, context) }
}
test('trend dimension races discard old responses and section failures remain independent', async () => {
  const old = defer(), latest = defer()
  const p = await page('statistics/index', { getTaskTrend: dim => dim === 'day' ? old.promise : latest.promise, getOverview: async () => { throw Error('overview offline') } })
  const first = p.run('loadTrend()'); p.run("dimension.value='week'"); const second = p.run('loadTrend()')
  latest.resolve([{ period: '2021-W01', completedCount: 2 }]); await second; old.resolve([{ period: 'old', completedCount: 9 }]); await first
  assert.equal(p.run('trend.value[0].completedCount'), 2)
  await p.run('loadOverview()'); await p.run('loadReviews()')
  assert.equal(p.run('errors.overview'), 'overview offline'); assert.equal(p.run('reviews.value.totalCount'), 0); assert.equal(p.run('busy.trend'), false)
  p.run('openReview(7)'); assert.equal(p.navigations[0], '/pages/review/detail?id=7')
})
test('statistics retry clears its section error and pull refresh completes all sections', async () => {
  let fail = true, calls = 0
  const p = await page('statistics/index', { getPriorityDistribution: async () => { calls++; if (fail) throw Error('offline'); return [{ priority: 'LOW', count: 2 }] } })
  await p.run('loadPriorities()'); assert.equal(p.run('errors.priorities'), 'offline')
  fail = false; await p.run('loadPriorities()'); assert.equal(p.run('errors.priorities'), ''); assert.equal(p.run('priorityMax.value'), 2)
  await p.hooks.refresh(); assert.equal(calls, 3)
})
test('task default applies initially and after preference change while preserving temporary page switches', async () => {
  const p = await page('task/list'); p.settings.confirmed.defaultTaskView = 'BOARD'
  await p.run('loadDefaultView()'); assert.equal(p.run('view.value'), 'BOARD')
  p.run("setView('LIST')"); await p.run('loadDefaultView()'); assert.equal(p.run('view.value'), 'LIST')
  p.settings.defaultVersion++; await p.run('loadDefaultView()'); assert.equal(p.run('view.value'), 'BOARD')
  assert.equal(p.settings.confirmed.defaultTaskView, 'BOARD')
})
