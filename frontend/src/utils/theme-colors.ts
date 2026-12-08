/**
 * 图表主题色读取工具：统一从 CSS 变量取色，保证 ECharts 随风格切换重绘。
 */
export interface ThemeChartColors {
  primary: string
  accent: string
  text: string
  textStrong: string
  line: string
  split: string
  card: string
}

export function readThemeColor(name: string, fallback: string): string {
  if (typeof document === 'undefined') return fallback
  const value = getComputedStyle(document.documentElement).getPropertyValue(name).trim()
  return value || fallback
}

export function themeChartColors(): ThemeChartColors {
  return {
    primary: readThemeColor('--wenlv-primary', '#409eff'),
    accent: readThemeColor('--wenlv-accent', '#7c3aed'),
    text: readThemeColor('--wenlv-muted', '#6b7280'),
    textStrong: readThemeColor('--wenlv-text', '#37474f'),
    line: readThemeColor('--wenlv-border', '#e5e7eb'),
    split: readThemeColor('--wenlv-border-weak', '#f1f5f9'),
    card: readThemeColor('--wenlv-card-bg', '#ffffff')
  }
}