import axios from 'axios'
import { ElMessage } from 'element-plus'

/** 统一 axios 实例：自动带 token、统一错误提示、401 回登录页 */
const request = axios.create({
  baseURL: '/api',
  timeout: 20000
})

request.interceptors.request.use((config) => {
  const token = localStorage.getItem('hk_token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

request.interceptors.response.use(
  (res) => res.data,
  (error) => {
    const resp = error.response
    if (resp && resp.status === 401) {
      localStorage.removeItem('hk_token')
      localStorage.removeItem('hk_user')
      if (!location.hash.includes('/login')) {
        ElMessage.warning('登录已过期，请重新登录')
        location.hash = '#/login'
      }
    } else if (resp && resp.data && resp.data.message) {
      ElMessage.error(resp.data.message)
    } else if (error.code === 'ECONNABORTED') {
      ElMessage.error('请求超时，请稍后重试')
    } else {
      ElMessage.error('网络异常，请检查后端服务是否启动')
    }
    return Promise.reject(error)
  }
)

export default request
