import request from '@/utils/request'

/**
 * 平台拼团活动监控列表
 * @param {{ page?: number, size?: number }} params
 */
export function getAdminGroupons(params) {
  return request.get('/a/groupons', { params })
}
