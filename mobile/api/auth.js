import { post } from '../utils/request'

export function register(data) {
  return post('/auth/register', data, { auth: false })
}

export function login(data) {
  return post('/auth/login', data, { auth: false })
}

export function logout() {
  return post('/auth/logout')
}
