// The five metrics returned by GET /api/admin/statistics.
export const platformMetrics = [
  { key: 'userTotal', label: '用户总数', icon: 'staff', tone: 'blue', color: '#038dec', desc: '平台累计注册账号', wide: true },
  { key: 'userEnabledCount', label: '正常用户数', icon: 'person', tone: 'green', color: '#00a870', desc: '当前可正常登录的账号' },
  { key: 'userDisabledCount', label: '禁用用户数', icon: 'locked', tone: 'red', color: '#f53f3f', desc: '已被禁用的账号' },
  { key: 'taskTotalCount', label: '任务总数', icon: 'list', tone: 'blue', color: '#038dec', desc: '全平台任务记录' },
  { key: 'reviewTotalCount', label: '复盘总数', icon: 'compose', tone: 'amber', color: '#d97706', desc: '全平台复盘记录' }
]
