import axios, { type AxiosResponse } from 'axios'
import { ElMessage } from 'element-plus'
import i18n from '@/i18n'

export interface ApiResult<T> {
  code: number
  msg: string
  data: T
}

const request = axios.create({
  baseURL: '/api/v1',
  timeout: 20000
})

request.interceptors.request.use((config) => {
  const token = localStorage.getItem('wenlv_token')
  if (token) {
    config.headers.Authorization = `Bearer ${token}`
  }
  return config
})

request.interceptors.response.use(
  (response: AxiosResponse) => {
    const body = response.data as ApiResult<unknown>
    if (body.code !== 0) {
      ElMessage.error(body.msg || i18n.global.t('common.requestFailed'))
      if (body.code === 401) {
        localStorage.removeItem('wenlv_token')
        localStorage.removeItem('wenlv_user')
        if (window.location.pathname !== '/login') {
          window.location.href = '/login'
        }
      }
      return Promise.reject(new Error(body.msg || '请求失败')) as unknown as AxiosResponse
    }
    return body as unknown as AxiosResponse
  },
  (error) => {
    if (error.response?.status === 401) {
      localStorage.removeItem('wenlv_token')
      localStorage.removeItem('wenlv_user')
      if (window.location.pathname !== '/login') {
        // 保留原路径，登录后回跳
        window.location.href = `/login?redirect=${encodeURIComponent(window.location.pathname + window.location.search)}`
      }
    }
    ElMessage.error(error.response?.data?.msg || i18n.global.t('common.networkError'))
    return Promise.reject(error)
  }
)

export default request