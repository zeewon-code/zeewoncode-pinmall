import request from '@/utils/request'

/**
 * 本店商品列表
 * @param {{ page?: number, size?: number, keyword?: string, status?: number }} params
 */
export function getMerchantSpus(params) {
  return request.get('/b/spu', { params })
}

/**
 * 本店商品详情（含 SKU）
 * @param {number|string} id 商品 spuId
 */
export function getMerchantSpuDetail(id) {
  return request.get(`/b/spu/${id}`)
}

/**
 * 商品上架 / 下架
 * @param {number|string} id 商品 spuId
 * @param {number} status 0下架 1上架
 */
export function updateSpuStatus(id, status) {
  return request.put(`/b/spu/${id}/status`, { status })
}

/**
 * 新建商品
 * @param {{ categoryId: number, title: string, subtitle?: string, mainImage?: string, images?: string[], details?: string, skus: Array<{ specs: string, price: number, stock: number, image?: string }> }} data
 */
export function createSpu(data) {
  return request.post('/b/spu', data)
}

/**
 * 编辑商品（不含规格）
 * @param {number|string} id 商品 spuId
 * @param {{ categoryId: number, title: string, subtitle?: string, mainImage?: string, images?: string[], details?: string }} data
 */
export function updateSpu(id, data) {
  return request.put(`/b/spu/${id}`, data)
}

/**
 * 删除商品（软删除）
 * @param {number|string} id 商品 spuId
 */
export function deleteSpu(id) {
  return request.delete(`/b/spu/${id}`)
}

/**
 * 新增规格
 * @param {number|string} spuId 商品 spuId
 * @param {{ specs: string, price: number, stock: number, image?: string }} data
 */
export function createSku(spuId, data) {
  return request.post(`/b/skus/${spuId}`, data)
}

/**
 * 编辑规格
 * @param {number|string} id 规格 id
 * @param {{ specs: string, price: number, image?: string }} data
 */
export function updateSku(id, data) {
  return request.put(`/b/skus/${id}`, data)
}

/**
 * 删除规格
 * @param {number|string} id 规格 id
 */
export function deleteSku(id) {
  return request.delete(`/b/skus/${id}`)
}

/**
 * 调整 SKU 库存
 * @param {number|string} id SKU id
 * @param {number} stock 库存
 */
export function updateSkuStock(id, stock) {
  return request.put(`/b/skus/${id}/stock`, { stock })
}

/**
 * SKU 可售 / 禁售
 * @param {number|string} id SKU id
 * @param {number} status 0禁售 1可售
 */
export function updateSkuStatus(id, status) {
  return request.put(`/b/skus/${id}/status`, { status })
}
