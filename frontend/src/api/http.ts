import axios, { AxiosError } from 'axios'

interface ApiErrorBody {
  code?: string
  message?: string
}

export const http = axios.create({
  baseURL: '/api/v1',
  timeout: 10000,
})

http.interceptors.request.use((config) => {
  const token = localStorage.getItem('curtain_token')
  if (token) config.headers.Authorization = `Bearer ${token}`
  return config
})

export function apiError(error: unknown): string {
  if (axios.isAxiosError<ApiErrorBody>(error)) {
    const typed = error as AxiosError<ApiErrorBody>
    if (typed.response?.data?.message) return typed.response.data.message
    if (typed.response?.status === 404) return '请求的资源不存在'
    if (typed.response?.status === 401) return '登录已失效，请重新登录'
    if (typed.response?.status === 403) return '当前账号没有这项操作权限'
    if (typed.code === 'ECONNABORTED') return '请求超时，请稍后重试'
    if (!typed.response) return '无法连接服务，请确认后端已启动'
    if (typed.response.status >= 500) return '服务暂时不可用，请稍后再试'
  }
  return '操作失败，请稍后重试'
}
