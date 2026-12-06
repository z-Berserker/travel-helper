import request, { type ApiResult } from '@/utils/request'

export interface Trip {
  id: number; title: string; city?: string; startDate?: string; endDate?: string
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

export function myTrips(userName: string) {
  return request.get<unknown, ApiResult<Trip[]>>('/trips/my', { params: { userName } })
}

export function joinTrip(shareCode: string, userName: string) {
  return request.post<unknown, ApiResult<Trip>>('/trips/join', { shareCode, userName })
}

export function addItem(tripId: number, data: Partial<TripItem>) {
  return request.post<unknown, ApiResult<TripItem>>(`/trips/${tripId}/items`, data)
}

export function vote(tripId: number, data: { itemId: number; userName: string; voteType: string; comment?: string }) {
  return request.post<unknown, ApiResult<TripVote>>(`/trips/${tripId}/vote`, data)
}

export function sendChat(tripId: number, userName: string, message: string) {
  return request.post<unknown, ApiResult<TripChat>>(`/trips/${tripId}/chat`, { userName, message })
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
