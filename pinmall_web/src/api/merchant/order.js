import request from '@/utils/request'

/**
 * 获取本店订单列表
 * @param {{ status?: number, page?: number, size?: number }} params
 */
export function getMerchantOrders(params) {
  return request.get('/b/orders', { params })
}

/**
 * 获取本店订单详情
 * @param {number|string} id 订单 id
 */
export function getMerchantOrderDetail(id) {
  return request.get(`/b/orders/${id}`)
}

/**
 * 订单发货
 * @param {number|string} id 订单 id
 * @param {{ carrier: string, trackingNo: string }} data
 */
export function shipOrder(id, data) {
  return request.post(`/b/orders/${id}/ship`, data)
}

/**
 * 商家取消待发货订单，款项退回买家余额
 * @param {number|string} id 订单 id
 */
export function cancelMerchantOrder(id) {
  return request.post(`/b/orders/${id}/cancel`)
}

/**
 * 快递公司字典
 */
export function getLogisticsCompanies() {
  return request.get('/b/logistics/companies')
}

/**
 * 批量发货
 * @param {{ items: Array<{ orderId: number, carrier: string, trackingNo: string }> }} data
 */
export function batchShipOrders(data) {
  return request.post('/b/orders/batch-ship', data)
}

/**
 * 查询本店订单物流轨迹
 * @param {number|string} id 订单 id
 */
export function getMerchantShipment(id) {
  return request.get(`/b/orders/${id}/shipment`)
}
