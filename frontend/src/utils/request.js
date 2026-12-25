import axios from 'axios'
import { getToken } from './storage'
import { toast } from './ui'

const http = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || '/api',
  timeout: 15000,
  headers: { 'Content-Type': 'application/json' },
  validateStatus: () => true
})

// The app owns Pinia and routing. Keep the transport independent of both.
let expireSession
export function onSessionExpired(handler) { expireSession = handler }

http.interceptors.request.use(config => {
  if (config.requiresLogin) {
    config.session = getToken()
    if (config.session) config.headers.Authorization = `Bearer ${config.session}`
  }
  return config
}, undefined, { synchronous: true })

function checkSession(config) {
  if (config?.requiresLogin && config.session !== getToken()) {
    throw Object.assign(new Error('登录状态已变更'), { staleSession: true })
  }
}

http.interceptors.response.use(({ config, status, data }) => {
  checkSession(config)
  if (status >= 200 && status < 300 && data?.code === 200) return data.data
  const message = data?.message || (status === 401 ? '登录状态已失效，请重新登录' : `请求失败（${status}）`)
  if (status === 401 && config.requiresLogin) expireSession(message)
  else if (config.showError) toast(message)
  throw Object.assign(new Error(message), { statusCode: status, code: data?.code || status })
}, raw => {
  checkSession(raw.config)
  const message = '网络连接失败，请检查后端服务是否已启动'
  if (raw.config?.showError !== false) toast(message)
  throw Object.assign(new Error(message), { raw })
})

export default function request({ url, method = 'GET', data, header, timeout, auth = true, showError = true }) {
  // Axios reserves `auth` for HTTP Basic. Public login/register never attach a bearer token.
  return http.request({
    url, method, headers: header, timeout, requiresLogin: auth, showError,
    ...(method.toUpperCase() === 'GET' ? { params: data } : { data })
  })
}
export const get = (url, data, options) => request({ url, method: 'GET', data, ...options })
export const post = (url, data, options) => request({ url, method: 'POST', data, ...options })
export const put = (url, data, options) => request({ url, method: 'PUT', data, ...options })
export const patch = (url, data, options) => request({ url, method: 'PATCH', data, ...options })
