/**
 * 构建美团跳转 URL。
 *
 * - 若后端提供了具体酒店 URL（meituanUrl）则直达该酒店
 * - PC 端：跳美团 PC 版综合搜索（带酒店名关键词），可在搜索结果中点进具体酒店
 * - 移动端：跳美团 H5 酒店搜索（带关键词）
 *
 * 之前统一用 i.meituan.com 的 H5 页面，PC 端打开会拉伸全宽且体验差。
 */
export function buildMeituanUrl(hotel: { name: string; meituanUrl?: string }): string {
  if (hotel.meituanUrl) return hotel.meituanUrl
  const name = encodeURIComponent(hotel.name)
  if (isPC()) {
    // 美团 PC 版综合搜索，带酒店名关键词，搜索结果可直达具体酒店
    return `https://www.meituan.com/s/${name}`
  }
  // 美团 H5 酒店搜索，带关键词
  return `https://i.meituan.com/awp/h5/hotel/search/search.html?q=${name}`
}

/** 判断是否为 PC 端（宽屏 + 非移动 UA） */
function isPC(): boolean {
  return window.innerWidth > 768 && !/Mobile|Android|iPhone|iPad/i.test(navigator.userAgent)
}
