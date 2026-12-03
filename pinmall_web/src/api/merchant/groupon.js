import request from '@/utils/request'

/**
 * 本店拼团活动列表
 * @param {{ status?: number, page?: number, size?: number }} params
 */
export function getMerchantGroupons(params) {
  return request.get('/b/groupons', { params })
}

/**
 * 创建拼团活动
 * @param {{ skuId: number, groupPrice: number, targetCount: number, expireHours: number, startTime: string, endTime: string }} data
 */
export function createGroupon(data) {
  return request.post('/b/groupons', data)
}

/**
 * 拼团活动详情
 * @param {number|string} id 拼团活动 id
 */
export function getGrouponDetail(id) {
  return request.get(`/b/groupons/${id}`)
}

/**
 * 启用 / 停用拼团活动
 * @param {number|string} id 拼团活动 id
 * @param {number} status 1启用 0停用
 */
export function updateGrouponStatus(id, status) {
  return request.put(`/b/groupons/${id}/status`, { status })
}
