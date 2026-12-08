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

/** 一键清空当前用户全部历史会话，返回删除的会话数 */
export function clearSessions() {
  return request.delete<unknown, ApiResult<number>>('/ai/sessions')
}

export interface StreamCallbacks {
  onChunk: (chunk: string) => void
  onDone?: () => void
  onError?: (error: Error) => void
}

/** 用户主动停止标记 */
let userStopped = false

/** 中止当前生成（供“停止”按钮使用） */
export function abortChat() {
  userStopped = true
}

/**
 * 取完整回答（非流式）。
 *
 * 说明：百度/Spring 的 SSE 在分块时会拆散换行，导致前端拼出来的文本丢失 \n，
 * Markdown 无法分行、表格/标题全部失效（表现为一堆 ##、|、├─ 原始符号）。
 * 这里直接用非流式接口拿到完整 answer（保留真实换行），保证 Markdown 正常渲染。
 */
async function fetchAnswer(payload: { sessionId?: number | null; message: string }): Promise<string> {
  const token = localStorage.getItem('wenlv_token')
  const res = await fetch('/api/v1/ai/chat', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {})
    },
    body: JSON.stringify({ sessionId: payload.sessionId ?? null, message: payload.message }),
    // 生成完整行程可达 1~2 分钟；设上限防止请求无限挂起导致调用方永远收不到回调
    signal: AbortSignal.timeout(180000)
  })
  if (res.status === 401) throw new Error('登录已过期，请刷新页面重新登录')
  if (!res.ok) throw new Error(`AI 服务异常（HTTP ${res.status}）`)
  const body = await res.json()
  if (body.code !== 0) throw new Error(body.msg || 'AI 服务异常')
  return body.data?.answer || ''
}

export async function chatStream(
  payload: { sessionId?: number | null; message: string },
  callbacks: StreamCallbacks
): Promise<void> {
  userStopped = false
  try {
    const answer = await fetchAnswer(payload)
    if (userStopped) {
      callbacks.onDone?.()
      return
    }
    if (answer) {
      callbacks.onChunk(answer)
      callbacks.onDone?.()
    } else {
      callbacks.onError?.(new Error('AI 服务无返回'))
    }
  } catch (e) {
    callbacks.onError?.(e instanceof Error ? e : new Error('AI 对话失败'))
  }
}