import request from '@/utils/request'

/**
 * 秒杀活动列表（含商品与实时库存）
 */
export function getSeckillActivities() {
  return request.get('/seckill/activities')
}

/**
 * 秒杀活动详情
 * @param {number|string} id 活动 id
 */
export function getSeckillActivity(id) {
  return request.get(`/seckill/activities/${id}`)
}

/**
 * 提交秒杀请求
 * @param {{ seckillSkuId: number, requestId: string }} data
 */
export function submitSeckill(data) {
  return request.post('/seckill/orders', data)
}

/**
 * 轮询秒杀结果
 * @param {string} requestId 前端生成的幂等号
 */
export function getSeckillResult(requestId) {
  return request.get(`/seckill/orders/result/${requestId}`)
}
