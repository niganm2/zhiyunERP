import axios from 'axios'
import { ElMessage } from 'element-plus'

/** 后端统一响应体，见 zhiyun-erp-common 的 Result */
interface ApiResult<T = unknown> {
  code: number
  message: string
  data: T
}

const service = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL,
  timeout: 15000
})

service.interceptors.request.use((config) => {
  // 与后端 sa-token.token-name=erp-token 保持一致
  const token = localStorage.getItem('erp-token')
  if (token) {
    config.headers['erp-token'] = token
  }
  return config
})

service.interceptors.response.use(
  (response) => {
    const body = response.data as ApiResult

    // 文件流等非标准响应直接返回
    if (!body || typeof body.code !== 'number') {
      return response.data
    }

    if (body.code === 200) {
      return body.data
    }

    if (body.code === 401) {
      localStorage.removeItem('erp-token')
      ElMessage.error('登录状态已失效，请重新登录')
      window.location.href = '/login'
    } else {
      ElMessage.error(body.message || '请求失败')
    }
    return Promise.reject(new Error(body.message || '请求失败'))
  },
  (error) => {
    const status = error.response?.status
    if (status === 401) {
      localStorage.removeItem('erp-token')
      window.location.href = '/login'
    } else {
      ElMessage.error(error.response?.data?.message || error.message || '网络异常')
    }
    return Promise.reject(error)
  }
)

export default service
