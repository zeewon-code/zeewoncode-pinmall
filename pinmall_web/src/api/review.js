import request from '@/utils/request'

/**
 * 获取商品评价列表（分页）
 * @param {number|string} spuId 商品 id
 * @param {{ rating?: number, page?: number, size?: number }} params
 */
export function getReviewList(spuId, params) {
  return request.get(`/spu/${spuId}/reviews`, { params })
}

/**
 * 获取商品评价统计
 * @param {number|string} spuId 商品 id
 */
export function getReviewStat(spuId) {
  return request.get(`/spu/${spuId}/reviews/stat`)
}

/**
 * 获取待评价订单列表
 * @param {{ page?: number, size?: number }} params
 */
export function getUnreviewedOrders(params) {
  return request.get('/orders/unreviewed', { params })
}

/**
 * 发表评价
 * @param {{ orderId: number, orderItemId: number, rating: number, content?: string, images?: string[] }} data
 */
export function addReview(data) {
  return request.post('/reviews', data)
}

/**
 * 我的评价记录
 * @param {{ rating?: number, page?: number, size?: number }} params
 */
export function getMyReviews(params) {
  return request.get('/reviews/my', { params })
}
