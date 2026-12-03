import request from '@/utils/request'

/**
 * 平台店铺列表
 * @param {{ status?: number, keyword?: string, page?: number, size?: number }} params
 */
export function getMerchants(params) {
  return request.get('/a/merchant', { params })
}

/**
 * 店铺详情
 * @param {number|string} id 店铺 id
 */
export function getMerchantDetail(id) {
  return request.get(`/a/merchant/${id}`)
}

/**
 * 关店 / 恢复营业
 * @param {number|string} id 店铺 id
 * @param {number} status 1营业 0停业
 */
export function updateMerchantStatus(id, status) {
  return request.put(`/a/merchant/${id}`, { status })
}
