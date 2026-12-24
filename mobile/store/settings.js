import { defineStore } from 'pinia'
import { ref } from 'vue'
import { getSettings, patchSettings } from '../api/setting'
import { getToken, USER_KEY } from '../utils/request'

export const SETTINGS_KEY = 'taskflow_settings'
const defaults = () => ({ reminderEnabled: true, todayReminderEnabled: true, dueSoonReminderEnabled: true, overdueReminderEnabled: true, defaultTaskView: 'LIST' })
export const useSettingsStore = defineStore('settings', () => {
  const confirmed = ref(defaults()), value = ref(defaults())
  const loaded = ref(false), loading = ref(false), saving = ref(false), error = ref('')
  const defaultVersion = ref(0)
  let identity = '', epoch = 0, pending = {}, timer = null, loadPromise = null
  let waiters = []
  function settle(result) { const callbacks = waiters; waiters = []; callbacks.forEach(resolve => resolve(result)) }
  function reset() {
    settle(false)
    epoch++; identity = ''; pending = {}; clearTimeout(timer); timer = null; loadPromise = null
    confirmed.value = defaults(); value.value = defaults(); loaded.value = loading.value = saving.value = false; error.value = ''
    defaultVersion.value = 0
  }
  function session() {
    const token = getToken(), user = uni.getStorageSync(USER_KEY)
    const next = token ? `${user?.id}:${token}` : ''
    if (identity !== next) {
      reset(); identity = next
      const cached = uni.getStorageSync(SETTINGS_KEY)
      if (next && cached?.owner === user?.id) confirmed.value = { ...defaults(), ...cached.value }
      value.value = { ...confirmed.value }
    }
    return next
  }
  function current(ticket, token) { return ticket === epoch && token === getToken() && Boolean(token) }
  function cache() { uni.setStorageSync(SETTINGS_KEY, { owner: uni.getStorageSync(USER_KEY)?.id, value: confirmed.value }) }
  async function load(force = false) {
    if (!session()) return false
    if (loadPromise) return loadPromise
    if (saving.value || Object.keys(pending).length) return new Promise(resolve => waiters.push(resolve))
    if (loaded.value && !force) return true
    const ticket = epoch, token = getToken()
    loading.value = true; error.value = ''
    loadPromise = (async () => {
      try {
        const result = await getSettings()
        if (!current(ticket, token)) return false
        if (confirmed.value.defaultTaskView !== result.defaultTaskView) defaultVersion.value++
        confirmed.value = result; value.value = { ...result }; loaded.value = true; cache(); return true
      } catch (cause) {
        if (current(ticket, token)) { error.value = cause.message || '设置加载失败'; loaded.value = false }
        return false
      } finally {
        if (current(ticket, token)) { loading.value = false; loadPromise = null }
      }
    })()
    return loadPromise
  }
  function change(field, next) {
    session()
    if (!loaded.value || loading.value || !(field in defaults())) return
    value.value = { ...value.value, [field]: next }; pending[field] = next
    clearTimeout(timer); timer = setTimeout(() => { timer = null; flush() }, 300)
  }
  async function flush() {
    if (!session() || !loaded.value || saving.value || !Object.keys(pending).length) return
    const ticket = epoch, token = getToken(), patch = pending
    pending = {}; saving.value = true; error.value = ''
    try {
      const result = await patchSettings(patch)
      if (!current(ticket, token)) return
      if (confirmed.value.defaultTaskView !== result.defaultTaskView) defaultVersion.value++
      confirmed.value = result; value.value = { ...result, ...pending }; cache()
      uni.showToast({ title: '设置已保存', icon: 'success' })
    } catch (cause) {
      if (!current(ticket, token)) return
      pending = {}; clearTimeout(timer); timer = null
      value.value = { ...confirmed.value }; error.value = cause.message || '设置保存失败'
    } finally {
      if (current(ticket, token)) {
        saving.value = false
        if (!timer && Object.keys(pending).length) flush()
        else if (!Object.keys(pending).length) settle(!error.value)
      }
    }
  }
  uni.$on('taskflow:auth-cleared', reset)
  uni.$on('taskflow:login-changed', reset)
  uni.$on('taskflow:settings-reset', reset)
  return { confirmed, value, loaded, loading, saving, error, defaultVersion, load, change, reset }
})
