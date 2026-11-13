import request, { type ApiResult } from '@/utils/request'

export function uploadFile(file: File) {
  const formData = new FormData()
  formData.append('file', file)
  return request.post<unknown, ApiResult<{ url: string }>>('/files/upload', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}