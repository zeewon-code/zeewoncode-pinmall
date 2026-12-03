export const USER_TYPE = {
  USER: 1,
  BUSINESS: 2,
  ADMIN: 9
}

export function homePath(userType) {
  if (userType === USER_TYPE.BUSINESS) {
    return '/merchant'
  }
  if (userType === USER_TYPE.ADMIN) {
    return '/admin'
  }
  return '/'
}

export function roleName(userType) {
  if (userType === USER_TYPE.BUSINESS) {
    return '商家'
  }
  if (userType === USER_TYPE.ADMIN) {
    return '管理员'
  }
  return '买家'
}
