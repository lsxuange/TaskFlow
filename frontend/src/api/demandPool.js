import { get, post } from '../utils/request'

export const listDemandPool = (params) => get('/tasks/pool', params)
export const getDemandPoolStats = (params) => get('/tasks/pool/stats', params)
export const batchScheduleDemandPool = (taskIds, planDate) => post('/tasks/pool/schedule', { taskIds, planDate })
