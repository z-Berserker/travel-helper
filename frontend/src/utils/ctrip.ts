/**
 * 构建携程酒店跳转 URL。
 *
 * 两级策略：
 *   1. 后端 meituanUrl 若是携程详情页（/hotels/<hotelId>.html，由
 *      scripts/fetch_ctrip_ids.js 反查携程公开联想接口得到，并经详情页标题校验），
 *      直接打开该酒店详情页 —— 真正"直达对应酒店"。目前 255 家中 211 家已有 ID。
 *   2. 否则回退到携程 H5 搜索页，由用户自行搜索（关键词实测不预填，诚实导流）。
 *
 * 携程详情页格式（实测 200，标题即酒店名）：
 *   https://hotels.ctrip.com/hotels/419302.html
 * 携程 H5 搜索页（实测 200，但关键词不预填）：
 *   https://m.ctrip.com/webapp/hotels/hotelsearch/search?keyword=xxx&redirectSearch=1
 */
export function buildCtripUrl(hotel: { name: string; city?: string; meituanUrl?: string }): string {
  // 有核对过的携程详情页 ID，优先直达
  const direct = detailUrl(hotel.meituanUrl)
  if (direct) return direct
  // 回退：搜索页
  const keyword = hotel.name || (hotel.city ? hotel.city + '酒店' : '')
  return `https://m.ctrip.com/webapp/hotels/hotelsearch/search?keyword=${encodeURIComponent(keyword)}&redirectSearch=1`
}

/** 判断后端链接是否为携程酒店详情页；是则返回规范化的短链，否则 null */
function detailUrl(url?: string): string | null {
  if (!url) return null
  // 形式一：https://hotels.ctrip.com/hotels/<id>.html
  let m = url.match(/^https?:\/\/(?:hotels\.)?ctrip\.com\/hotels\/(\d+)\.html/)
  if (m) return `https://hotels.ctrip.com/hotels/${m[1]}.html`
  // 形式二：https://hotels.ctrip.com/hotels/detail/?...&hotelId=<id>&...
  m = url.match(/^https?:\/\/(?:hotels\.)?ctrip\.com\/hotels\/detail\/?\?[^ ]*?\bhotelId=(\d+)/i)
  if (m) return `https://hotels.ctrip.com/hotels/${m[1]}.html`
  return null
}

