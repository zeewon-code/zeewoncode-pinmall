import request from '@/utils/request'

/**
 * 买家申请开店
 * @param {{ shopName: string, logo: string }} data
 */
export function applyShop(data) {
  return request.post('/shop/apply', data)
}
