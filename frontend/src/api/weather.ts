import request, { type ApiResult } from '@/utils/request'

export interface WeatherCast {
  date: string
  week: string
  dayWeather: string
  nightWeather: string
  dayTemp: string
  nightTemp: string
  dayWind: string
  dayPower: string
}

export interface WeatherForecast {
  city: string
  adcode: string
  reportTime: string
  forecasts: WeatherCast[]
}

/** 天气图标映射 */
export function weatherIcon(name?: string): string {
  const icons: Record<string, string> = {
    晴: '☀️', 多云: '⛅', 阴: '☁️', 小雨: '🌦️', 中雨: '🌧️', 大雨: '🌧️',
    暴雨: '⛈️', 雷阵雨: '⛈️', 小雪: '🌨️', 中雪: '❄️', 大雪: '❄️', 雾: '🌫️', 霾: '🌫️'
  }
  if (!name) return '🌤️'
  for (const key of Object.keys(icons)) {
    if (name.includes(key)) return icons[key]
  }
  return '🌤️'
}

/** 城市天气预报（高德，未来 3~4 天） */
export function getWeather(city: string) {
  return request.get<unknown, ApiResult<WeatherForecast>>('/weather', { params: { city } })
}
