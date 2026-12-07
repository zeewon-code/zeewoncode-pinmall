import request from '@/utils/request'

/**
 * 买家申请开店
 * @param {{ shopName: string, logo: string }} data
 */
export function applyShop(data) {
  return request.post('/b/merchant/apply', data)
}

/**
 * 获取我的店铺信息
 */
export function getMyShop() {
  return request.get('/b/merchant/mine')
}

/**
 * 修改店铺信息
 * @param {{ shopName: string, logo: string }} data
 */
export function updateMyShop(data) {
  return request.put('/b/merchant/mine', data)
}

/**
 * 修改店铺营业状态
 * @param {number} status 1营业 0打烊
 */
export function updateShopStatus(status) {
  return request.put('/b/merchant/mine/status', null, { params: { status } })
}

/**
 * 商家经营看板
 */
export function getMerchantDashboard() {
  return request.get('/b/merchant/dashboard')
}
