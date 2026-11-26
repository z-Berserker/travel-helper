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
  score?: number
  createTime?: string
}

/** 性价比推荐排行 */
export function recommend(params: { city?: string; keyword?: string; limit?: number }) {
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
  keyword?: string
  minPrice?: number
  maxPrice?: number
}) {
  return request.get<unknown, ApiResult<{ records: Hotel[]; total: number; page: number; size: number }>>(
    '/hotels',
    { params }
  )
}

/** 酒店详情 */
export function getHotel(id: number) {
  return request.get<unknown, ApiResult<Hotel>>(`/hotels/${id}`)
}
