/**
 * 构建美团跳转 URL + 窗口参数。
 *
 * 实测（2026-12-05）：
 *   - www.meituan.com/s/{关键词} → 404
 *   - hotel.meituan.com → 403
 *   - i.meituan.com/awp/h5/hotel/search/search.html → 200，唯一稳定可达入口
 *   但该 H5 页不会预填 q / keyword 关键词，打开后是通用搜索页，需用户自行输入酒店名。
 *
 * 因此统一跳 H5 搜索页。PC 端通过 window.open 限制窗口宽度（480px）模拟手机屏，
 * 避免 H5 页面在宽屏浏览器里被拉伸。
 */
export function buildMeituanUrl(hotel: { name: string; meituanUrl?: string }): string {
  if (hotel.meituanUrl) return hotel.meituanUrl
  return `https://i.meituan.com/awp/h5/hotel/search/search.html?q=${encodeURIComponent(hotel.name)}`
}

/** 返回 window.open 的窗口参数：PC 端开窄窗口模拟手机，移动端正常新标签 */
export function meituanWindowFeatures(): string {
  if (isPC()) {
    // PC 端：480px 窄窗口，H5 页面按移动版式渲染不拉伸
    return 'width=480,height=854,left=200,top=50,noopener'
  }
  return 'noopener'
}

/** 判断是否为 PC 端（宽屏 + 非移动 UA） */
function isPC(): boolean {
  return window.innerWidth > 768 && !/Mobile|Android|iPhone|iPad/i.test(navigator.userAgent)
}
