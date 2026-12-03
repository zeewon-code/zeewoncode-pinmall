import request from '@/utils/request'

/**
 * 平台用户列表
 * @param {{ userType?: number, status?: number, phoneKeyword?: string, nicknameKeyword?: string, page?: number, size?: number }} params
 */
export function getUsers(params) {
  return request.get('/a/users', { params })
}

/**
 * 用户详情
 * @param {number|string} id 用户 id
 */
export function getUserDetail(id) {
  return request.get(`/a/users/${id}`)
}

/**
 * 冻结 / 解冻用户
 * @param {number|string} id 用户 id
 * @param {number} status 1正常 0冻结
 */
export function updateUserStatus(id, status) {
  return request.put(`/a/users/${id}`, { status })
}
