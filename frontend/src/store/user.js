import { defineStore } from 'pinia'
import { useSettingsStore } from './settings'
import { getToken, readObject, store, TOKEN_KEY, USER_KEY, SETTINGS_KEY } from '../utils/storage'

export const useUserStore = defineStore('user', {
  state: () => ({ token: getToken(), user: readObject(USER_KEY) }),
  getters: {
    isLoggedIn: state => Boolean(state.token),
    isAdmin: state => state.user?.role === 'ADMIN',
    displayName: state => state.user?.nickname || state.user?.username || ''
  },
  actions: {
    setLogin(token, user) {
      useSettingsStore().reset()
      store(SETTINGS_KEY, null)
      this.token = token || ''
      store(TOKEN_KEY, this.token || null)
      this.setUser(user)
    },
    setUser(user) {
      this.user = user || null
      store(USER_KEY, this.user)
    },
    clearLogin() { this.setLogin('', null) }
  }
})
