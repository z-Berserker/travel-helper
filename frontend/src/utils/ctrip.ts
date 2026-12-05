/**
 * 构建携程酒店跳转 URL。
 *
 * 两级策略：
 *   1. 后端 meituanUrl 若是携程详情页（/hotels/<hotelId>.html，由
 *      scripts/fetch_ctrip_ids.js / fetch_ctrip_ids_more.js 反查携程公开联想接口，
 *      并对详情页标题做二次校验），直接打开该酒店详情页 —— 真正"直达对应酒店"。
 *      目前 2615 家中 2008 家已有 ID。
 *   2. 其余 607 家（携程联想接口查不到的中小旅馆/公寓）打开携程 H5 搜索结果页，
 *      关键词带"城市+店名"，实测 200 且能直接看到同城候选。
 *
 * 携程详情页格式（实测 200，标题即酒店名）：
 *   https://hotels.ctrip.com/hotels/419302.html
 * 携程 H5 搜索结果页（实测 200，关键词生效）：
 *   https://m.ctrip.com/webapp/hotels/hotelsearch/list?keyword=杭州西湖国宾馆
 */
export function buildCtripUrl(hotel: { name: string; city?: string; meituanUrl?: string }): string {
  // 有核对过的携程详情页 ID，优先直达
  const direct = detailUrl(hotel.meituanUrl)
  if (direct) return direct
  // 后端已经存了带城市关键词的搜索深链，直接复用
  if (hotel.meituanUrl && /ctrip\.com\/.*hotelsearch\/list\?.*keyword=/.test(hotel.meituanUrl)) {
    return hotel.meituanUrl
  }
  // 兜底：自己拼"城市+店名"的搜索结果页
  const keyword = hotel.name
    ? (hotel.city && !hotel.name.startsWith(hotel.city) ? hotel.city + hotel.name : hotel.name)
    : (hotel.city ? hotel.city + '酒店' : '')
  return `https://m.ctrip.com/webapp/hotels/hotelsearch/list?keyword=${encodeURIComponent(keyword)}`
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

