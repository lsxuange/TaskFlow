import { defineStore } from 'pinia'
import { TOKEN_KEY, USER_KEY } from '../utils/request'

function readStoredUser() {
  const cached = uni.getStorageSync(USER_KEY)
  return cached && typeof cached === 'object' ? cached : null
}

export const useUserStore = defineStore('user', {
  state: () => ({
    token: uni.getStorageSync(TOKEN_KEY) || '',
    user: readStoredUser()
  }),
  getters: {
    isLoggedIn: (state) => Boolean(state.token),
    isAdmin: (state) => Boolean(state.user && state.user.role === 'ADMIN'),
    displayName: (state) => (state.user && (state.user.nickname || state.user.username)) || ''
  },
  actions: {
    setLogin(token, user) {
      uni.removeStorageSync('taskflow_settings')
      uni.$emit('taskflow:login-changed')
      this.token = token || ''
      this.user = user || null
      uni.setStorageSync(TOKEN_KEY, this.token)
      uni.setStorageSync(USER_KEY, this.user)
    },
    setUser(user) {
      this.user = user || null
      if (this.user) {
        uni.setStorageSync(USER_KEY, this.user)
      } else {
        uni.removeStorageSync(USER_KEY)
      }
    },
    clearLogin() {
      uni.removeStorageSync('taskflow_settings')
      uni.$emit('taskflow:settings-reset')
      this.token = ''
      this.user = null
      uni.removeStorageSync(TOKEN_KEY)
      uni.removeStorageSync(USER_KEY)
    }
  }
})
