import { get } from '../utils/request'

export const getScheduleMonth = (year, month) => get('/schedule/month', { year, month })
export const getScheduleWeek = (startDate) => get('/schedule/week', { startDate })
export const getScheduleDay = (date) => get('/schedule/day', { date })
export const getUnscheduledTasks = (params) => get('/schedule/unscheduled', params)
