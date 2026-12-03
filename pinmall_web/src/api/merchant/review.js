import request from '@/utils/request'

/**
 * 本店商品评价列表
 * @param {{ spuId?: number, rating?: number, page?: number, size?: number }} params
 */
export function getMerchantReviews(params) {
  return request.get('/b/reviews', { params })
}

/**
 * 本店商品评价统计
 */
export function getMerchantReviewStat() {
  return request.get('/b/reviews/stat')
}
