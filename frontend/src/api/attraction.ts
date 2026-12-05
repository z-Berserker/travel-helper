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