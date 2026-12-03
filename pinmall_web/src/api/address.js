import request from '@/utils/request'

/**
 * 获取收货地址列表
 */
export function getAddresses() {
  return request.get('/addresses')
}

/**
 * 获取收货地址详情
 * @param {number|string} id 地址 id
 */
export function getAddressDetail(id) {
  return request.get(`/addresses/${id}`)
}

/**
 * 新增收货地址
 * @param {{ receiverName: string, receiverPhone: string, province: string, city: string, district: string, detail: string, isDefault?: boolean }} data
 */
export function addAddress(data) {
  return request.post('/addresses', data)
}

/**
 * 修改收货地址
 * @param {number|string} id 地址 id
 * @param {{ receiverName: string, receiverPhone: string, province: string, city: string, district: string, detail: string, isDefault?: boolean }} data
 */
export function updateAddress(id, data) {
  return request.put(`/addresses/${id}`, data)
}

/**
 * 删除收货地址
 * @param {number|string} id 地址 id
 */
export function deleteAddress(id) {
  return request.delete(`/addresses/${id}`)
}

/**
 * 设置默认收货地址
 * @param {number|string} id 地址 id
 */
export function setDefaultAddress(id) {
  return request.put(`/addresses/${id}/default`)
}
