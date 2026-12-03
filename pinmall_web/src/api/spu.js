import request from '@/utils/request'

/**
 * 获取商品分类树
 */
export function getCategories() {
  return request.get('/categories')
}

/**
 * 获取商品列表（分页）
 * @param {{ categoryId?: number, keyword?: string, sort?: string, page?: number, pageSize?: number }} data
 */
export function getSpuList(data) {
  return request.post('/spu/list', data)
}

/**
 * 获取商品详情
 * @param {number|string} id 商品 id
 */
export function getSpuDetail(id) {
  return request.get(`/spu/${id}`)
}
