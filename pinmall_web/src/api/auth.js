import request from '@/utils/request'

export function login(data) {
  return request.post('/auth/login', data)
}

export function register(data) {
  return request.post('/auth/register', data)
}

export function sendRegisterCode(phone) {
  return request.post('/auth/code', null, { params: { phone } })
}

export function sendResetCode(phone) {
  return request.post('/auth/password/code', null, { params: { phone } })
}

export function verifyResetCode(data) {
  return request.post('/auth/password/verify', data)
}

export function resetPassword(data) {
  return request.post('/auth/password/reset', data)
}
