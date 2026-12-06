/**
 * 轻量 Markdown 解析器。
 *
 * 目的：AI 返回的行程/问答是 Markdown（`**第1天：**`、`- **景点**：`、`## 标题`），
 * 直接塞进模板会把 `**` `##` `-` 全部暴露给用户。这里把它解析成结构化数据，
 * 交给 Vue 模板渲染成标题 / 段落 / 列表，而不是用 v-html（避免 XSS 风险），
 * 也不引入第三方 markdown 库。
 *
 * 只覆盖实际会出现的语法：
 *   - 标题 `#`~`######`
 *   - 无序列表 `-` `*` `•`，有序列表 `1.` `1、` `1)`
 *   - 行内加粗 `**x**`、行内代码 `` `x` ``、斜体 `*x*`
 *   - 分隔线 `---` `***` `___`（直接忽略）
 *   - 表格行 `| a | b |`（降级成 "a · b" 一行）
 */

export interface InlineToken {
  text: string
  bold?: boolean
  code?: boolean
}

/** 归一化的渲染块：字段齐全，模板里不需要做联合类型收窄 */
export interface MdBlock {
  type: 'heading' | 'paragraph' | 'list'
  /** 仅 heading 有效，1~6 */
  level: number
  /** 仅 list 有效 */
  ordered: boolean
  /** heading / paragraph 的行内片段 */
  tokens: InlineToken[]
  /** list 的每一项的行内片段 */
  items: InlineToken[][]
}

const INLINE_RE = /\*\*([\s\S]+?)\*\*|`([^`]+)`|\*([^*\n]+)\*/g

/** 解析行内标记（加粗 / 代码 / 斜体） */
export function parseInline(src: string): InlineToken[] {
  const text = String(src || '')
  const out: InlineToken[] = []
  let last = 0
  INLINE_RE.lastIndex = 0
  let m: RegExpExecArray | null = INLINE_RE.exec(text)
  while (m) {
    if (m.index > last) out.push({ text: text.slice(last, m.index) })
    if (m[1] !== undefined) out.push({ text: m[1], bold: true })
    else if (m[2] !== undefined) out.push({ text: m[2], code: true })
    else if (m[3] !== undefined) out.push({ text: m[3] })
    last = m.index + m[0].length
    m = INLINE_RE.exec(text)
  }
  if (last < text.length) out.push({ text: text.slice(last) })
  return out.filter((t) => t.text !== '')
}

/** 去掉所有 Markdown 标记，返回纯文本（用于卡片摘要、标题等） */
export function stripMarkdown(src: string): string {
  return String(src || '')
    .replace(/`([^`]+)`/g, '$1')
    .replace(/\*\*([^*\n]+)\*\*/g, '$1')
    .replace(/(^|\s)\*([^*\n]+)\*/g, '$1$2')
    .replace(/^\s*#{1,6}\s*/gm, '')
    .replace(/^\s*>\s?/gm, '')
    .trim()
}

/** 通用块解析：给 AI 聊天气泡用 */
export function parseBlocks(src: string): MdBlock[] {
  const blocks: MdBlock[] = []
  const lines = String(src || '').split(/\r?\n/)
  let para: string[] = []
  let list: { ordered: boolean; items: string[] } | null = null

  const blank = () =>
    Object.assign({ level: 0, ordered: false, tokens: [] as InlineToken[], items: [] as InlineToken[][] })

  const flushPara = () => {
    if (!para.length) return
    const text = para.join(' ').trim()
    para = []
    if (text) blocks.push({ ...blank(), type: 'paragraph', tokens: parseInline(text) })
  }

  const flushList = () => {
    if (!list) return
    const { ordered, items } = list
    list = null
    if (items.length) {
      blocks.push({ ...blank(), type: 'list', ordered, items: items.map(parseInline) })
    }
  }

  for (const raw of lines) {
    const line = raw.replace(/\s+$/, '')
    const t = line.trim()
    if (!t) {
      flushPara()
      flushList()
      continue
    }
    // 分隔线
    if (/^(-{3,}|\*{3,}|_{3,})$/.test(t)) {
      flushPara()
      flushList()
      continue
    }
    // 标题
    const h = t.match(/^(#{1,6})\s+(.*)$/)
    if (h) {
      flushPara()
      flushList()
      blocks.push({ ...blank(), type: 'heading', level: h[1].length, tokens: parseInline(h[2].trim()) })
      continue
    }
    // 无序列表
    const ul = t.match(/^[-*•]\s+(.*)$/)
    if (ul) {
      flushPara()
      if (!list || list.ordered) {
        flushList()
        list = { ordered: false, items: [] }
      }
      list.items.push(ul[1])
      continue
    }
    // 有序列表
    const ol = t.match(/^\d+[.、)]\s+(.*)$/)
    if (ol) {
      flushPara()
      if (!list || !list.ordered) {
        flushList()
        list = { ordered: true, items: [] }
      }
      list.items.push(ol[1])
      continue
    }
    // 表格行：降级成一行文本
    if (/^\|.*\|$/.test(t)) {
      flushPara()
      flushList()
      const cells = t.split('|').map((s) => s.trim()).filter(Boolean)
      if (!cells.length) continue
      if (cells.every((c) => /^[-: ]*$/.test(c))) continue
      blocks.push({ ...blank(), type: 'paragraph', tokens: parseInline(cells.join(' · ')) })
      continue
    }
    flushList()
    para.push(t)
  }

  flushPara()
  flushList()
  return blocks
}

/* ============================================================
 * 行程专用解析
 * ========================================================== */

export interface DayItem {
  label: string
  text: string
}

export interface ItineraryDay {
  /** AI 里写的天数序号，缺失时为 0（展示用 index+1） */
  dayNo: number
  /** 天标题，如 "广州→西安/渭南→华山（渭南华阴市）" */
  title: string
  /** 景点 / 餐饮 / 交通 / 费用 / 提示 等结构化条目 */
  items: DayItem[]
  /** 没有标签的正文段落 */
  notes: string[]
  /** 卡片上显示的一句话摘要（已去标记） */
  summary: string
}

export interface Itinerary {
  /** 开头叙述（"3天跨广州—渭南..."） */
  lead: string[]
  days: ItineraryDay[]
  /** 总预算 / 预订清单等收尾 */
  tail: string[]
}

const CN_NUM: Record<string, number> = {
  一: 1, 二: 2, 三: 3, 四: 4, 五: 5, 六: 6, 七: 7, 八: 8, 九: 9, 十: 10,
}

function toDayNumber(s: string): number {
  if (/^\d+$/.test(s)) return Number(s)
  if (CN_NUM[s]) return CN_NUM[s]
  const ten = s.match(/^十([一二三四五六七八九])$/)
  if (ten) return 10 + (CN_NUM[ten[1]] || 0)
  const tens = s.match(/^([一二三四五六七八九])十([一二三四五六七八九])?$/)
  if (tens) return (CN_NUM[tens[1]] || 0) * 10 + (tens[2] ? CN_NUM[tens[2]] : 0)
  return 0
}

/** 条目标签图标 */
const ICON_RULES: [RegExp, string][] = [
  [/景点|景区|打卡|游玩|门票/, '📍'],
  [/上午|早上|早晨/, '🌅'],
  [/中午|午餐/, '☀️'],
  [/下午/, '🌇'],
  [/傍晚/, '🌆'],
  [/晚上|晚餐|夜/, '🌙'],
  [/餐饮|美食|吃/, '🍽️'],
  [/交通|出行|航班|高铁|车/, '🚄'],
  [/住宿|酒店|入住/, '🏨'],
  [/费用|预算|花费/, '💰'],
  [/提示|注意|建议|贴士/, '💡'],
]

export function itemIcon(label: string): string {
  for (const [re, icon] of ICON_RULES) {
    if (re.test(label)) return icon
  }
  return '•'
}

/** 收尾段落的标签（出现即结束当前天，归入 tail） */
const TAIL_LABEL_RE = /^(总预算|总费用|预算|费用合计|小结|总结|备注|预订清单|预订|温馨提示|注意事项)$/

/** 行首装饰（emoji、图标、序号符号）——AI 常写 "🗓️ 第一天：..." "✅ 第1天" */
const LEAD_DECOR_RE = /^[\s\u{1F000}-\u{1FAFF}\u{2600}-\u{27BF}\u{2B00}-\u{2BFF}\u{2190}-\u{21FF}\u{FE0F}\u200D]+/u

/** 天标题：第1天 / 第 一 天 / Day 1 / D1 */
const DAY_HEAD_RES: RegExp[] = [
  /^第\s*([0-9]{1,2}|[一二三四五六七八九十]{1,3})\s*[天日]\s*(.*)$/,
  /^(?:Day|DAY|day)\s*([0-9]{1,2})\b\s*(.*)$/,
  /^D\s*([0-9]{1,2})\b\s*(.*)$/,
]

/** 去掉行首装饰 + 行内加粗等标记，得到用于判断的纯文本 */
function cleanLine(raw: string): string {
  let s = raw.replace(/\s+$/, '').trim()
  s = s.replace(LEAD_DECOR_RE, '')
  s = s.replace(/^#{1,6}\s*/, '').replace(/^>\s?/, '')
  s = s.replace(/^\d+[.、)]\s+/, '').replace(/^[-*•]\s+/, '')
  return stripMarkdown(s).replace(/\s+/g, ' ').trim()
}

/**
 * 判断一行是不是「第X天」标题。
 * 标题一般较短、不含句号；长句里的“第一天上午……”仍按正文处理。
 */
function matchDayHead(line: string): { dayNo: number; title: string } | null {
  for (const re of DAY_HEAD_RES) {
    const m = line.match(re)
    if (!m) continue
    const rest = (m[2] || '')
      .replace(/^[（(][^)）]*[)）]/, '')
      .replace(/^[：:、.·\-—|｜\/，,\s]+/, '')
      .replace(/[：:、.·\-—|｜\/，,\s]+$/, '')
      .trim()
    if (line.length > 56 || /[。；;]/.test(rest)) return null
    return { dayNo: toDayNumber(m[1]), title: rest }
  }
  return null
}

/**
 * 把 AI 的 Markdown 行程解析成「开头叙述 + 按天条目 + 结尾汇总」。
 * 兼容这些写法：
 *   `**第1天：广州→西安**` / `## 第1天` / `第 1 天 · 广州` / `1. 第1天`
 *   `- **景点**：华山...` / `• 交通：...` / `上午：...`
 */
export function parseItinerary(src: string): Itinerary {
  const lead: string[] = []
  const days: ItineraryDay[] = []
  const tail: string[] = []
  let cur: ItineraryDay | null = null

  const pushLoose = (s: string) => {
    if (cur) cur.notes.push(s)
    else if (days.length) tail.push(s)
    else lead.push(s)
  }

  for (const raw of String(src || '').split(/\r?\n/)) {
    if (!raw.trim()) continue
    let line = raw.replace(/\s+$/, '').trim()
    line = line.replace(/^#{1,6}\s*/, '').replace(/^>\s?/, '')
    if (/^(-{3,}|\*{3,}|_{3,})$/.test(line)) continue

    // 表格行降级
    if (/^\|.*\|$/.test(line)) {
      const cells = line.split('|').map((s) => s.trim()).filter(Boolean)
      if (!cells.length || cells.every((c) => /^[-: ]*$/.test(c))) continue
      line = cells.join(' · ')
    }

    const plain = cleanLine(line)
    if (!plain) continue

    // 1) 天标题
    const dm = matchDayHead(plain)
    if (dm) {
      cur = { dayNo: dm.dayNo, title: dm.title, items: [], notes: [], summary: '' }
      days.push(cur)
      continue
    }

    // 1.5) 独立的收尾小标题（"## 总预算"）——直接结束当前天
    if (TAIL_LABEL_RE.test(plain)) {
      cur = null
      tail.push(plain)
      continue
    }

    // 2) "标签：内容" 形式
    const kv = plain.match(/^([^：:]{2,8})\s*[：:]\s*([\s\S]+)$/)
    if (kv) {
      const label = kv[1].trim()
      const text = kv[2].trim()
      if (TAIL_LABEL_RE.test(label)) {
        cur = null
        tail.push(`${label}：${text}`)
        continue
      }
      if (cur && label.length <= 8 && !/[，,。；;、]/.test(label)) {
        cur.items.push({ label, text })
        continue
      }
    }

    // 3) 普通段落
    pushLoose(plain)
  }

  // 兜底：整段文字里其实带了「第X天」但没被识别成标题（例如写在同一行/带长前缀），
  // 按「第X天」切片重建，保证右侧「第一天 / 第二天…」永远能出来。
  if (!days.length) {
    const recovered = splitByDayMarks(String(src || ''))
    if (recovered.days.length) return recovered
  }

  // 摘要：优先"景点"条目，其次第一段正文
  for (const d of days) {
    const star = d.items.find((i) => /景点|游玩|打卡/.test(i.label))
    const base = (star ? star.text : d.notes[0] || d.title || '')
      .replace(/^[，,、。：:；;\s]+/, '')
      .trim()
    d.summary = base.length > 70 ? base.slice(0, 70) + '…' : base
  }

  return { lead, days, tail }
}

/** 整段兜底切片：按「第X天 / Day X」把原文切块，再逐块解析 */
function splitByDayMarks(src: string): Itinerary {
  const text = String(src || '')
  const markRe = /第\s*([0-9]{1,2}|[一二三四五六七八九十]{1,3})\s*[天日]|(?:Day|DAY)\s*([0-9]{1,2})\b/g
  const marks: { index: number; dayNo: number }[] = []
  let m: RegExpExecArray | null = markRe.exec(text)
  while (m) {
    marks.push({ index: m.index, dayNo: toDayNumber(m[1] || m[2] || '') })
    m = markRe.exec(text)
  }
  if (!marks.length) return { lead: [], days: [], tail: [] }

  const lead: string[] = []
  const days: ItineraryDay[] = []
  const tail: string[] = []
  const before = text.slice(0, marks[0].index).trim()
  if (before) lead.push(...before.split(/\r?\n/).map(cleanLine).filter(Boolean))

  marks.forEach((mark, i) => {
    const end = i + 1 < marks.length ? marks[i + 1].index : text.length
    const chunk = text.slice(mark.index, end)
    const lines = chunk.split(/\r?\n/).map((l) => cleanLine(l)).filter(Boolean)
    if (!lines.length) return
    const head = lines[0].replace(/^第\s*(?:[0-9]{1,2}|[一二三四五六七八九十]{1,3})\s*[天日]/, '').replace(/^(?:Day|DAY)\s*[0-9]{1,2}\b/i, '')
    const cur: ItineraryDay = {
      dayNo: mark.dayNo,
      title: head.replace(/^[：:、.·\-—|｜\/，,\s]+/, '').trim().slice(0, 40),
      items: [],
      notes: [],
      summary: '',
    }
    for (const line of lines.slice(1)) {
      const kv = line.match(/^([^：:]{2,8})\s*[：:]\s*([\s\S]+)$/)
      if (kv && kv[1].length <= 8 && !/[，,。；;、]/.test(kv[1])) {
        cur.items.push({ label: kv[1].trim(), text: kv[2].trim() })
      } else {
        cur.notes.push(line)
      }
    }
    const base = (cur.items[0]?.text || cur.notes[0] || cur.title || '').trim()
    cur.summary = base.length > 70 ? base.slice(0, 70) + '…' : base
    days.push(cur)
  })

  return { lead, days, tail }
}
