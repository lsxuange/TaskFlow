import { get, patch } from '../utils/request'
export const listUsers = params => get('/admin/users', params)
export const getUser = id => get(`/admin/users/${id}`)
export const setUserStatus = (id, status) => patch(`/admin/users/${id}/status`, { status })
export const getPlatformStatistics = () => get('/admin/statistics')
