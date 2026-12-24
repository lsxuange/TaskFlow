import { getProfile } from '../api/user'
import { useUserStore } from '../store/user'

// Validate the current server role rather than trusting a cached role.
export async function checkAdmin() {
  const store = useUserStore()
  if (!store.token) {
    uni.reLaunch({ url: '/pages/login/index' })
    return false
  }
  const token = store.token
  const profile = await getProfile()
  if (token !== store.token) return false
  store.setUser(profile)
  if (profile.role !== 'ADMIN') {
    uni.showToast({ title: '无权访问管理员页面', icon: 'none' })
    uni.switchTab({ url: '/pages/user/index' })
    return false
  }
  return true
}
