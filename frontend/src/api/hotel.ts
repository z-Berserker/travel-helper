import request, { type ApiResult } from '@/utils/request'

export interface Hotel {
  id: number
  name: string
  city: string
  address?: string
  star?: number
  price: number
  originalPrice?: number
  coverImage?: string
  coverImageSigned?: string
  description?: string
  phone?: string
  rating?: number
  sales?: number
  meituanUrl?: string
  tags?: string
  distance?: number
  facilities?: string
  lat?: number
  lng?: number
  commentCount?: number
  score?: number
  createTime?: string
}

export interface HotelPriceCalendar {
  id: number
  hotelId: number
  priceDate: string
  price: number
  stock: number
  isWeekend: number
}

export interface HotelReview {
  id: number
  hotelId: number
  userName: string
  rating: number
  content: string
  createTime?: string
}

export interface HotelDetail {
  hotel: Hotel
  priceCalendar: HotelPriceCalendar[]
  reviews: HotelReview[]
}

/** 性价比推荐排行 */
export function recommend(params: { city?: string; cities?: string; keyword?: string; limit?: number }) {
  return request.get<unknown, ApiResult<Hotel[]>>('/hotels/recommend', { params })
}

/** 有酒店的城市列表 */
export function listCities() {
  return request.get<unknown, ApiResult<string[]>>('/hotels/cities')
}

/** 分页查询 */
export function listHotels(params: {
  page?: number
  size?: number
  city?: string
  /** 逗号分隔的城市集合：选省份时由前端展开为全省城市 */
  cities?: string
  keyword?: string
  minPrice?: number
  maxPrice?: number
}) {
  return request.get<unknown, ApiResult<{ records: Hotel[]; total: number; page: number; size: number }>>(
    '/hotels',
    { params }
  )
}

/** 酒店详情（含价格日历+评论） */
export function getHotelDetail(id: number) {
  return request.get<unknown, ApiResult<HotelDetail>>(`/hotels/${id}`)
}

/** 价格日历 */
export function getPriceCalendar(id: number, days = 30) {
  return request.get<unknown, ApiResult<HotelPriceCalendar[]>>(`/hotels/${id}/prices`, { params: { days } })
}

/** 评论列表 */
export function listReviews(id: number) {
  return request.get<unknown, ApiResult<HotelReview[]>>(`/hotels/${id}/reviews`)
}

/** 添加评论 */
export function addReview(id: number, data: { userName: string; rating: number; content: string }) {
  return request.post<unknown, ApiResult<HotelReview>>(`/hotels/${id}/reviews`, data)
}

/** 实时反查携程详情页直链（后端按名称+城市调携程联想接口匹配，结果缓存） */
export function getCtripLink(id: number) {
  return request.get<unknown, ApiResult<{ url: string }>>(`/hotels/${id}/ctrip-link`)
}
