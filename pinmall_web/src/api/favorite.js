import request from '@/utils/request'

/**
 * 收藏商品
 * @param {number|string} spuId 商品 id
 */
export function addFavorite(spuId) {
  return request.post(`/favorites/${spuId}`)
}

/**
 * 取消收藏
 * @param {number|string} spuId 商品 id
 */
export function removeFavorite(spuId) {
  return request.delete(`/favorites/${spuId}`)
}

/**
 * 查询收藏状态
 * @param {number|string} spuId 商品 id
 */
export function getFavoriteStatus(spuId) {
  return request.get(`/favorites/${spuId}/status`)
}

/**
 * 我的收藏列表
 * @param {{ page?: number, size?: number }} params
 */
export function getFavorites(params) {
  return request.get('/favorites', { params })
}
