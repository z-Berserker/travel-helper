/**
 * 解析 AI 行程规划原文中的「## 地图点」清单。
 * AI 输出格式（SystemPrompts 约定）：
 *   ## 地图点
 *   第1天：地点A，地点B，地点C
 *   第2天：…
 * 返回 { 天序号: [地点...] }，供"行程地图"按天连线/总览串线。
 */

const CN_NUM: Record<string, number> = { 一: 1, 二: 2, 三: 3, 四: 4, 五: 5, 六: 6, 七: 7, 八: 8, 九: 9, 十: 10 }

function toDayNum(t: string): number {
  if (/^\d+$/.test(t)) return Number(t)
  return CN_NUM[t] || 0
}

/** 解析「## 地图点」段 → { 天序号: [具体地点...] }（无该段返回空对象） */
export function parsePlanMapPoints(text: string): Record<number, string[]> {
  const out: Record<number, string[]> = {}
  if (!text) return out
  const i = text.indexOf('地图点')
  const seg = i >= 0 ? text.slice(i) : text
  const re = /第\s*([0-9一二三四五六七八九十]+)\s*天\s*[：:]\s*([^\n]+)/g
  let m: RegExpExecArray | null
  while ((m = re.exec(seg)) !== null) {
    const n = toDayNum(m[1])
    if (!n) continue
    const names = m[2]
      .split(/[，,、→>|/·+]/)
      .map((s) => s.replace(/^[\s\-*•·|]+/, '').replace(/[\s。.!！]+$/, '').trim())
      .filter((s) => s.length >= 2 && s.length <= 20 && !/(上午|下午|中午|傍晚|晚上|高铁|入住|午餐|晚餐|景点|交通|费用|提示|巴士|地铁|参考|人均|预算|拍照|避坑)/.test(s))
    const uniq = Array.from(new Set(names)).slice(0, 6)
    if (uniq.length) out[n] = uniq
  }
  return out
}
