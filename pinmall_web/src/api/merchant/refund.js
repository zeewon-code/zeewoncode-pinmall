import request from '@/utils/request'

/**
 * 商家退款列表
 * @param {{ page?: number, size?: number, status?: number }} params
 */
export function getMerchantRefunds(params) {
  return request.get('/b/refunds', { params })
}

/**
 * 同意退款/退货
 * @param {number|string} refundId 退款单 id
 * @param {{ returnReceiver?: string, returnPhone?: string, returnAddress?: string }} data
 */
export function approveRefund(refundId, data = {}) {
  return request.post(`/b/refunds/${refundId}/approve`, data)
}

/**
 * 商家确认收到退货并退款
 * @param {number|string} refundId 退款单 id
 */
export function confirmReturnReceipt(refundId) {
  return request.post(`/b/refunds/${refundId}/confirm-receipt`)
}

/**
 * 拒绝退款
 * @param {number|string} refundId 退款单 id
 * @param {{ rejectReason: string }} data
 */
export function rejectRefund(refundId, data) {
  return request.post(`/b/refunds/${refundId}/reject`, data)
}

/**
 * 商家查询退货物流轨迹
 * @param {number|string} refundId 退款单 id
 */
export function getRefundTracks(refundId) {
  return request.get(`/b/refunds/${refundId}/tracks`)
}
