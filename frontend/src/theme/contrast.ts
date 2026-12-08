/**
 * ContrastChecker · WCAG 相对亮度对比度计算
 * 用于风格定义校验与自定义主色可读性约束。
 */

export interface RgbColor {
  r: number
  g: number
  b: number
}

const HEX_PATTERN = /^#([0-9a-fA-F]{3}|[0-9a-fA-F]{6})$/
const RGB_PATTERN = /^rgba?\(\s*(\d{1,3})\s*,\s*(\d{1,3})\s*,\s*(\d{1,3})(?:\s*,\s*[\d.]+\s*)?\)$/

/** 解析十六进制 / rgb() 颜色，非法返回 null */
export function parseColor(value: string): RgbColor | null {
  const text = (value || '').trim()
  if (!text) return null
  if (HEX_PATTERN.test(text)) {
    let hex = text.slice(1)
    if (hex.length === 3) {
      hex = hex
        .split('')
        .map((c) => c + c)
        .join('')
    }
    const num = parseInt(hex, 16)
    return { r: (num >> 16) & 255, g: (num >> 8) & 255, b: num & 255 }
  }
  const rgbMatch = text.match(RGB_PATTERN)
  if (rgbMatch) {
    const r = Number(rgbMatch[1])
    const g = Number(rgbMatch[2])
    const b = Number(rgbMatch[3])
    if (r > 255 || g > 255 || b > 255) return null
    return { r, g, b }
  }
  return null
}

/** 是否为合法颜色（hex / rgb / rgba） */
export function isValidColor(value: string): boolean {
  return parseColor(value) !== null
}

function channelLuminance(channel: number): number {
  const c = channel / 255
  return c <= 0.03928 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4)
}

/** WCAG 相对亮度 */
export function relativeLuminance(color: string): number {
  const rgb = parseColor(color)
  if (!rgb) return 0
  return 0.2126 * channelLuminance(rgb.r) + 0.7152 * channelLuminance(rgb.g) + 0.0722 * channelLuminance(rgb.b)
}

function toHex(rgb: RgbColor): string {
  return `#${[rgb.r, rgb.g, rgb.b]
    .map((v) => Math.max(0, Math.min(255, Math.round(v))).toString(16).padStart(2, '0'))
    .join('')}`
}

/** 按权重与另一颜色混合（weight 越接近 1 越接近 color） */
export function mixColor(color: string, weight: number, other: string): string {
  const a = parseColor(color)
  const b = parseColor(other)
  if (!a || !b) return color
  return toHex({
    r: a.r * weight + b.r * (1 - weight),
    g: a.g * weight + b.g * (1 - weight),
    b: a.b * weight + b.b * (1 - weight)
  })
}

export class ContrastChecker {
  /** 前景/背景对比度比值（1 ~ 21） */
  ratio(foreground: string, background: string): number {
    const l1 = relativeLuminance(foreground)
    const l2 = relativeLuminance(background)
    const lighter = Math.max(l1, l2)
    const darker = Math.min(l1, l2)
    return (lighter + 0.05) / (darker + 0.05)
  }

  /** 是否达到 WCAG AA 正文阈值 4.5:1 */
  meets(ratio: number, level: 'AA'): boolean {
    const threshold = level === 'AA' ? 4.5 : 4.5
    return ratio >= threshold
  }

  /**
   * 返回满足对比度的近似校正色。
   * 若当前已达标则原样返回；否则逐步向黑/白方向调整。
   */
  suggestAccessible(foreground: string, background: string): string {
    if (!parseColor(foreground) || !parseColor(background)) return foreground
    if (this.meets(this.ratio(foreground, background), 'AA')) return foreground
    const bgLum = relativeLuminance(background)
    const target = bgLum > 0.5 ? '#000000' : '#ffffff'
    let weight = 0.9
    let candidate = foreground
    while (weight >= 0) {
      candidate = mixColor(foreground, weight, target)
      if (this.meets(this.ratio(candidate, background), 'AA')) return candidate
      weight = Math.round((weight - 0.05) * 100) / 100
    }
    return target
  }
}

export const contrastChecker = new ContrastChecker()