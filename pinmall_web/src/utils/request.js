import axios from 'axios'
import { ElMessage } from 'element-plus'

/**
 * 统一请求实例
 * 后端约定：
 *  - 成功：HTTP 200 + body.code = 200
 *  - 未登录/冻结：HTTP 401
 *  - 无权限：HTTP 403
 *  - 业务失败：HTTP 200 + body.code 为业务码
 */
const request = axios.create({
  baseURL: '/api',
  timeout: 10000
})

request.interceptors.request.use((config) => {
  const token = localStorage.getItem('token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

request.interceptors.response.use(
  (response) => {
    const body = response.data
    if (body && body.code === 200) {
      return body.data
    }
    ElMessage.error(body?.msg || '请求失败')
    return Promise.reject(body)
  },
  (error) => {
    const status = error.response?.status
    const body = error.response?.data

    if (status === 401) {
      localStorage.removeItem('token')
      localStorage.removeItem('user')
      ElMessage.error(body?.msg || '登录已失效，请重新登录')
      if (!window.location.pathname.startsWith('/login')) {
        window.location.href = '/login'
      }
    } else if (status === 403) {
      ElMessage.error(body?.msg || '没有权限访问')
    } else {
      ElMessage.error(body?.msg || '网络异常，请稍后重试')
    }

    return Promise.reject(body || error)
  }
)

export default request
