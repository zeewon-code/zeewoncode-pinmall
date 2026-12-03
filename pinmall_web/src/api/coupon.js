import request from '@/utils/request'

/**
 * 领券中心（仅返回未领取且可领的券）
 * @param {{ page?: number, size?: number }} params
 */
export function getCoupons(params) {
  return request.get('/coupons', { params })
}

/**
 * 领取优惠券
 * @param {number|string} id 优惠券 id
 */
export function claimCoupon(id) {
  return request.post(`/coupons/${id}/claim`)
}

/**
 * 我的优惠券
 * @param {{ status?: number, page?: number, size?: number }} params
 */
export function getMyCoupons(params) {
  return request.get('/coupons/user-coupons/me', { params })
}

/**
 * 结算页可选优惠券
 * @param {number|string} totalAmount 商品总额
 */
export function getCouponOptions(totalAmount) {
  return request.get('/coupons/user-coupons/options', { params: { totalAmount } })
}
