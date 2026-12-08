import request, { type ApiResult } from '@/utils/request'

export interface Trip {
  id: number; title: string; city?: string; startDate?: string; endDate?: string
  /** AI 规划原文（Markdown），协作页用它展示"第一天该干嘛第二天该干嘛" */
  planMarkdown?: string
  creatorId?: number; creatorName?: string; shareCode: string; status: string
  maxMembers?: number; description?: string; createTime?: string
}

export interface TripItem {
  id: number; tripId: number; attractionId?: number; name: string; city?: string
  day: number; orderSeq: number; category: string; estimatedCost?: number; proposedBy?: string
}

export interface TripVote {
  id?: number; tripId: number; itemId: number; userName: string; voteType: string
  comment?: string; createTime?: string
}

export interface TripChat {
  id: number; tripId: number; userName: string; message: string; createTime?: string
}

export interface VoteStat {
  up: number; down: number; voters: string[]
}

export interface TripDetail {
  trip: Trip
  members: { id: number; userName: string; role: string; joinedTime: string }[]
  items: TripItem[]
  voteStats: Record<number, VoteStat>
}

export function createTrip(data: Partial<Trip>) {
  return request.post<unknown, ApiResult<Trip>>('/trips', data)
}

/** 更新行程（标题/城市/出发日期等） */
export function updateTrip(id: number, data: Partial<Trip>) {
  return request.put<unknown, ApiResult<Trip>>(`/trips/${id}`, data)
}

export function getTripDetail(id: number) {
  return request.get<unknown, ApiResult<TripDetail>>(`/trips/${id}`)
}

/** 我的行程：身份由服务端从 JWT 解析，不再传 userName */
export function myTrips() {
  return request.get<unknown, ApiResult<Trip[]>>('/trips/my')
}

/** 通过分享码加入行程：身份由服务端从 JWT 解析 */
export function joinTrip(shareCode: string) {
  return request.post<unknown, ApiResult<Trip>>('/trips/join', { shareCode })
}

export function addItem(tripId: number, data: Partial<TripItem>) {
  return request.post<unknown, ApiResult<TripItem>>(`/trips/${tripId}/items`, data)
}

export function vote(tripId: number, data: { itemId: number; voteType: string; comment?: string }) {
  return request.post<unknown, ApiResult<TripVote>>(`/trips/${tripId}/vote`, data)
}

export function sendChat(tripId: number, message: string) {
  return request.post<unknown, ApiResult<TripChat>>(`/trips/${tripId}/chat`, { message })
}

export function getChatHistory(tripId: number) {
  return request.get<unknown, ApiResult<TripChat[]>>(`/trips/${tripId}/chat`)
}

export function getConsensus(tripId: number) {
  return request.get<unknown, ApiResult<TripItem[]>>(`/trips/${tripId}/consensus`)
}

export function deleteTrip(id: number) {
  return request.delete<unknown, ApiResult<void>>(`/trips/${id}`)
}

export function deleteItem(tripId: number, itemId: number) {
  return request.delete<unknown, ApiResult<void>>(`/trips/${tripId}/items/${itemId}`)
}

export function resetVotes(tripId: number) {
  return request.delete<unknown, ApiResult<void>>(`/trips/${tripId}/votes`)
}
