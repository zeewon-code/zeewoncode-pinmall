import request from '@/utils/request'

/**
 * 分类树（含每个分类下商品数）
 */
export function getAdminCategories() {
  return request.get('/a/categories')
}

/**
 * 新增分类
 * @param {{ parentId: number, name: string, sort?: number }} data parentId 为 0 表示一级分类
 */
export function createCategory(data) {
  return request.post('/a/categories', data)
}

/**
 * 修改分类（改名/排序）
 * @param {number|string} id 分类 id
 * @param {{ name?: string, sort?: number }} data
 */
export function updateCategory(id, data) {
  return request.put(`/a/categories/${id}`, data)
}

/**
 * 删除分类
 * @param {number|string} id 分类 id
 */
export function deleteCategory(id) {
  return request.delete(`/a/categories/${id}`)
}
