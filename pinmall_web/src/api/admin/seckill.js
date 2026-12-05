import request from '@/utils/request'

/**
 * 管理端秒杀数据看板（只读）
 */
export function getSeckillDashboard() {
  return request.get('/a/seckill/dashboard')
}
