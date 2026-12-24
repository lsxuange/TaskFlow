import request, { get, post, patch } from '../utils/request'
export const listReviews = query => get('/reviews', query)
export const getReview = id => get(`/reviews/${id}`)
export const createReview = body => post('/reviews', body, { showError: false })
export const updateReview = (id, body) => patch(`/reviews/${id}`, body, { showError: false })
export const deleteReview = id => request({ url: `/reviews/${id}`, method: 'DELETE' })
export const getDailyReview = date => get('/reviews/daily', { date }, { showError: false })
export const getReviewTasks = date => get('/reviews/daily/related-tasks', { date }, { showError: false })
