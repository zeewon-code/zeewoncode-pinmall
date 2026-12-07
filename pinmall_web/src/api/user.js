import request from '@/utils/request'

/**
 * 修改当前用户资料（昵称/头像）
 */
export function updateMyProfile(data) {
  return request.put('/users/me', data)
}

/**
 * 查询当前用户余额
 */
export function getMyBalance() {
  return request.get('/users/me/balance')
}

/**
 * 充值当前用户余额（学习项目）
 */
export function rechargeMyBalance(amount) {
  return request.post('/users/me/balance/recharge', { amount })
}

/**
 * 查询当前用户余额流水
 * @param {{ page?: number, size?: number }} params
 */
export function getMyBalanceLogs(params) {
  return request.get('/users/me/balance/logs', { params })
}
