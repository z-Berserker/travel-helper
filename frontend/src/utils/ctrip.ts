/**
 * 构建携程酒店搜索跳转 URL。
 *
 * 实测（2026-12-05）：
 *   - www.ctrip.com → 302 到验证页；you.ctrip.com/hotel → 432 反爬
 *   - hotels.ctrip.com/hotels/list?keyword= → 首屏无关键词回显
 *   - m.ctrip.com/webapp/hotels/hotelsearch/search?keyword=xxx&redirectSearch=1 → 200，
 *     且 keyword 进入页面 __NEXT_DATA__.initialState.query，会触发搜索结果
 * PC 与移动端统一用这个 H5 地址（PC UA 下同样返回 200）。
 */
export function buildCtripUrl(hotel: { name: string; city?: string }): string {
  const keyword = hotel.name || (hotel.city ? hotel.city + '酒店' : '')
  return `https://m.ctrip.com/webapp/hotels/hotelsearch/search?keyword=${encodeURIComponent(keyword)}&redirectSearch=1`
}

/** 返回 window.open 的窗口参数：PC 端开窄窗口模拟手机，移动端正常新标签 */
export function ctripWindowFeatures(): string {
  return isPC() ? 'width=480,height=854,left=200,top=50,noopener' : 'noopener'
}

/** 判断是否为 PC 端（宽屏 + 非移动 UA） */
function isPC(): boolean {
  return window.innerWidth > 768 && !/Mobile|Android|iPhone|iPad/i.test(navigator.userAgent)
}
