import request, { type ApiResult } from '@/utils/request'

export interface Attraction {
  id: number
  name: string
  city: string
  province?: string
  level?: string
  category?: string
  description?: string
  openTime?: string
  ticketPrice?: number
  latitude?: number
  longitude?: number
  coverImage?: string
  coverImageSigned?: string
  address?: string
  rating?: number
  heat?: number
  status?: number
}

export interface PageResult<T> {
  records: T[]
  total: number
  page: number
  size: number
}

export interface AttractionQuery {
  page: number
  size: number
  keyword?: string
  city?: string
  province?: string
  level?: string
  category?: string
  minPrice?: number
  maxPrice?: number
}

export function pageAttractions(params: AttractionQuery) {
  return request.get<unknown, ApiResult<PageResult<Attraction>>>('/attractions', { params })
}

export interface Region {
  province: string
  cities: string[]
}

export function getRegions() {
  return request.get<unknown, ApiResult<Region[]>>('/attractions/regions')
}

export interface CityStat {
  name: string
  value: number
}

export interface AttractionStats {
  total: number
  cities: number
  fiveA: number
  pricedCount: number
  avgPrice: string
  cityDistribution: CityStat[]
}

export function getAttractionStats() {
  return request.get<unknown, ApiResult<AttractionStats>>('/attractions/stats')
}

export function getAttraction(id: number | string) {
  return request.get<unknown, ApiResult<Attraction>>(`/attractions/${id}`)
}

export function createAttraction(data: Partial<Attraction>) {
  return request.post<unknown, ApiResult<Attraction>>('/attractions', data)
}

export function updateAttraction(id: number, data: Partial<Attraction>) {
  return request.put<unknown, ApiResult<Attraction>>(`/attractions/${id}`, data)
}

export function deleteAttraction(id: number) {
  return request.delete<unknown, ApiResult<null>>(`/attractions/${id}`)
}

/* ============ 景区评论 / 打卡足迹 ============ */

export interface AttractionReview {
  id: number
  attractionId: number
  userId?: number
  userName: string
  rating: number
  content: string
  createTime?: string
}

/** 景区评论列表 */
export function listAttractionReviews(id: number | string) {
  return request.get<unknown, ApiResult<AttractionReview[]>>(`/attractions/${id}/reviews`)
}

/** 发表景区评论（评分 0~5） */
export function addAttractionReview(id: number | string, data: { rating: number; content: string }) {
  return request.post<unknown, ApiResult<AttractionReview>>(`/attractions/${id}/reviews`, data)
}

export interface VisitItem {
  attractionId: number
  name: string
  city: string
  level?: string
  latitude?: number
  longitude?: number
  coverImage?: string
  visitDate?: string
}

export interface MyVisits {
  visits: VisitItem[]
  attractionIds: number[]
}

/** 打卡 */
export function checkinAttraction(id: number | string) {
  return request.post<unknown, ApiResult<{ id: number; attractionId: number }>>(`/attractions/${id}/checkin`)
}

/** 取消打卡 */
export function cancelCheckin(id: number | string) {
  return request.delete<unknown, ApiResult<null>>(`/attractions/${id}/checkin`)
}

/** 是否已打卡 */
export function hasCheckedIn(id: number | string) {
  return request.get<unknown, ApiResult<boolean>>(`/attractions/${id}/checkin`)
}

/** 我的足迹（含坐标，供足迹地图使用） */
export function myVisits() {
  return request.get<unknown, ApiResult<MyVisits>>('/attractions/visits/my')
}
/* ============ 附近景区（语音导览 GPS 围栏） ============ */

export interface NearbyAttraction extends Attraction {
  /** 与当前位置的球面距离（公里） */
  distanceKm: number
  coverImageSigned?: string
}

export interface IpLocation {
  city: string
  adcode: string
  latitude: number
  longitude: number
}

/** 高德 IP 定位兜底：浏览器原生定位不可用时获取城市级坐标 */
export function ipLocate() {
  return request.get<unknown, ApiResult<IpLocation>>('/location/ip')
}


/** 查询当前位置附近 radiusKm 公里内的景区，按距离从近到远排序 */
export function nearbyAttractions(params: {
  latitude: number
  longitude: number
  radiusKm?: number
  limit?: number
}) {
  return request.get<unknown, ApiResult<NearbyAttraction[]>>('/attractions/nearby', { params })
}