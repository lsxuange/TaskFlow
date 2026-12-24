export const BASE_URL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:18080/api'
export const TOKEN_KEY = 'taskflow_token'
export const USER_KEY = 'taskflow_user'

let authRedirecting = false

export function getToken() {
  return uni.getStorageSync(TOKEN_KEY) || ''
}

export function clearAuthStorage() {
  uni.removeStorageSync('taskflow_settings')
  uni.removeStorageSync(TOKEN_KEY)
  uni.removeStorageSync(USER_KEY)
}

function showToast(message) {
  if (!message) {
    return
  }
  uni.showToast({
    title: String(message).slice(0, 50),
    icon: 'none',
    duration: 2200
  })
}

function redirectToLogin(message) {
  if (authRedirecting) {
    return
  }
  authRedirecting = true
  clearAuthStorage()
  uni.$emit('taskflow:auth-cleared')
  uni.reLaunch({
    url: '/pages/login/index',
    complete: () => {
      setTimeout(() => {
        showToast(message || '登录已失效，请重新登录')
        authRedirecting = false
      }, 120)
    }
  })
}

export default function request(options = {}) {
  const {
    url,
    method = 'GET',
    data,
    header = {},
    auth = true,
    showError = true,
    timeout = 15000
  } = options

  return new Promise((resolve, reject) => {
    const requestHeader = {
      'Content-Type': 'application/json',
      ...header
    }
    const token = getToken()
    if (auth && token) {
      requestHeader.Authorization = `Bearer ${token}`
    }

    uni.request({
      url: /^https?:\/\//.test(url) ? url : `${BASE_URL}${url}`,
      method: method.toUpperCase(),
      data,
      header: requestHeader,
      timeout,
      success: (response) => {
        if (auth && token !== getToken()) {
          const error = new Error('登录状态已变更')
          error.staleSession = true
          reject(error)
          return
        }
        const body = response.data && typeof response.data === 'object' ? response.data : {}

        if (response.statusCode === 401) {
          const message = body.message || '登录状态已失效，请重新登录'
          if (auth) {
            redirectToLogin(message)
          } else if (showError) {
            showToast(message)
          }
          const error = new Error(message)
          error.statusCode = 401
          error.code = body.code || 401
          reject(error)
          return
        }

        if (response.statusCode >= 200 && response.statusCode < 300 && body.code === 200) {
          resolve(body.data)
          return
        }

        const message = body.message || `请求失败（${response.statusCode}）`
        if (showError) {
          showToast(message)
        }
        const error = new Error(message)
        error.statusCode = response.statusCode
        error.code = body.code || response.statusCode
        reject(error)
      },
      fail: (rawError) => {
        if (auth && token !== getToken()) {
          const error = new Error('登录状态已变更')
          error.staleSession = true
          reject(error)
          return
        }
        const message = '网络连接失败，请检查后端服务是否已启动'
        if (showError) {
          showToast(message)
        }
        const error = new Error(message)
        error.raw = rawError
        reject(error)
      }
    })
  })
}

export function get(url, data, options = {}) {
  return request({ url, method: 'GET', data, ...options })
}

export function post(url, data, options = {}) {
  return request({ url, method: 'POST', data, ...options })
}

export function put(url, data, options = {}) {
  return request({ url, method: 'PUT', data, ...options })
}

export function patch(url, data, options = {}) {
  return request({ url, method: 'PATCH', data, ...options })
}
