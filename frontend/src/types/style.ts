/**
 * 主题风格系统 · 核心类型定义
 * 每个风格由「配色 / 图案与纹理 / 图像与插画 / 形态与质感」四个视觉维度共同定义，
 * 从根本上避免"只换颜色"的单一视觉表现。
 */

export type StyleId = string
export type StyleGroupId = 'classic' | 'visual'
export type ColorScheme = 'light' | 'dark'
export type VisualDimension = 'palette' | 'texture' | 'image' | 'form'

export const TEXTURE_TYPES = [
  'solid',
  'dots',
  'grid',
  'glow',
  'noise',
  'metal-brush',
  'armor-split',
  'pixel-block',
  'gradient-band',
  'paper'
] as const
export type TextureType = (typeof TEXTURE_TYPES)[number]

export const IMAGE_RENDER_MODES = [
  'photo',
  'photo-filter',
  'flat-illustration',
  'cartoon-outline',
  'wireframe',
  'pixel-8bit',
  'neon-glow'
] as const
export type ImageRenderMode = (typeof IMAGE_RENDER_MODES)[number]

export const ICON_STYLES = ['natural', 'rounded', 'geometric', 'line', 'glow', 'pixel', 'classic'] as const
export type IconStyle = (typeof ICON_STYLES)[number]

export const RADIUS_LEVELS = ['none', 'sm', 'md', 'lg'] as const
export type RadiusLevel = (typeof RADIUS_LEVELS)[number]

export const BORDER_STYLES = ['none', 'thin', 'solid', 'thick', 'outline', 'inner-glow', 'metal'] as const
export type BorderStyle = (typeof BORDER_STYLES)[number]

export const SHADOW_STYLES = ['none', 'soft', 'hard', 'glow', 'pixel', 'deep'] as const
export type ShadowStyle = (typeof SHADOW_STYLES)[number]

export const FONT_FAMILY_STYLES = ['sans', 'rounded', 'industrial', 'tech', 'monospace', 'serif'] as const
export type FontFamilyStyle = (typeof FONT_FAMILY_STYLES)[number]

export const MATERIAL_FEELS = ['smooth', 'glass', 'metal', 'paper', 'pixel'] as const
export type MaterialFeel = (typeof MATERIAL_FEELS)[number]

export const CARD_STYLES = ['default', 'glass', 'outline', 'soft'] as const
export type CardStyle = (typeof CARD_STYLES)[number]

export const BG_PATTERNS = ['none', 'aurora', 'dots', 'grid', 'waves'] as const
export type BgPattern = (typeof BG_PATTERNS)[number]

export const COLOR_SCHEME_MODES = ['follow-theme', 'follow-system', 'manual'] as const
export type ColorSchemeMode = (typeof COLOR_SCHEME_MODES)[number]

/** 装饰器标识由注册表维护，字符串形式便于扩展 */
export type DecoratorKey = string

export interface ColorPalette {
  /** 主色 */
  primary: string
  /** 强调色 */
  accent: string
  /** 页面底色 */
  pageBg: string
  /** 卡片底色 */
  cardBg: string
  /** 正文文字色 */
  text: string
  /** 边框色 */
  border: string
}

export interface TextureSpec {
  type: TextureType
  params: Record<string, string>
}

export interface ImageSpec {
  renderMode: ImageRenderMode
  iconStyle: IconStyle
  /** 装饰图形规则说明（纯文本，不允许外链） */
  decorationRule: string
}

export interface FormSpec {
  radiusLevel: RadiusLevel
  borderStyle: BorderStyle
  shadowStyle: ShadowStyle
  fontFamily: FontFamilyStyle
  material: MaterialFeel
}

export interface ThumbnailSpec {
  /** 预览色板：[主色, 页面背景, 卡片背景] */
  swatches: string[]
  /** 缩略预览标识（用于样式类名） */
  previewToken: string
}

/** 完整风格定义：注册、校验、令牌生成与展示的统一数据模型 */
export interface StyleDefinition {
  styleId: StyleId
  name: string
  description: string
  groupId: StyleGroupId
  scheme: ColorScheme
  version: number
  enabled: boolean
  palette: ColorPalette
  texture: TextureSpec
  image: ImageSpec
  form: FormSpec
  thumbnail: ThumbnailSpec
  applicableScenes: string[]
  pros: string[]
  cons: string[]
  decorators: DecoratorKey[]
}

/** 用户外观偏好 */
export interface AppearancePreference {
  styleId: StyleId
  cardStyle: CardStyle
  bgPattern: BgPattern
  radius: RadiusLevel
  customPrimary: string
  colorSchemeMode: ColorSchemeMode
}

/** 令牌生成结果：CSS 变量 + DOM 属性 + 装饰器集合 */
export interface ThemeTokenSet {
  cssVars: Readonly<Record<string, string>>
  attributes: Readonly<Record<string, string>>
  decorators: readonly DecoratorKey[]
}

export type StyleErrorCode =
  | 'DEF_MISSING_FIELD'
  | 'DEF_DUPLICATE_ID'
  | 'DEF_COLOR_ONLY'
  | 'DEF_LOW_CONTRAST'
  | 'DEF_UNSAFE_CONTENT'
  | 'DEF_INVALID_VALUE'
  | 'STYLE_UNAVAILABLE'
  | 'STORAGE_UNAVAILABLE'
  | 'INVALID_COLOR'

export interface StyleValidationIssue {
  code: StyleErrorCode
  field?: string
  message: string
}

export interface StyleValidationReport {
  valid: boolean
  issues: readonly StyleValidationIssue[]
}

export interface StyleGroup {
  groupId: StyleGroupId
  name: string
  description: string
  order: number
}

export type StyleRegistrationResult =
  | { ok: true; styleId: StyleId; enabled: boolean }
  | { ok: false; report: StyleValidationReport }

export interface StyleRegistryEvent {
  type: 'registered' | 'updated' | 'enabled' | 'disabled'
  styleId: StyleId
}

export interface StyleRegistry {
  register(def: StyleDefinition): StyleRegistrationResult
  update(id: StyleId, patch: Partial<StyleDefinition>): StyleRegistrationResult
  setEnabled(id: StyleId, enabled: boolean): void
  get(id: StyleId): StyleDefinition | undefined
  list(group?: StyleGroupId, includeDisabled?: boolean): readonly StyleDefinition[]
  on(listener: (event: StyleRegistryEvent) => void): () => void
}

export interface ThemeChangeEvent {
  styleId: StyleId
  appearance: Readonly<AppearancePreference>
  source: 'local' | 'remote'
}

export interface ThemeChangeBus {
  emit(event: ThemeChangeEvent): void
  subscribe(listener: (event: ThemeChangeEvent) => void): () => void
}

export type ApplyResult =
  | { ok: true }
  | { ok: false; code: StyleErrorCode; message: string }

/** 白名单：纹理类型合法性 */
export function isTextureType(value: string): value is TextureType {
  return (TEXTURE_TYPES as readonly string[]).includes(value)
}

export function isImageRenderMode(value: string): value is ImageRenderMode {
  return (IMAGE_RENDER_MODES as readonly string[]).includes(value)
}

export function isIconStyle(value: string): value is IconStyle {
  return (ICON_STYLES as readonly string[]).includes(value)
}

export function isRadiusLevel(value: string): value is RadiusLevel {
  return (RADIUS_LEVELS as readonly string[]).includes(value)
}

export function isBorderStyle(value: string): value is BorderStyle {
  return (BORDER_STYLES as readonly string[]).includes(value)
}

export function isShadowStyle(value: string): value is ShadowStyle {
  return (SHADOW_STYLES as readonly string[]).includes(value)
}

export function isFontFamilyStyle(value: string): value is FontFamilyStyle {
  return (FONT_FAMILY_STYLES as readonly string[]).includes(value)
}

export function isMaterialFeel(value: string): value is MaterialFeel {
  return (MATERIAL_FEELS as readonly string[]).includes(value)
}

export function isCardStyle(value: string): value is CardStyle {
  return (CARD_STYLES as readonly string[]).includes(value)
}

export function isBgPattern(value: string): value is BgPattern {
  return (BG_PATTERNS as readonly string[]).includes(value)
}

export function isColorSchemeMode(value: string): value is ColorSchemeMode {
  return (COLOR_SCHEME_MODES as readonly string[]).includes(value)
}