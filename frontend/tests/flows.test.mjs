import { test, before, after } from 'node:test'
import assert from 'node:assert/strict'
import { launch, serve, testPage, signIn, user, admin, fixtures } from './browser.mjs'

let browser, app
before(async () => { app = await serve(); browser = await launch() })
after(async () => { await browser?.close(); app?.close() })

async function session(t, width = 1280, overrides = {}) {
  const result = await testPage(browser, width, overrides)
  const { page, errors } = result
  t.after(async () => {
    await page.close()
    assert.deepEqual(errors, [])
  })
  return result
}
const ok = (route, data) => route.fulfill({ json: { code: 200, data } })
const adminAuth = {
  '/auth/login': route => ok(route, { token: 'admin-session', user: admin }),
  '/users/me': route => ok(route, admin)
}
const path = name => `${app.url}#/pages/${name}`
const visible = (page, selector) => page.locator(selector).first().waitFor()
const click = (page, text) => page.getByRole('button', { name: text, exact: true }).first().click()

test('登录、注册表单、受保护链接、普通用户管理页服务端校验和退出清理', async t => {
  const { page, calls } = await session(t, 1280)
  await page.goto(path('admin/users'))
  await visible(page, '.auth-page')
  assert.equal(calls.length, 0)
  await click(page, '立即注册')
  await page.locator('.submit-btn').click()
  assert.equal(await page.locator('.field-error').count(), 3)
  await click(page, '返回登录')
  await page.getByLabel('账号', { exact: true }).fill(user.username)
  const password = page.getByLabel('密码', { exact: true })
  await password.fill('demo-pass')
  await click(page, '显示密码')
  assert.equal(await password.getAttribute('type'), 'text')
  await password.press('Enter')
  await visible(page, '.workbench .task-card')
  const loginCall = calls.find(x => x.path === '/auth/login')
  assert.equal(loginCall.token, undefined)
  assert.ok(calls.filter(x => x.path !== '/auth/login').every(x => x.token === 'Bearer test-session'))
  await page.goto(path('admin/users'))
  await visible(page, '.profile-page')
  assert.ok(calls.some(x => x.path === '/users/me' && x.token === 'Bearer test-session'))
  assert.equal(calls.some(x => x.path.startsWith('/admin/')), false)
  await page.locator('.menu-row').filter({ hasText: '退出登录' }).click()
  await click(page, '退出')
  await visible(page, '.auth-page')
  assert.equal(await page.evaluate(() => Object.keys(localStorage).some(k => k.startsWith('taskflow_'))), false)
})

test('401 清理会话，刷新和后退不可恢复已失效的页面', async t => {
  const { page } = await session(t, 1280, {
    '/tasks': route => route.fulfill({ status: 401, json: { code: 401, message: '登录已失效' } })
  })
  await signIn(page, app.url)
  await click(page, '任务')
  await visible(page, '.auth-page')
  assert.equal(await page.evaluate(() => localStorage.getItem('taskflow_pc_token')), null)
  await page.goBack()
  await page.reload()
  await visible(page, '.auth-page')
})

test('任务搜索、看板、返回保留筛选、未保存确认、日期清除与 PATCH 内容', async t => {
  const { page, calls } = await session(t)
  await signIn(page, app.url)
  await click(page, '任务')
  await visible(page, '.task-list .task-title')
  const search = page.getByLabel('搜索任务')
  await search.fill('读书 & 讨论')
  const pending = page.waitForRequest(r => r.url().includes('keyword='))
  await search.press('Enter')
  assert.equal(new URL((await pending).url()).searchParams.get('keyword'), '读书 & 讨论')
  await click(page, '看板')
  await visible(page, '.board .task-card')
  await page.locator('.board .task-title').filter({ hasText: '整理本周' }).click()
  await click(page, '编辑任务')
  await click(page, '清除计划日期')
  await click(page, '取消')
  await visible(page, '.tf-confirm')
  await page.locator('.tf-confirm .el-button').first().click()
  await visible(page, '.save-button')
  await click(page, '保存任务')
  await visible(page, '.detail-page .task-title')
  assert.deepEqual(calls.find(x => x.method === 'PATCH')?.body, { planDate: null })
  await click(page, '返回')
  await visible(page, '.board .task-card')
  assert.equal(await search.inputValue(), '读书 & 讨论')
})

test('手机日程切换、面板选日、双层弹窗中改期、截止日限制与今字标记', async t => {
  const { page, calls } = await session(t, 390)
  await signIn(page, app.url)
  await page.getByRole('link', { name: '日程' }).click()
  await click(page, '月')
  await visible(page, '.month-calendar')
  await page.locator('.period-label').click()
  const calendar = page.locator('.tf-calendar:visible')
  await calendar.locator('td.available').getByText('26', { exact: true }).click()
  await page.getByText('2026-12-26 的任务').waitFor()
  await click(page, '未安排')
  await click(page, '安排日期')
  await page.locator('.plan-panel .tf-date').click()
  assert.equal(await calendar.locator('td.today .el-date-table-cell').evaluate(el => getComputedStyle(el, '::after').content), '"今"')
  assert.equal(await calendar.locator('td.disabled').getByText('29', { exact: true }).count(), 1)
  await calendar.locator('td.available').getByText('27', { exact: true }).click()
  await click(page, '确认安排')
  await page.locator('.plan-panel').waitFor({ state: 'hidden' })
  assert.deepEqual(calls.find(x => x.method === 'PATCH')?.body, { planDate: '2026-12-27' })
  await click(page, '关闭')
  await page.locator('.unscheduled-panel').waitFor({ state: 'hidden' })
})

test('移动端触底追加、下拉刷新、切换标签后移除旧滚动监听', async t => {
  const { page, calls } = await session(t, 390, {
    '/tasks': (route, { url }) => {
      const page = Number(url.searchParams.get('page'))
      const records = Array.from({ length: page === 1 ? 10 : 2 }, (_, i) => ({ ...fixtures['/tasks/1'], id: (page - 1) * 10 + i + 1 }))
      return ok(route, { records, total: 12 })
    }
  })
  await signIn(page, app.url)
  await page.getByRole('link', { name: '任务' }).click()
  await visible(page, '.task-list .task-card:nth-child(10)')
  await page.evaluate(() => window.scrollTo(0, document.body.scrollHeight))
  await visible(page, '.task-list .task-card:nth-child(12)')
  await page.evaluate(() => window.scrollTo(0, 0))
  const cdp = await page.context().newCDPSession(page)
  const touch = (type, y) => cdp.send('Input.dispatchTouchEvent', { type, touchPoints: y ? [{ x: 145, y }] : [] })
  await touch('touchStart', 310)
  await touch('touchMove', 360)
  await touch('touchMove', 425)
  await visible(page, '.refresh-hint')
  await touch('touchEnd')
  await page.locator('.task-list .task-card:nth-child(12)').waitFor({ state: 'hidden' })
  await page.getByRole('link', { name: '工作台' }).click()
  await visible(page, '.workbench')
  await page.evaluate(() => window.scrollTo(0, document.body.scrollHeight))
  await page.waitForFunction(() => window.scrollY > 0)
  assert.deepEqual(calls.filter(x => x.path === '/tasks').map(x => x.url.searchParams.get('page')), ['1', '2', '1'])
})

test('新建事项复盘、关联任务、保存并回到复盘列表', async t => {
  const { page, calls } = await session(t)
  await signIn(page, app.url)
  await click(page, '复盘')
  await click(page, '新建复盘')
  await page.locator('.action-sheet').getByText('事项复盘').click()
  await page.getByPlaceholder('这次想复盘什么？').fill('阶段小结')
  await page.getByText('不关联任务').click()
  await page.locator('.task-option').first().click()
  await click(page, '保存复盘')
  await visible(page, '.reviews .entries')
  const request = calls.find(x => x.path === '/reviews' && x.method === 'POST')
  assert.equal(request.body.taskId, 1)
  assert.equal(request.body.title, '阶段小结')
  assert.equal(request.body.reviewType, 'TASK')
})

test('管理员校验异常不读取敏感列表，重试校验通过后再加载', async t => {
  let failNext = false
  const { page, calls } = await session(t, 1280, {
    ...adminAuth,
    '/users/me': route => {
      if (failNext) {
        failNext = false
        return route.fulfill({ status: 503, json: { code: 503, message: '暂时无法连接' } })
      }
      return ok(route, admin)
    }
  })
  await signIn(page, app.url, admin)
  failNext = true
  await page.goto(path('admin/users'))
  await visible(page, '.admin-page .empty-action')
  assert.equal(calls.some(x => x.path === '/admin/users'), false)
  await click(page, '重试')
  await visible(page, '.user-card')
  assert.equal(calls.filter(x => x.path === '/admin/users').length, 1)
  await page.locator('.user-name').first().click()
  await visible(page, '.detail-fields')
  await click(page, '关闭')
})

test('管理员登录进入管理总览，展示 5 项 KPI 且无用户端顶栏', async t => {
  const { page, calls } = await session(t, 1280, adminAuth)
  await signIn(page, app.url, admin)
  assert.equal(new URL(page.url()).hash, '#/pages/admin/overview')
  await visible(page, '.overview-page .metric')
  assert.equal(await page.locator('.overview-page .metric').count(), 5)
  for (const [label, value] of [['用户总数', '2'], ['正常用户数', '2'], ['禁用用户数', '0'], ['任务总数', '3'], ['复盘总数', '2']]) {
    const card = page.locator('.overview-page .metric').filter({ hasText: label })
    await card.locator('.metric-value').filter({ hasText: new RegExp(`^${value}$`) }).waitFor()
  }
  assert.equal(await page.locator('.tf-web-header, .user-chip').count(), 0)
  assert.equal(await page.locator('.admin-shell .admin-topbar').count(), 1)
  assert.equal(calls.filter(x => x.path === '/admin/statistics').length, 1)
  assert.equal(calls.some(x => x.path === '/dashboard/summary'), false)
})

test('普通用户访问管理页被拦截且不请求管理接口', async t => {
  const { page, calls } = await session(t, 1280)
  await signIn(page, app.url)
  await page.goto(path('admin/users'))
  await visible(page, '.profile-page')
  assert.ok(calls.some(x => x.path === '/users/me' && x.token === 'Bearer test-session'))
  assert.equal(calls.some(x => x.path.startsWith('/admin/')), false)
  assert.equal(await page.locator('.admin-shell, .users-page').count(), 0)
})

test('管理员用户管理：搜索、查看详情、禁用与启用，且不能禁用自己', async t => {
  let people = [admin, user]
  const { page, calls } = await session(t, 1280, {
    ...adminAuth,
    '/admin/users': (route, { url }) => {
      const keyword = (url.searchParams.get('keyword') || '').toLowerCase()
      const status = url.searchParams.get('status')
      const records = people.filter(item =>
        (!keyword || item.username.toLowerCase().includes(keyword) || (item.nickname || '').toLowerCase().includes(keyword)) &&
        (status === null || String(item.status) === status))
      return ok(route, { records, total: records.length, page: 1, pageSize: 10 })
    },
    [`/admin/users/${admin.id}`]: route => ok(route, people.find(item => item.id === admin.id)),
    [`/admin/users/${user.id}`]: route => ok(route, people.find(item => item.id === user.id)),
    [`/admin/users/${user.id}/status`]: (route, { body }) => {
      people = people.map(item => item.id === user.id ? { ...item, status: body.status } : item)
      return ok(route, people.find(item => item.id === user.id))
    }
  })
  await signIn(page, app.url, admin)
  await page.locator('.sidebar-nav .nav-item').filter({ hasText: '用户管理' }).click()
  await visible(page, '.users-page .user-row')
  assert.equal(await page.locator('.users-page .user-row').count(), 2)
  const selfRow = page.locator('.users-page .user-row').filter({ hasText: '@' + admin.username })
  await selfRow.locator('.self-hint').waitFor()
  assert.equal((await selfRow.locator('.toggle-btn').innerText()).trim(), '当前账号')
  assert.equal(await selfRow.locator('.toggle-btn').isDisabled(), true)

  await page.getByLabel('搜索用户').fill(user.username)
  await click(page, '搜索')
  const row = page.locator('.users-page .user-row').filter({ hasText: '@' + user.username })
  await row.waitFor()
  assert.equal(await page.locator('.users-page .user-row').count(), 1)
  assert.equal(calls.filter(x => x.path === '/admin/users')[1].url.searchParams.get('keyword'), user.username)

  await row.locator('.user-name').click()
  await visible(page, '.detail-fields')
  assert.ok((await page.locator('.detail-card').innerText()).includes('@' + user.username))
  await click(page, '关闭')
  await page.locator('.detail-card').waitFor({ state: 'hidden' })

  await row.locator('.toggle-btn').click()
  await visible(page, '.tf-confirm')
  await click(page, '确定')
  await row.locator('.status-pill').filter({ hasText: '已禁用' }).waitFor()
  await row.locator('.toggle-btn').filter({ hasText: '启用' }).click()
  await visible(page, '.tf-confirm')
  await click(page, '确定')
  await row.locator('.status-pill').filter({ hasText: '正常' }).waitFor()
  assert.deepEqual(calls.filter(x => x.method === 'PATCH').map(x => [x.path, x.body]), [
    [`/admin/users/${user.id}/status`, { status: 0 }],
    [`/admin/users/${user.id}/status`, { status: 1 }]
  ])
})

test('管理员平台统计页加载并刷新实时数据', async t => {
  let statisticsCalls = 0
  const { page, calls } = await session(t, 1280, {
    ...adminAuth,
    '/admin/statistics': route => {
      statisticsCalls += 1
      return ok(route, { ...fixtures['/admin/statistics'], taskTotalCount: statisticsCalls >= 3 ? 7 : 3 })
    }
  })
  await signIn(page, app.url, admin)
  await page.locator('.sidebar-nav .nav-item').filter({ hasText: '平台统计' }).click()
  await visible(page, '.platform-page .metric')
  assert.equal(await page.locator('.platform-page .metric').count(), 5)
  const taskMetric = page.locator('.platform-page .metric').filter({ hasText: '任务总数' })
  await taskMetric.locator('.metric-value').filter({ hasText: /^3$/ }).waitFor()
  assert.equal(calls.filter(x => x.path === '/admin/statistics').length, 2)
  await click(page, '刷新数据')
  await taskMetric.locator('.metric-value').filter({ hasText: /^7$/ }).waitFor()
  assert.equal(calls.filter(x => x.path === '/admin/statistics').length, 3)
})

test('偏好改变后使用新的默认视图，并在切换标签时保持当前选择', async t => {
  const { page, calls } = await session(t, 1280, {
    '/settings': (route, { body }) => ok(route, { ...fixtures['/settings'], ...body })
  })
  await signIn(page, app.url)
  await click(page, '个人中心')
  await click(page, '看板')
  await click(page, '任务')
  await visible(page, '.board .task-card')
  assert.deepEqual(calls.find(x => x.method === 'PATCH').body, { defaultTaskView: 'BOARD' })
  await click(page, '列表')
  await click(page, '日程')
  await visible(page, '.schedule-page')
  await click(page, '任务')
  await visible(page, '.task-list .task-card')
})

test('通知深链只处理一次，返回列表不会再次跳向任务', async t => {
  const { page, calls } = await session(t)
  await signIn(page, app.url)
  await page.locator('.workbench .notice').first().click()
  await visible(page, '.detail-page .task-title')
  await click(page, '返回')
  await visible(page, '.notifications .notice')
  await click(page, '详情')
  await visible(page, '.tf-popup-center .detail-title')
  assert.equal(calls.filter(x => x.path === '/notifications/5').length, 2)
})
