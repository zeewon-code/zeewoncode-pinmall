import request from '@/utils/request'

/**
 * 全平台评价列表
 * @param {{ spuId?: number, keyword?: string, rating?: number, page?: number, size?: number }} params
 */
export function getAdminReviews(params) {
  return request.get('/a/reviews', { params })
}

/**
 * 删除违规评价
 * @param {number|string} id 评价 id
 */
export function deleteAdminReview(id) {
  return request.delete(`/a/reviews/${id}`)
}
