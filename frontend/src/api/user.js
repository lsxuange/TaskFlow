import { get, put, patch } from '../utils/request'

export const updateProfile = data => patch('/users/me', data)

export function getProfile() {
  return get('/users/me')
}

export function changePassword(data) {
  return put('/users/me/password', data)
}
