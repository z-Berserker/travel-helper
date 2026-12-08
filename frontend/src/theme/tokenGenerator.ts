/**
 * ThemeTokenGenerator · 定义驱动的视觉令牌生成
 * 输入「风格定义 + 外观偏好 + 明暗基调」，纯函数输出 CSS 变量、DOM 属性与装饰器集合。
 */
import type {
  AppearancePreference,
  BorderStyle,
  ColorScheme,
  FontFamilyStyle,
  ShadowStyle,
  StyleDefinition,
  ThemeTokenSet
} from '@/types/style'
import { mixColor } from './contrast'

const FONT_STACKS: Record<FontFamilyStyle, string> = {
  sans: "'PingFang SC', 'Microsoft YaHei', 'Helvetica Neue', Arial, sans-serif",
  rounded: "'YouYuan', '幼圆', 'Comic Sans MS', 'PingFang SC', 'Microsoft YaHei', sans-serif",
  industrial: "'Bahnschrift', 'DIN Alternate', 'Microsoft YaHei', sans-serif",
  tech: "'Orbitron', 'Rajdhani', 'Bahnschrift', 'Microsoft YaHei', sans-serif",
  monospace: "'Courier New', 'Consolas', 'Microsoft YaHei', monospace",
  serif: "'Noto Serif SC', 'Songti SC', 'SimSun', serif"
}

const HEADING_FONT_STACKS: Record<FontFamilyStyle, string> = {
  sans: "'PingFang SC', 'Microsoft YaHei', 'Helvetica Neue', Arial, sans-serif",
  rounded: "'YouYuan', '幼圆', 'Comic Sans MS', 'PingFang SC', sans-serif",
  industrial: "'Bahnschrift', 'DIN Alternate', 'Microsoft YaHei', sans-serif",
  tech: "'Orbitron', 'Rajdhani', 'Bahnschrift', sans-serif",
  monospace: "'Courier New', 'Consolas', monospace",
  serif: "'Noto Serif SC', 'Songti SC', 'SimSun', serif"
}

const BORDER_WIDTHS: Record<BorderStyle, string> = {
  none: '0px',
  thin: '1px',
  solid: '2px',
  thick: '3px',
  outline: '2px',
  'inner-glow': '1px',
  metal: '1px'
}

/** 纹理强度 → 可感知但不过度干扰的不透明度区间（0.06~0.18） */
const TEXTURE_OPACITY: Record<string, string> = {
  weak: '0.06',
  soft: '0.08',
  medium: '0.12',
  strong: '0.18'
}

function textureVars(style: StyleDefinition): Record<string, string> {
  const params = style.texture.params || {}
  const strength = params.strength || (style.groupId === 'visual' ? 'strong' : 'weak')
  return {
    '--wenlv-texture-size': params.size || '24px',
    '--wenlv-texture-gap': params.gap || params.size || '24px',
    '--wenlv-texture-angle': params.angle || '45deg',
    '--wenlv-texture-scale': params.scale || '6px',
    '--wenlv-texture-strength': params.strength || strength,
    '--wenlv-texture-opacity': TEXTURE_OPACITY[strength] || '0.1'
  }
}

function shadowValue(style: StyleDefinition): string {
  const maps: Record<ShadowStyle, string> = {
    none: 'none',
    soft: '0 8px 28px color-mix(in srgb, var(--wenlv-primary) 14%, transparent)',
    hard: '4px 4px 0 rgba(0, 0, 0, 0.38)',
    glow: '0 0 22px color-mix(in srgb, var(--wenlv-primary) 38%, transparent)',
    pixel: '5px 5px 0 rgba(0, 0, 0, 0.5)',
    deep: '0 14px 36px rgba(0, 0, 0, 0.45)'
  }
  return maps[style.form.shadowStyle] || maps.soft
}

/** 组合补偿规则表：按（明暗基调 × 卡片风格）计算玻璃卡片底色混合比例 */
export function glassCardMix(scheme: ColorScheme, cardStyle: string): string {
  if (cardStyle === 'glass') {
    return scheme === 'dark' ? '80%' : '64%'
  }
  return '68%'
}

export class ThemeTokenGenerator {
  generate(style: StyleDefinition, appearance: AppearancePreference, resolvedScheme: ColorScheme): ThemeTokenSet {
    const palette = style.palette
    const primary = appearance.customPrimary || palette.primary
    const isDark = resolvedScheme === 'dark'
    const darkAnchor = isDark ? '#ffffff' : '#000000'
    const lightAnchor = isDark ? '#000000' : '#ffffff'

    const cssVars: Record<string, string> = {
      '--wenlv-primary': primary,
      '--wenlv-accent': palette.accent,
      '--wenlv-primary-dark': mixColor(primary, isDark ? 0.82 : 0.8, darkAnchor),
      '--wenlv-primary-soft': mixColor(primary, 0.14, palette.pageBg),
      '--wenlv-bg': palette.pageBg,
      '--wenlv-card-bg': palette.cardBg,
      '--wenlv-text': palette.text,
      '--wenlv-border': palette.border,
      '--el-color-primary': primary,
      '--el-color-primary-light-3': mixColor(primary, 0.72, lightAnchor),
      '--el-color-primary-light-5': mixColor(primary, 0.5, lightAnchor),
      '--el-color-primary-light-7': mixColor(primary, 0.3, lightAnchor),
      '--el-color-primary-light-8': mixColor(primary, 0.2, lightAnchor),
      '--el-color-primary-light-9': mixColor(primary, 0.1, lightAnchor),
      '--el-color-primary-dark-2': mixColor(primary, 0.8, darkAnchor),
      '--wenlv-font-family': FONT_STACKS[style.form.fontFamily] || FONT_STACKS.sans,
      '--wenlv-heading-font': HEADING_FONT_STACKS[style.form.fontFamily] || HEADING_FONT_STACKS.sans,
      '--wenlv-glass-mix': glassCardMix(resolvedScheme, appearance.cardStyle),
      '--wenlv-border-width': BORDER_WIDTHS[style.form.borderStyle] || '1px',
      '--wenlv-card-shadow': shadowValue(style),
      ...textureVars(style)
    }

    return {
      cssVars,
      attributes: {
        'data-theme': style.styleId,
        'data-card-style': appearance.cardStyle,
        'data-bg-pattern': appearance.bgPattern,
        'data-radius': appearance.radius,
        'data-material': style.form.material,
        'data-icon-style': style.image.iconStyle,
        'data-border-style': style.form.borderStyle,
        'data-shadow-style': style.form.shadowStyle
      },
      decorators: style.decorators
    }
  }
}

export const themeTokenGenerator = new ThemeTokenGenerator()