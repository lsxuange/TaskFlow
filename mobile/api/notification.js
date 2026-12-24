import { get, put } from '../utils/request'
export const listNotifications = (params) => get('/notifications', params)
export const getNotification = (id) => get(`/notifications/${id}`)
export const getUnreadCount = () => get('/notifications/unread-count')
export const markNotificationRead = (id) => put(`/notifications/${id}/read`)
export const markAllNotificationsRead = () => put('/notifications/read-all')
