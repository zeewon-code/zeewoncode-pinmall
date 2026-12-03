import request from '@/utils/request'

/**
 * 分页查询通知列表
 * @param {{ page?: number, size?: number, isRead?: number }} params
 */
export function getNotifications(params) {
  return request.get('/notifications', { params })
}

/**
 * 查询未读通知数量
 */
export function getUnreadCount() {
  return request.get('/notifications/unread-count')
}

/**
 * 标记单条通知为已读
 * @param {number|string} id 通知 id
 */
export function markNotificationRead(id) {
  return request.post(`/notifications/${id}/read`)
}

/**
 * 标记所有通知为已读
 */
export function markAllNotificationsRead() {
  return request.post('/notifications/read-all')
}

/**
 * 删除单条通知
 * @param {number|string} id 通知 id
 */
export function deleteNotification(id) {
  return request.delete(`/notifications/${id}`)
}
