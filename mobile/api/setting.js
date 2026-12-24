import { get, patch } from '../utils/request'
export const getSettings = () => get('/settings')
export const patchSettings = data => patch('/settings', data)
