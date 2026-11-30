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
    if (typed.code === 'ECONNABORTED') return '请求超时，请稍后重试'
    if (!typed.response) return '无法连接服务，请确认后端已启动'
  }
  return '操作失败，请稍后重试'
}
