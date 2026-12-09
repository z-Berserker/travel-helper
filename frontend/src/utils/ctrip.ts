import { getCtripLink } from '@/api/hotel'

/**
 * 构建携程酒店跳转 URL。
 *
 * 策略只有一条：**只跳携程酒店详情页**。
 *
 * 后端 `meituanUrl` 由 sql/19（反查 hotelId）+ sql/21（规范化）写成
 * `https://hotels.ctrip.com/hotels/<hotelId>.html`。hotelId 来自携程公开联想接口，
 * 并经过「同城 + 坐标距离 + 名称相似度 + 详情页标题二次校验」四道筛选，
 * 点开就是这家酒店本身，能直接看房态和价格。
 *
 * 在携程上查不到对应门店的酒店，已在 sql/21 里整条删除，不会再出现在列表里。
 *
 * 历史做法（已废弃）：回退到 H5 搜索页 `/hotelsearch/list?keyword=城市+店名`。
 * 实测该页完全忽略 keyword 参数、固定渲染上海默认列表，用户点进去看到的是别的城市，
 * 属于坏链接，故不再使用。若真遇到没有详情页的酒店（仅后台手工新建时才可能），
 * 退到携程酒店频道首页，而不是拼一个假搜索链接。
 */
export function buildCtripUrl(hotel: { name: string; city?: string; meituanUrl?: string }): string {
  const detail = detailUrl(hotel.meituanUrl)
  if (detail) return detail
  // 旧数据（H5 搜索链接）无详情页 ID：searchpage/hotel.html 已是软 404，
  // 搜索列表页又不认 keyword，拼假链接只会更乱——退到携程酒店频道首页。
  // 正解是跑 scripts/fetch_ctrip_db.js 反查 hotelId 写库，跳详情页直链。
  return 'https://hotels.ctrip.com/'
}

/**
 * 打开携程酒店页（实时反查版，根治存量 ctrip_id 与酒店名称错位的问题）。
 * 流程：同步先开占位标签页（防弹窗拦截）→ 调后端 /hotels/{id}/ctrip-link
 * 按酒店名+城市实时匹配携程 hotelId → 占位页重定向到准确详情页。
 * 后端未匹配到时降级退回本地 meituanUrl 直链。
 */
export async function openCtripLink(hotel: { id: number; name: string; city?: string; meituanUrl?: string }): Promise<void> {
  // 同步开占位窗：异步反查后再 open 会被浏览器弹窗拦截
  const win = window.open('', '_blank')
  const fallback = buildCtripUrl(hotel)
  try {
    const res = await getCtripLink(hotel.id)
    const url = res.data?.url || fallback
    if (win) {
      win.location.href = url
      win.opener = null
    } else {
      window.location.href = url
    }
  } catch {
    // 反查接口异常：退回本地直链
    if (win) {
      win.location.href = fallback
      win.opener = null
    } else {
      window.location.href = fallback
    }
  }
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
