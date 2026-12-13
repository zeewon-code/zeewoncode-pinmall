import request from '@/utils/request'

/**
 * 订单结算预览
 * @param {{ items: Array<{ skuId: number, quantity: number }>, userCouponId?: number }} data
 */
export function previewOrder(data) {
  return request.post('/orders/preview', data)
}

/**
 * 提交订单
 * @param {{ addressId: number, items: Array<{ skuId: number, quantity: number }>, userCouponId?: number }} data
 */
export function createOrder(data) {
  return request.post('/orders', data)
}

/**
 * 订单支付（模拟支付）
 * @param {number|string} id 订单 id
 */
export function payOrder(id) {
  return request.post(`/orders/${id}/pay`)
}

/**
 * 批量支付订单（按店铺拆单后一次收银台支付）
 * @param {{ orderIds: number[] }} data
 */
export function payOrders(data) {
  return request.post('/orders/pay-batch', data)
}

/**
 * 获取订单支付倒计时
 * @param {number|string} id 订单 id
 */
export function getOrderCountdown(id) {
  return request.get(`/orders/${id}/countdown`)
}

/**
 * 获取我的订单列表
 * @param {{ status?: number, page?: number, size?: number }} params
 */
export function getOrders(params) {
  return request.get('/orders', { params })
}

/**
 * 获取订单详情
 * @param {number|string} id 订单 id
 */
export function getOrderDetail(id) {
  return request.get(`/orders/${id}`)
}

/**
 * 取消待付款订单
 * @param {number|string} id 订单 id
 */
export function cancelOrder(id) {
  return request.post(`/orders/${id}/cancel`)
}

/**
 * 确认收货
 * @param {number|string} id 订单 id
 */
export function receiveOrder(id) {
  return request.post(`/orders/${id}/receive`)
}

/**
 * 查询订单物流与轨迹
 * @param {number|string} id 订单 id
 */
export function getShipment(id) {
  return request.get(`/orders/${id}/shipment`)
}

/**
 * 申请退款
 * @param {number|string} orderId 订单 id
 * @param {{ reasonType: number, reasonDesc?: string }} data
 */
export function applyRefund(orderId, data) {
  return request.post(`/orders/${orderId}/refunds`, data)
}

/**
 * 查询某个订单的退款单
 * @param {number|string} orderId 订单 id
 */
export function getOrderRefunds(orderId) {
  return request.get(`/orders/${orderId}/refunds`)
}

/**
 * 获取我的退款列表
 * @param {{ page?: number, size?: number, status?: number }} params
 */
export function getMyRefunds(params) {
  return request.get('/orders/refunds', { params })
}

/**
 * 撤销退款申请
 * @param {number|string} refundId 退款单 id
 */
export function cancelRefund(refundId) {
  return request.post(`/orders/refunds/${refundId}/cancel`)
}

/**
 * 买家填写退货物流
 * @param {number|string} refundId 退款单 id
 * @param {{ carrier: string, trackingNo: string }} data
 */
export function submitReturnShipment(refundId, data) {
  return request.post(`/orders/refunds/${refundId}/return-shipment`, data)
}

/**
 * 查询退货物流轨迹
 * @param {number|string} refundId 退款单 id
 */
export function getRefundTracks(refundId) {
  return request.get(`/orders/refunds/${refundId}/tracks`)
}
