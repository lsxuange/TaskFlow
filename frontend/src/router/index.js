import { createRouter, createWebHashHistory } from 'vue-router'
import { ElMessageBox } from 'element-plus'
import { useUserStore } from '../store/user'
import { checkAdmin } from '../utils/admin'
import { finishChoice, toast } from '../utils/ui'

const login = '/pages/login/index'
const home = '/pages/workbench/index'
const adminOverview = '/pages/admin/overview'
const entryFor = user => (user.isAdmin ? adminOverview : home)
const routes = [
  { path: '/', redirect: () => entryFor(useUserStore()) },
  { path: login, component: () => import('../pages/login/index.vue'), meta: { title: '登录' } },
  { path: home, component: () => import('../pages/workbench/index.vue'), meta: { title: '工作台', tab: 'workbench' } },
  { path: '/pages/task/list', component: () => import('../pages/task/list.vue'), meta: { title: '任务', tab: 'task' } },
  { path: '/pages/demand-pool/index', component: () => import('../pages/demand-pool/index.vue'), meta: { title: '需求池' } },
  { path: '/pages/task/detail', component: () => import('../pages/task/detail.vue'), meta: { title: '任务详情' } },
  { path: '/pages/task/edit', component: () => import('../pages/task/edit.vue'), meta: { title: '编辑任务' } },
  { path: '/pages/schedule/index', component: () => import('../pages/schedule/index.vue'), meta: { title: '日程', tab: 'schedule' } },
  { path: '/pages/notification/list', component: () => import('../pages/notification/list.vue'), meta: { title: '通知中心', consumeQuery: true } },
  { path: '/pages/review/list', component: () => import('../pages/review/list.vue'), meta: { title: '复盘', tab: 'review' } },
  { path: '/pages/review/edit', component: () => import('../pages/review/edit.vue'), meta: { title: '写复盘' } },
  { path: '/pages/review/detail', component: () => import('../pages/review/detail.vue'), meta: { title: '复盘详情' } },
  { path: '/pages/statistics/index', component: () => import('../pages/statistics/index.vue'), meta: { title: '数据统计' } },
  { path: '/pages/user/index', component: () => import('../pages/user/index.vue'), meta: { title: '我的', tab: 'user' } },
  {
    path: '/pages/admin',
    component: () => import('../components/AdminLayout.vue'),
    meta: { admin: true },
    redirect: adminOverview,
    children: [
      { path: 'overview', component: () => import('../pages/admin/overview.vue'), meta: { title: '管理总览', admin: true } },
      { path: 'users', component: () => import('../pages/admin/users.vue'), meta: { title: '用户管理', admin: true } },
      { path: 'statistics', component: () => import('../pages/admin/statistics.vue'), meta: { title: '平台统计', admin: true } }
    ]
  },
  { path: '/:pathMatch(.*)*', redirect: home }
]
export const tabs = routes.filter(route => route.meta?.tab)
const router = createRouter({
  history: createWebHashHistory(), routes,
  scrollBehavior: (to, from, saved) => saved || { top: 0 }
})

router.beforeEach(async to => {
  const user = useUserStore()
  if (!user.isLoggedIn) return to.path === login || login
  if (to.path === login) return entryFor(user)
  if (to.meta.admin) {
    try {
      if (!await checkAdmin()) {
        if (!user.isLoggedIn) return login
        toast('无权访问管理员页面')
        return '/pages/user/index'
      }
    } catch (error) {
      if (!user.isLoggedIn) return login
      if (error.staleSession) return false
      // Only show the retry state; never fetch admin data on a failed check.
      to.meta.guardError = true
    }
  }
})
router.afterEach((to, from, failure) => {
  if (failure) return
  finishChoice(null)
  ElMessageBox.close()
  document.title = `${to.meta.title} · TaskFlow`
})
export default router
