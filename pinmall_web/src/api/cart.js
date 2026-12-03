import request from '@/utils/request'

/**
 * 加入购物车
 * @param {{ skuId: number, quantity: number }} data
 */
export function addCart(data) {
  return request.post('/cart/add', data)
}

/**
 * 查看购物车
 */
export function getCart() {
  return request.get('/cart')
}

/**
 * 修改购物车商品数量
 * @param {number} id 购物车项 id
 * @param {{ quantity: number }} data
 */
export function updateCartQuantity(id, data) {
  return request.put(`/cart/${id}/quantity`, data)
}

/**
 * 勾选 / 取消勾选购物车商品（支持批量）
 * @param {{ ids: number[], selected: boolean }} data
 */
export function selectCart(data) {
  return request.put('/cart/select', data)
}

/**
 * 删除单个购物车商品
 * @param {number} id 购物车项 id
 */
export function deleteCart(id) {
  return request.delete(`/cart/${id}`)
}

/**
 * 删除已勾选的购物车商品
 */
export function deleteSelectedCart() {
  return request.delete('/cart/selected')
}
