/**
 * 解析 AI 行程规划原文中的「## 地图点」清单与每天的城市归属。
 * AI 输出格式（SystemPrompts 约定）：
 *   ## 地图点
 *   第1天：地点A，地点B，地点C
 *   第2天：…
 * 返回 { 天序号: [地点...] }，供"行程地图"按天连线/总览串线。
 *
 * 城市上下文（dayCities / pointCities）用于地图地理编码：
 * 跨城行程（如 长沙→上饶→哈尔滨→漠河）里，第 6 天的「最北邮局」必须在漠河打点，
 * 不能拿行程主城市做地理编码落点（否则会飘到错误城市）。
 */

const CN_NUM: Record<string, number> = { 一: 1, 二: 2, 三: 3, 四: 4, 五: 5, 六: 6, 七: 7, 八: 8, 九: 9, 十: 10 }

function toDayNum(t: string): number {
  if (/^\d+$/.test(t)) return Number(t)
  return CN_NUM[t] || 0
}

export interface PlanMapData {
  /** 天序号 → 当天「地图点」地点名清单 */
  points: Record<number, string[]>
  /** 地点名 → 名称里「（XX）」括号给出的城市提示（如「北极村旅游区（漠河）」→ 漠河） */
  pointCities: Record<string, string>
  /** 天序号 → 当天城市上下文（优先级：住宿行 > 括号提示 > 大交通箭头/飞抵） */
  dayCities: Record<number, string>
}

/** 括号提示/交通 token 清洗后命中这些词 → 不是城市名 */
const CITY_STOP_RE =
  /(参考|人均|可选|建议|视情况|门票|免费|排队|拍照|必吃|必逛|住宿|备注|注意|预约|天气|穿衣|贴士|预算|分钟|小时|车程|步行|打车|地铁|公交|出租车|飞机|航班|高铁|火车|动车|大巴|机场|车站|东站|西站|南站|北站|返程|出发|途中|车上|过夜|休息|自由活动|集合|全天|半天|上午|下午|中午|傍晚|晚上|早上|酒店|宾馆|民宿|客栈|青旅|市区|周边|附近|景区|景点|美食|小吃|晚餐|午餐|早餐)/

/** 城市候选清洗：去括号尾巴、去交通/行政区后缀词 */
function cleanCityToken(raw: string): string {
  return (raw || '')
    .split(/[（(]/)[0]
    .replace(/[\s。.！!，,、;；:：]/g, '')
    .replace(/(航班号|航班|高铁|火车|动车|城际|大巴|包车|自驾|专线|机场|车站|返回|返程|抵达|到达|飞往|前往|路过|转乘|换乘|市区|地区|新区|郊区|一带|方向)/g, '')
    .trim()
}

/** 是否像一个城市/地名：纯中文 2-6 字、不在停用词表 */
function isPlaceLike(t: string): boolean {
  if (!t || t.length < 2 || t.length > 6) return false
  if (!/^[\u4e00-\u9fa5]+$/.test(t)) return false
  if (CITY_STOP_RE.test(t)) return false
  return true
}

/** 从一段文本里提取「住宿：XX」「A→B」「飞XX / 抵达XX」给出的城市候选（按出现顺序） */
function extractCityHints(segment: string): string[] {
  const out: string[] = []
  // 1) 住宿行：当天入住城市，最可靠
  const stay = segment.match(/住\s*宿\s*[:：]\s*([^，,。！？\n]+)/)
  if (stay) {
    const t = cleanCityToken(stay[1])
    if (isPlaceLike(t)) out.push(t)
  }
  // 2) 大交通箭头：哈尔滨→漠河航班 / 上饶→南昌/杭州高铁（取箭头右侧每个候选）
  const arrowRe = /([\u4e00-\u9fa5A-Za-z0-9]{2,10})\s*[→⇒>]\s*([\u4e00-\u9fa5A-Za-z0-9／/、]{2,14})/g
  let m: RegExpExecArray | null
  while ((m = arrowRe.exec(segment)) !== null) {
    for (const part of m[2].split(/[／/、]/)) {
      const t = cleanCityToken(part)
      if (isPlaceLike(t)) out.push(t)
    }
  }
  // 3) 飞/抵达句式：飞哈尔滨（参考）
  const flyRe = /(?:飞|抵达|到达|落地)\s*([\u4e00-\u9fa5]{2,8})/g
  while ((m = flyRe.exec(segment)) !== null) {
    const t = cleanCityToken(m[1])
    if (isPlaceLike(t)) out.push(t)
  }
  return out
}

/** 提取地点名里的「（XX）」括号城市提示（排除参考/人均等非地名） */
function bracketCity(name: string): string {
  const m = name.match(/[（(]([^（）()]{1,8})[）)]/)
  if (!m) return ''
  const t = cleanCityToken(m[1])
  return isPlaceLike(t) ? t : ''
}

/** 解析「## 地图点」段与全文分段 → 地点清单 + 城市上下文 */
export function parsePlanMapPoints(text: string): PlanMapData {
  const points: Record<number, string[]> = {}
  const pointCities: Record<string, string> = {}
  const dayCities: Record<number, string> = {}
  if (!text) return { points, pointCities, dayCities }

  // ---- 1. 地图点段：逐天解析地点 + 括号城市提示 ----
  const i = text.indexOf('地图点')
  const seg = i >= 0 ? text.slice(i) : ''
  const re = /第\s*([0-9一二三四五六七八九十]+)\s*天\s*[：:]\s*([^\n]+)/g
  let m: RegExpExecArray | null
  while ((m = re.exec(seg)) !== null) {
    const n = toDayNum(m[1])
    if (!n) continue
    const dayHint: string[] = []
    const names = m[2]
      .split(/[，,、→>|/·+]/)
      .map((s) => s.replace(/^[\s\-*•·|]+/, '').replace(/[\s。.!！]+$/, '').trim())
      .filter((s) => s.length >= 2 && s.length <= 20 && !/(上午|下午|中午|傍晚|晚上|高铁|入住|午餐|晚餐|景点|交通|费用|提示|巴士|地铁|参考|人均|预算|拍照|避坑)/.test(s))
    for (const raw of names) {
      const c = bracketCity(raw)
      if (c) {
        dayHint.push(c)
        const core = raw.replace(/[（(][^（）()]*[）)]/g, '').trim()
        if (core) pointCities[core] = c
        pointCities[raw] = c
      }
    }
    const uniq = Array.from(new Set(names)).slice(0, 6)
    if (uniq.length) {
      points[n] = uniq
      // 当天地图点里带括号城市 → 当天城市上下文的第一信号
      if (dayHint.length) dayCities[n] = dayHint[0]
    }
  }

  // ---- 2. 全文按「第X天」分段：住宿行 / 大交通箭头 / 飞抵句式 → 当天城市 ----
  const dayRe = /第\s*([0-9一二三四五六七八九十]+)\s*天/g
  const marks: { day: number; start: number; end: number }[] = []
  while ((m = dayRe.exec(text)) !== null) {
    const n = toDayNum(m[1])
    if (n) marks.push({ day: n, start: m.index, end: m.index + m[0].length })
  }
  for (let k = 0; k < marks.length; k++) {
    const n = marks[k].day
    const body = text.slice(marks[k].end, k + 1 < marks.length ? marks[k + 1].start : undefined)
    // 已有括号提示的城市优先（来自当天地图点）；否则用该天正文里第一个候选（住宿行最靠前、最可靠）
    if (dayCities[n]) continue
    const hints = extractCityHints(body)
    if (hints.length) dayCities[n] = hints[0]
  }
  return { points, pointCities, dayCities }
}
