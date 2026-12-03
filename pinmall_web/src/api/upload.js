import request from '@/utils/request'

/**
 * 上传图片（本地存储），返回相对 URL，例如 /uploads/review/20261201/xxx.png
 * @param {File} file
 * @param {'review'|'product'|'sku'|'shop'|'avatar'} scene
 */
export function uploadImage(file, scene = 'review') {
  const form = new FormData()
  form.append('file', file)
  form.append('scene', scene)
  return request.post('/upload/image', form)
}
