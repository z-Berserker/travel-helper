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

export interface CrowdAlert {
  attractionId: number
  name: string
  city: string
  hour: number
  count: number
  capacity: number
  utilization: number
  level: string
}

/** 人流预警列表（利用率超阈值或 high/peak） */
export function getCrowdAlerts() {
  return request.get<unknown, ApiResult<CrowdAlert[]>>('/crowd/alerts')
}

export interface HeatmapMatrix {
  date: string
  attractions: string[]
  hours: number[]
  matrix: number[][]
}

/** 景区 × 24小时 人流热力矩阵 */
export function getHeatmapMatrix() {
  return request.get<unknown, ApiResult<HeatmapMatrix>>('/crowd/heatmap-matrix')
}
