import request from '@/utils/request'

/**
 * 平台看板数据
 */
export function getAdminDashboard() {
  return request.get('/a/dashboard')
}

/**
 * 退货退款运营看板
 */
export function getRefundDashboard() {
  return request.get('/a/dashboard/refunds')
}
