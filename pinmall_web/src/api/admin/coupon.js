import request from '@/utils/request'

/**
 * 平台优惠券列表
 * @param {{ page?: number, size?: number }} params
 */
export function getCoupons(params) {
  return request.get('/a/coupons', { params })
}

/**
 * 创建优惠券
 * @param {{ title: string, type: number, conditionAmount?: number, discountAmount?: number, discountRate?: number, validFrom: string, validTo: string, total: number }} data
 */
export function createCoupon(data) {
  return request.post('/a/coupons', data)
}

/**
 * 优惠券领取 / 使用记录
 * @param {number|string} id 优惠券 id
 * @param {{ page?: number, size?: number }} params
 */
export function getCouponRecords(id, params) {
  return request.get(`/a/coupons/${id}/records`, { params })
}
