import { chromium } from 'playwright-core'
import { preview } from 'vite'
import { existsSync } from 'node:fs'
import { resolve } from 'node:path'

export async function launch() {
  return chromium.launch(process.env.CHROME_PATH
    ? { executablePath: process.env.CHROME_PATH }
    : { channel: 'chrome' })
}

export async function serve(dir = 'dist', base = '/') {
  if (!existsSync(resolve(dir, 'index.html'))) throw Error(`请先构建 ${dir}`)
  const server = await preview({
    base, configFile: false, build: { outDir: resolve(dir) },
    preview: { host: '127.0.0.1', port: 0 }
  })
  return { url: `http://127.0.0.1:${server.httpServer.address().port}${base}`, close: () => server.httpServer.close() }
}

export const user = { id: 1, username: 'demo_user', nickname: '测试用户', role: 'USER', status: 1, createTime: '2026-09-01 09:00:00' }
export const admin = { id: 9, username: 'demo_admin', nickname: '测试管理员', role: 'ADMIN', status: 1, createTime: '2026-09-01 09:00:00' }
const today = '2026-12-25'
const task = {
  id: 1, title: '整理本周学习计划', description: '检查阅读清单，安排下一次讨论。',
  status: 'IN_PROGRESS', priority: 'HIGH', categoryName: '学习', categoryId: 2,
  planDate: today, deadline: '2026-12-28', reminderDate: null, attentionNotes: '准备课堂笔记', createTime: '2026-12-24 12:30:00'
}
const tasks = [task, { ...task, id: 2, title: '完善课程设计文档', priority: 'MEDIUM', status: 'TODO' },
  { ...task, id: 3, title: '完成数据库练习', priority: 'LOW', status: 'DONE' }]
const notice = { id: 5, type: 'TODAY_TASK', title: '今日任务提醒', content: '今天计划完成：整理本周学习计划', taskId: 1, isRead: false, createTime: '2026-12-25 09:00:00' }
const review = { id: 3, reviewDate: '2026-12-24', title: '读书会总结', reviewType: 'TASK', taskId: 1, taskTitle: task.title,
  summary: '记录讨论中遇到的问题。', achievements: '梳理了阅读清单。', lessons: '按主题安排讨论。', createTime: task.createTime, updateTime: task.createTime }
const reviews = [review, { ...review, id: 4, title: '', reviewType: 'DAILY', taskId: null, taskTitle: '' }]
const rows = records => ({ records, total: records.length, page: 1, pageSize: 10 })
const trend = [3, 2, 4, 1, 0, 3, 1].map((completedCount, i) => ({ period: `2026-12-${19 + i}`, completedCount }))
export const fixtures = {
  '/auth/login': { token: 'test-session', user }, '/auth/logout': null, '/auth/register': { id: 1 },
  '/users/me': user, '/users/me/password': null,
  '/settings': { defaultTaskView: 'LIST', reminderEnabled: true, todayReminderEnabled: true, overdueReminderEnabled: true, dueSoonReminderEnabled: false },
  '/dashboard/summary': { todayTodoCount: 2, todayDoneCount: 1, overdueCount: 0, todayCompletionRate: 33.3, todayTasks: tasks, upcomingTasks: [task], todayReview: { exists: false }, latestNotifications: [notice], unreadNotificationCount: 1 },
  '/tasks': rows(tasks), '/tasks/1': task, '/tasks/1/reviews': [review], '/tasks/1/status-logs': [{ id: 1, fromStatus: 'TODO', toStatus: 'IN_PROGRESS', createTime: task.createTime }],
  '/tasks/board': { TODO: [tasks[1]], IN_PROGRESS: [task], DONE: [tasks[2]], counts: { TODO: 1, IN_PROGRESS: 1, DONE: 1 } },
  '/categories': [{ id: 2, name: '学习', color: '#038DEC', sortOrder: 1, taskCount: 3 }],
  '/notifications': rows([notice]), '/notifications/5': notice, '/notifications/5/read': null, '/notifications/unread-count': { count: 1 },
  '/schedule/day': { tasks, total: 3, completed: 1 }, '/schedule/week': [], '/schedule/month': [{ date: today, total: 3, completed: 1 }],
  '/schedule/unscheduled': rows([{ ...task, planDate: null }]), '/tasks/1/plan-date': task,
  '/reviews': rows(reviews), '/reviews/3': review, '/reviews/daily': null, '/reviews/daily/related-tasks': { planned: tasks },
  '/statistics/overview': { totalCount: 3, doneCount: 1, todoCount: 1, inProgressCount: 1, overdueCount: 0, completionRate: 33.3 },
  '/statistics/task-trend': trend,
  '/statistics/priority-distribution': ['URGENT', 'HIGH', 'MEDIUM', 'LOW'].map((priority, i) => ({ priority, count: i ? 1 : 0 })),
  '/statistics/reviews': { totalCount: 2, dailyCount: 1, taskCount: 1, recentReviews: reviews, dateDistribution: trend.map(({ period }, i) => ({ date: period, count: Number(i === 5) })) },
  '/admin/users': rows([admin, user]), [`/admin/users/${admin.id}`]: admin, [`/admin/users/${user.id}`]: user,
  '/admin/statistics': { userTotal: 2, userEnabledCount: 2, userDisabledCount: 0, taskTotalCount: 3, reviewTotalCount: 2 }
}

export async function testPage(browser, width, overrides = {}) {
  const page = await browser.newPage({ viewport: { width, height: width === 390 ? 844 : 900 }, hasTouch: width === 390, reducedMotion: 'reduce', timezoneId: 'Asia/Shanghai' })
  page.setDefaultTimeout(12000)
  page.setDefaultNavigationTimeout(30000)
  await page.clock.setFixedTime(new Date(`${today}T10:00:00+08:00`))
  const errors = [], calls = []
  page.on('pageerror', error => errors.push(error.message))
  page.on('console', msg => { if (msg.type() === 'error' && !msg.text().includes('Failed to load resource')) errors.push(msg.text()) })
  // Keep the comparison offline, including the original H5 runtime's optional CDN preload.
  await page.route('**/*', route => {
    const { hostname } = new URL(route.request().url())
    if (hostname === '127.0.0.1' || hostname === 'localhost') return route.continue()
    return route.fulfill({ status: 204 })
  })
  await page.route(url => url.pathname.startsWith('/api/'), async route => {
    const request = route.request(), url = new URL(request.url()), path = url.pathname.slice(4)
    const headers = { 'Access-Control-Allow-Origin': '*', 'Access-Control-Allow-Headers': '*', 'Access-Control-Allow-Methods': '*' }
    if (request.method() === 'OPTIONS') return route.fulfill({ status: 204, headers })
    calls.push({ path, url, method: request.method(), token: request.headers().authorization, body: request.postDataJSON() })
    if (path in overrides) return overrides[path](route, calls.at(-1))
    if (!(path in fixtures)) errors.push(`未模拟接口 ${path}`)
    return route.fulfill({ headers, json: { code: 200, data: fixtures[path] } })
  })
  return { page, calls, errors }
}

export async function signIn(page, url, account = user) {
  await page.goto(url)
  const inputs = page.locator('.auth-page input')
  await inputs.first().fill(account.username)
  await inputs.last().fill('demo-pass')
  await page.locator('.submit-btn').click()
  await page.locator(account.role === 'ADMIN' ? '.overview-page .metric' : '.workbench .metric').first().waitFor()
}
