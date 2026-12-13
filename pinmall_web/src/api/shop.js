import request from '@/utils/request'

/**
 * 买家申请开店
 * @param {{ shopName: string, logo: string }} data
 */
export function applyShop(data) {
  return request.post('/shop/apply', data)
}

/**
 * 查询我的开店申请状态
 */
export function getShopApplyStatus() {
  return request.get('/shop/apply/status')
}

/**
 * 审核通过后确认开店
 */
export function activateShop() {
  return request.post('/shop/activate')
}
