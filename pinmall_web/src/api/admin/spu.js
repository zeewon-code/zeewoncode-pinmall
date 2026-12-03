import request from '@/utils/request'

/**
 * 平台商品监督列表
 * @param {{ merchantId?: number, status?: number, categoryId?: number, page?: number, size?: number }} params
 */
export function getAdminSpus(params) {
  return request.get('/a/spu', { params })
}

/**
 * 强制下架 / 恢复商品
 * @param {number|string} id 商品 spuId
 * @param {number} status 1恢复 0下架
 */
export function updateAdminSpuStatus(id, status) {
  return request.put(`/a/spu/${id}/status`, { status })
}
