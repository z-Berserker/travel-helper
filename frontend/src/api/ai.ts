import request, { type ApiResult } from '@/utils/request'

export interface AiSession {
  id: number
  userId: number
  title: string
  model?: string
  messageCount: number
  lastMessageTime?: string
}

export interface AiMessage {
  id: number
  sessionId: number
  role: 'system' | 'user' | 'assistant'
  content: string
  createTime?: string
}

export interface ChatResponse {
  sessionId: number
  answer: string
  degraded: boolean
  model: string
}

export function chat(data: { sessionId?: number | null; message: string }) {
  return request.post<unknown, ApiResult<ChatResponse>>('/ai/chat', data)
}

export function listSessions() {
  return request.get<unknown, ApiResult<AiSession[]>>('/ai/sessions')
}

export function listMessages(sessionId: number) {
  return request.get<unknown, ApiResult<AiMessage[]>>(`/ai/sessions/${sessionId}/messages`)
}

export function deleteSession(id: number) {
  return request.delete<unknown, ApiResult<void>>(`/ai/sessions/${id}`)
}

export interface StreamCallbacks {
  onChunk: (chunk: string) => void
  onDone?: () => void
  onError?: (error: Error) => void
}

export async function chatStream(
  payload: { sessionId?: number | null; message: string },
  callbacks: StreamCallbacks
): Promise<void> {
  const token = localStorage.getItem('wenlv_token')
  const response = await fetch('/api/v1/ai/chat/stream', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {})
    },
    body: JSON.stringify(payload)
  })
  if (!response.ok || !response.body) {
    callbacks.onError?.(new Error('流式请求失败'))
    return
  }
  const reader = response.body.getReader()
  const decoder = new TextDecoder('utf-8')
  let buffer = ''
  while (true) {
    const { done, value } = await reader.read()
    if (done) {
      break
    }
    buffer += decoder.decode(value, { stream: true })
    const lines = buffer.split('\n')
    buffer = lines.pop() || ''
    for (const line of lines) {
      const trimmed = line.trim()
      if (!trimmed.startsWith('data:')) {
        continue
      }
      const data = trimmed.slice(5)
      if (data) {
        callbacks.onChunk(data)
      }
    }
  }
  callbacks.onDone?.()
}