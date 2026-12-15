import request from '@/utils/request'

/**
 * 商家端秒杀活动列表（仅本店铺）
 */
export function getSeckillActivities() {
  return request.get('/b/seckill/activities')
}

/**
 * 创建秒杀活动
 * @param {{ title: string, startTime: string, endTime: string, items: Array<{ skuId: number, seckillPrice: number, stock: number, perUserLimit?: number }> }} data
 */
export function createSeckillActivity(data) {
  return request.post('/b/seckill/activities', data)
}

/**
 * 编辑已发布且尚未开始的秒杀活动
 * @param {number|string} id 活动 id
 * @param {{ title: string, startTime: string, endTime: string, items: Array<{ skuId: number, seckillPrice: number, stock: number, perUserLimit?: number }> }} data
 */
export function updateSeckillActivity(id, data) {
  return request.put(`/b/seckill/activities/${id}`, data)
}

/**
 * 启用 / 停用秒杀活动
 * @param {number|string} id 活动 id
 * @param {number} status 0 停用 1 启用
 */
export function updateSeckillStatus(id, status) {
  return request.put(`/b/seckill/activities/${id}/status`, { status })
}

/**
 * 删除秒杀活动（仅限已停用且无成交订单）
 * @param {number|string} id 活动 id
 */
export function deleteSeckillActivity(id) {
  return request.delete(`/b/seckill/activities/${id}`)
}
