import { get } from '../utils/request'
export const getOverview = () => get('/statistics/overview')
export const getTaskTrend = (dimension = 'day') => get('/statistics/task-trend', { dimension })
export const getPriorityDistribution = () => get('/statistics/priority-distribution')
export const getReviewStatistics = () => get('/statistics/reviews')
