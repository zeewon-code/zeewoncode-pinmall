import request from '@/utils/request'

/**
 * 平台店铺列表
 * @param {{ status?: number, auditStatus?: number, keyword?: string, page?: number, size?: number }} params
 */
export function getMerchants(params) {
  return request.get('/a/merchant', { params })
}

/**
 * 审核通过开店申请
 * @param {number|string} id 店铺 id
 */
export function approveMerchant(id) {
  return request.post(`/a/merchant/${id}/approve`)
}

/**
 * 审核拒绝开店申请
 * @param {number|string} id 店铺 id
 * @param {{ remark?: string }} data
 */
export function rejectMerchant(id, data) {
  return request.post(`/a/merchant/${id}/reject`, data)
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
