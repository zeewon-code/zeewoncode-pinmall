import request from '@/utils/request'

/**
 * 全平台订单查询
 * @param {{ merchantId?: number, status?: number, startTime?: string, endTime?: string, page?: number, size?: number }} params
 */
export function getAdminOrders(params) {
  return request.get('/a/orders', { params })
}

/**
 * 全平台退款查询
 * @param {{ status?: number, page?: number, size?: number }} params
 */
export function getAdminRefunds(params) {
  return request.get('/a/orders/refunds', { params })
}
