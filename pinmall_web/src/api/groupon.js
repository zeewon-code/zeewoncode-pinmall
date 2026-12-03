import request from '@/utils/request'

/**
 * 发起拼团（团长下单）
 * @param {{ addressId: number, defineId: number, quantity: number }} data
 */
export function initiateGroupon(data) {
  return request.post('/groupons/initiate', data)
}

/**
 * 参与拼团（团员下单）
 * @param {number|string} instanceId 拼团实例 id
 * @param {{ addressId: number, quantity: number }} data
 */
export function joinGroupon(instanceId, data) {
  return request.post(`/groupons/${instanceId}/join`, data)
}

/**
 * 我的拼团列表
 * @param {{ page?: number, size?: number }} params
 */
export function getMyGroupons(params) {
  return request.get('/groupons/mine', { params })
}

/**
 * 商品正在进行的拼团（凑人页）
 * @param {number|string} spuId 商品 id
 * @param {{ page?: number, size?: number }} params
 */
export function getSpuGroupons(spuId, params) {
  return request.get(`/groupons/${spuId}/spu`, { params })
}

/**
 * 拼团详情
 * @param {number|string} instanceId 拼团实例 id
 */
export function getGrouponDetail(instanceId) {
  return request.get(`/groupons/${instanceId}`)
}

/**
 * 团长取消拼团
 * @param {number|string} instanceId 拼团实例 id
 */
export function cancelGrouponByLeader(instanceId) {
  return request.post('/groupons/leader/cancel', { instanceId, role: 1 })
}

/**
 * 团员取消拼团
 * @param {number|string} instanceId 拼团实例 id
 */
export function cancelGroupon(instanceId) {
  return request.post('/groupons/cancel', { instanceId, role: 2 })
}
