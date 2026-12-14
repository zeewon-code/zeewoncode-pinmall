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

/**
 * 搜索店铺
 * @param {{ keyword?: string, page?: number, size?: number }} params
 */
export function searchShops(params) {
  return request.get('/shops', { params })
}

/**
 * 获取店铺详情
 * @param {number|string} id 店铺 id
 */
export function getShopDetail(id) {
  return request.get(`/shops/${id}`)
}

/**
 * 获取店铺在售商品
 * @param {number|string} id 店铺 id
 * @param {{ sort?: string, page?: number, size?: number }} params
 */
export function getShopSpus(id, params) {
  return request.get(`/shops/${id}/spus`, { params })
}
