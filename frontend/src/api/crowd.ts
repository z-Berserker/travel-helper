import request, { type ApiResult } from '@/utils/request'

export interface CrowdHourData {
  hour: number
  count: number
  level: string
  weather: string
  temperature: number
}

export interface CurrentCrowd {
  count: number
  level: string
  capacity: number
  utilization: number
  weather?: string
  temperature?: number
}

export interface CrowdForecast {
  bestHourStart: number
  bestHourEnd: number
  expectedLevel: string
  recommendation: string
  confidence: number
}

export interface TrendData {
  date: string
  maxCount: number
}

export function getDailyCrowd(attractionId: number, date?: string) {
  return request.get<unknown, ApiResult<CrowdHourData[]>>(`/crowd/${attractionId}/daily`, { params: { date } })
}

export function getCurrentCrowd(attractionId: number) {
  return request.get<unknown, ApiResult<CurrentCrowd>>(`/crowd/${attractionId}/current`)
}

export function getWeekTrend(attractionId: number) {
  return request.get<unknown, ApiResult<TrendData[]>>(`/crowd/${attractionId}/trend`)
}

export function getForecast(attractionId: number, date?: string) {
  return request.get<unknown, ApiResult<CrowdForecast>>(`/crowd/${attractionId}/forecast`, { params: { date } })
}

export function getHeatmap(city?: string) {
  return request.get<unknown, ApiResult<{ attractionId: number; count: number; level: string }[]>>('/crowd/heatmap', { params: { city } })
}
