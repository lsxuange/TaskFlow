// Explicit opt-in only. Both local clients must point at the same disposable backend.
import assert from 'node:assert/strict'
import { randomBytes } from 'node:crypto'
import { mkdir, writeFile } from 'node:fs/promises'
import { launch } from './browser.mjs'

if (process.env.TF_LIVE_DB !== 'disposable') {
  throw Error('请先确认两个本地客户端连接的是同一套独立测试库，再设置 TF_LIVE_DB=disposable。测试会注册临时账号并写入数据。')
}
const pcUrl = 'http://127.0.0.1:5173/'
const mobileUrl = 'http://127.0.0.1:5174/'
const username = `cross_${randomBytes(5).toString('hex')}`
const password = randomBytes(8).toString('hex')
const title = '整理跨端联调清单'
const reviewTitle = '移动端完成，桌面端复盘'
const out = 'visual-results/live'
const errors = [], results = [], requests = []
const browser = await launch()
await mkdir(out, { recursive: true })

async function client(name, url, width) {
  const page = await browser.newPage({ viewport: { width, height: width === 390 ? 844 : 900 }, hasTouch: width === 390, timezoneId: 'Asia/Shanghai' })
  page.setDefaultTimeout(10000)
  // Never send test credentials outside the local setup. Do not mock any API response.
  await page.route('**/*', route => {
    const origin = new URL(route.request().url()).origin
    if ([new URL(url).origin, 'http://localhost:18080', 'http://127.0.0.1:18080'].includes(origin)) return route.continue()
    return route.abort()
  })
  page.on('pageerror', e => errors.push(`${name}: ${e.message}`))
  page.on('response', res => {
    const path = new URL(res.url()).pathname
    if (!path.startsWith('/api/') || res.request().method() === 'OPTIONS') return
    requests.push({ client: name, method: res.request().method(), path, status: res.status() })
  })
  await page.goto(url)
  return page
}
function passed(message) {
  console.log('PASS', message)
  results.push(message)
}
async function action(page, method, path, perform, status = 200) {
  const matching = page.waitForResponse(r => new URL(r.url()).pathname === '/api' + path && r.request().method() === method)
  const [response] = await Promise.all([matching, perform()])
  const body = await response.json()
  assert.equal(response.status(), status, `${method} ${path}: HTTP ${response.status()} ${body.message}`)
  assert.equal(body.code, status, `${method} ${path}: code ${body.code} ${body.message}`)
  return body.data
}
const text = (page, value) => page.getByText(value, { exact: true }).filter({ visible: true }).first()
const click = (page, value) => text(page, value).click()
const tab = (page, value) => page.locator('.nav-link:visible, .uni-tabbar__item:visible').filter({ hasText: value }).first().click()
const snap = (page, name) => page.screenshot({ path: `${out}/${name}.png`, fullPage: true, animations: 'disabled' })
async function login(page, name, pass) {
  const fields = page.locator('.auth-page input:visible')
  await fields.first().fill(name)
  await fields.last().fill(pass)
  const value = await action(page, 'POST', '/auth/login', () => page.locator('.submit-btn:visible').click())
  assert.equal(value.user.username, name)
  await page.locator(`${value.user.role === 'ADMIN' ? '.overview-page' : '.workbench'}:visible .metric`).first().waitFor()
  return value.user
}
async function confirm(page, option, method, path) {
  await click(page, option)
  return action(page, method, path, () => click(page, '确定'))
}

let pc, h5, admin
try {
  pc = await client('Vue', pcUrl, 1280)
  h5 = await client('Uniapp', mobileUrl, 390)
  await click(pc, '立即注册')
  const fields = pc.locator('.auth-page input')
  for (const [i, value] of [username, '联调账号', password, password].entries()) await fields.nth(i).fill(value)
  const registered = await action(pc, 'POST', '/auth/register', () => pc.locator('.submit-btn').click())
  await text(pc, '欢迎回来').waitFor()
  for (const page of [pc, h5]) {
    const user = await login(page, username, password)
    assert.equal(user.id, registered.id)
    assert.equal(user.role, 'USER')
  }
  passed('PC 注册，两个独立浏览器会话登录同一个普通用户')

  await pc.locator('.user-chip').click()
  await click(pc, '分类管理')
  await pc.locator('.category-input').first().fill('联调分类')
  const category = await action(pc, 'POST', '/categories', () => click(pc, '添加分类'))
  await text(pc, category.name).waitFor()
  await click(pc, '关闭')
  await tab(pc, '日程')
  await pc.locator('.day-agenda .empty-title').waitFor()
  const today = (await pc.locator('.period-label').innerText()).trim()
  await click(pc, '新建任务')
  await pc.locator('.text-input').fill(title)
  await pc.locator('.text-area').first().fill('在另一端完成，保留任务描述')
  await pc.locator('.category-select select').selectOption({ label: category.name })
  const created = await action(pc, 'POST', '/tasks', () => click(pc, '保存任务'))
  assert.equal(created.planDate, today)
  assert.equal(created.categoryId, category.id)
  const taskPath = `/tasks/${created.id}`
  await pc.locator('.day-agenda .task-title').filter({ hasText: title }).waitFor()
  await tab(h5, '日程')
  await h5.locator('.day-agenda:visible .task-title').filter({ hasText: title }).waitFor()
  await h5.locator('.day-agenda:visible .task-meta').filter({ hasText: category.name }).waitFor()
  await snap(h5, '01-h5-schedule')
  passed('PC 创建分类和今日任务，移动日程读取同一任务、分类及日期')

  await h5.locator('.day-agenda:visible .task-title').filter({ hasText: title }).click()
  await h5.locator('.detail-page:visible .status-actions').waitFor()
  const running = await confirm(h5, '进行中', 'PATCH', `${taskPath}/status`)
  assert.equal(running.status, 'IN_PROGRESS')
  await h5.locator('.detail-page:visible .status-actions .selected').filter({ hasText: '进行中' }).waitFor()
  const done = await confirm(h5, '已完成', 'PATCH', `${taskPath}/status`)
  assert.equal(done.status, 'DONE')
  assert.ok(done.completeTime)
  await tab(pc, '任务')
  const taskCard = pc.locator('.task-card').filter({ hasText: title })
  await taskCard.locator('.task-tag.DONE').waitFor()
  await taskCard.locator('.task-title').click()
  await pc.locator('.detail-page .history').nth(2).waitFor()
  assert.equal(await pc.locator('.history').count(), 3)
  await snap(pc, '02-pc-history')
  passed('移动端开始、完成任务，PC 读取完成时间和三条状态记录')

  await click(pc, '写事项复盘')
  await pc.getByPlaceholder('这次想复盘什么？').fill(reviewTitle)
  await pc.getByPlaceholder('记录经验总结').fill('跨端操作以数据库记录为准')
  const review = await action(pc, 'POST', '/reviews', () => click(pc, '保存复盘'))
  assert.equal(review.taskId, created.id)
  await text(pc, reviewTitle).waitFor()
  await h5.locator('.detail-page:visible .tf-heading .tf-link').click()
  await tab(h5, '复盘')
  await h5.locator('.entries:visible .card-title').filter({ hasText: reviewTitle }).click()
  await text(h5, '跨端操作以数据库记录为准').waitFor()
  await click(h5, '编辑复盘')
  await h5.locator('.editor:visible textarea:visible').nth(5).fill('移动端已补充')
  const patched = await action(h5, 'PATCH', `/reviews/${review.id}`, () => click(h5, '保存复盘'))
  assert.equal(patched.lessons, '移动端已补充')
  await text(h5, '移动端已补充').waitFor()
  await pc.locator('.review-item .tf-link').click()
  await text(pc, '移动端已补充').waitFor()
  passed('PC 写关联事项复盘，移动端编辑，PC 读取修改结果')

  await pc.locator('.notification-action').click()
  await pc.locator('.notice').filter({ hasText: '任务已完成' }).waitFor()
  await action(pc, 'PUT', '/notifications/read-all', () => click(pc, '全部已读'))
  await text(pc, '0 条未读').waitFor()
  await h5.locator('.detail:visible .tf-heading .tf-link').click()
  await tab(h5, '工作台')
  await h5.locator('.workbench:visible .mobile-bell').click()
  await text(h5, '0 条未读').waitFor()
  await h5.locator('.notifications:visible .notice').filter({ hasText: '任务已完成' }).waitFor()
  passed('PC 全部已读，移动端通知列表同步且未读数归零')

  await tab(pc, '复盘')
  await pc.locator('.today .tf-link').click()
  await pc.getByPlaceholder('记录今日收获').fill('日程与复盘联调完成')
  const daily = await action(pc, 'POST', '/reviews', () => click(pc, '保存复盘'))
  assert.equal(daily.reviewDate, today)
  await pc.locator('.reviews .today').filter({ hasText: '日程与复盘联调完成' }).waitFor()
  await tab(pc, '统计')
  await pc.locator('.review-row').nth(1).waitFor()
  await text(pc, '100%').waitFor()
  assert.equal(await pc.locator('.review-row').count(), 2)
  await snap(pc, '03-pc-statistics')
  passed('每日复盘与事项复盘共两篇，真实完成率 100%')

  await pc.locator('.user-chip').click()
  await click(pc, '修改昵称')
  await pc.locator('.nickname-input').fill('联调通过')
  await action(pc, 'PATCH', '/users/me', () => click(pc, '保存'))
  await action(pc, 'PATCH', '/settings', () => click(pc, '看板'))
  await h5.reload()
  await h5.locator('.workbench:visible .metric').first().waitFor()
  await tab(h5, '我的')
  await h5.locator('.hero-card:visible .nickname').filter({ hasText: '联调通过' }).waitFor()
  await h5.locator('.settings-view:visible .is-active').filter({ hasText: '看板' }).waitFor()
  await tab(h5, '任务')
  await h5.locator('.board:visible .task-tag.DONE').waitFor()
  await h5.locator('.board:visible .task-title').filter({ hasText: title }).click()
  await click(h5, '编辑任务')
  const newTitle = '移动端已修改标题'
  await h5.locator('.edit-page:visible input:visible').first().fill(newTitle)
  const edited = await action(h5, 'PATCH', taskPath, () => click(h5, '保存任务'))
  assert.equal(edited.description, created.description)
  assert.equal(edited.title, newTitle)
  await tab(pc, '工作台')
  await pc.locator('.tasks .task-title').filter({ hasText: newTitle }).waitFor()
  await pc.locator('.review-copy').filter({ hasText: '日程与复盘联调完成' }).waitFor()
  passed('昵称、默认看板和任务标题跨端同步，PATCH 不覆盖未修改描述')

  if (process.env.TF_TEST_ADMIN && process.env.TF_TEST_ADMIN_PASSWORD) {
    admin = await client('Admin', pcUrl, 1280)
    const operator = await login(admin, process.env.TF_TEST_ADMIN, process.env.TF_TEST_ADMIN_PASSWORD)
    assert.equal(operator.role, 'ADMIN')
    await admin.locator('.overview-page .metric').nth(4).waitFor()
    assert.equal(await admin.locator('.overview-page .metric').count(), 5)
    assert.equal(await admin.locator('.tf-web-header').count(), 0)
    await admin.locator('.sidebar-nav .nav-item').filter({ hasText: '平台统计' }).click()
    await admin.locator('.platform-page .metric').nth(4).waitFor()
    await action(admin, 'GET', '/admin/statistics', () => click(admin, '刷新数据'))
    await admin.locator('.sidebar-nav .nav-item').filter({ hasText: '用户管理' }).click()
    await admin.locator('.users-page .user-row').first().waitFor()
    await admin.getByLabel('搜索用户').fill(username)
    await action(admin, 'GET', '/admin/users', () => click(admin, '搜索'))
    const row = admin.locator('.users-page .user-row').filter({ hasText: '@' + username })
    await row.waitFor()
    await row.locator('.user-name').click()
    await admin.locator('.detail-fields').getByText(String(registered.id), { exact: true }).waitFor()
    await click(admin, '关闭')
    const toggle = async label => {
      await row.locator('.user-footer .tf-link').filter({ hasText: label }).click()
      return action(admin, 'PATCH', `/admin/users/${registered.id}/status`, () => click(admin, '确定'))
    }
    assert.equal((await toggle('禁用')).status, 0)
    try {
      await tab(pc, '任务')
      await pc.locator('.auth-page').waitFor()
      await h5.reload()
      await h5.locator('.auth-page:visible').waitFor()
      for (const p of [pc, h5]) assert.equal(await p.evaluate(() => localStorage.getItem('taskflow_token')), null)
      for (const name of ['Vue', 'Uniapp']) assert.ok(requests.some(r => r.client === name && r.status === 401))
    } finally {
      assert.equal((await toggle('启用')).status, 1)
    }
    await admin.locator('.topbar-back').click()
    await admin.locator('.workbench:visible .metric').first().waitFor()
    await login(pc, username, password)
    await login(h5, username, password)
    passed('管理员仅禁用本次新建用户，双端实际 401 并清理会话，恢复后双端重新登录')
  }
  assert.deepEqual(errors, [])
  assert.deepEqual(requests.filter(r => r.status !== 200 && r.status !== 401), [])
  console.log('Live requests:', requests.length, 'Browser errors:', errors.length)
  await writeFile(`${out}/result.json`, JSON.stringify({ results, requests, errors }, null, 2))
} catch (error) {
  console.error('Latest requests:', requests.slice(-8), errors)
  for (const [name, page] of Object.entries({ pc, h5, admin })) {
    if (!page || page.isClosed()) continue
    console.log(name, page.url(), (await page.locator('body').innerText()).slice(-320))
  }
  throw error
} finally {
  await browser.close()
}
