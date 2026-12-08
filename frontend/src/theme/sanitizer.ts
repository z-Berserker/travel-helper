/**
 * DefinitionSanitizer · 风格定义安全消毒
 * 白名单式保留视觉字段，剥离脚本 / 外链 / 表达式；含非视觉内容时拒绝注册。
 */
import type { StyleDefinition, StyleErrorCode, TextureSpec, ImageSpec, FormSpec, ColorPalette, ThumbnailSpec } from '@/types/style'
import {
  isTextureType,
  isImageRenderMode,
  isIconStyle,
  isRadiusLevel,
  isBorderStyle,
  isShadowStyle,
  isFontFamilyStyle,
  isMaterialFeel
} from '@/types/style'

export type SanitizeResult = { ok: true; def: StyleDefinition } | { ok: false; code: StyleErrorCode }

const UNSAFE_PATTERNS = [
  /<\s*script/i,
  /<\s*iframe/i,
  /javascript\s*:/i,
  /on(error|load|click|mouseover)\s*=/i,
  /\b(http|https|ftp)\s*:\/\//i,
  /expression\s*\(/i,
  /url\s*\(\s*['"]?https?:/i
]

const COLOR_PATTERN = /^(#[0-9a-fA-F]{3,8}|rgba?\([\d\s,.%]+\)|hsla?\([\d\s,.%]+\))$/

function containsUnsafe(value: string): boolean {
  return UNSAFE_PATTERNS.some((pattern) => pattern.test(value))
}

function checkStrings(value: unknown, path: string, issues: string[]): void {
  if (typeof value === 'string') {
    if (containsUnsafe(value)) issues.push(path)
    return
  }
  if (Array.isArray(value)) {
    value.forEach((item, index) => checkStrings(item, `${path}[${index}]`, issues))
    return
  }
  if (value && typeof value === 'object') {
    Object.entries(value as Record<string, unknown>).forEach(([key, item]) => checkStrings(item, `${path}.${key}`, issues))
  }
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return Boolean(value) && typeof value === 'object' && !Array.isArray(value)
}

function toStringArray(value: unknown): string[] {
  if (!Array.isArray(value)) return []
  return value.filter((item): item is string => typeof item === 'string').map((item) => item.trim()).filter(Boolean)
}

function sanitizePalette(raw: unknown): ColorPalette | null {
  if (!isRecord(raw)) return null
  const pick = (key: string): string => (typeof raw[key] === 'string' ? (raw[key] as string).trim() : '')
  const palette: ColorPalette = {
    primary: pick('primary'),
    accent: pick('accent'),
    pageBg: pick('pageBg'),
    cardBg: pick('cardBg'),
    text: pick('text'),
    border: pick('border')
  }
  const colors = Object.values(palette)
  if (colors.some((color) => !COLOR_PATTERN.test(color))) return null
  return palette
}

function sanitizeTexture(raw: unknown): TextureSpec | null {
  if (!isRecord(raw)) return null
  const type = typeof raw.type === 'string' ? raw.type : ''
  if (!isTextureType(type)) return null
  const params: Record<string, string> = {}
  if (isRecord(raw.params)) {
    Object.entries(raw.params).forEach(([key, value]) => {
      if (typeof value === 'string') params[key] = value
    })
  }
  return { type, params }
}

function sanitizeImage(raw: unknown): ImageSpec | null {
  if (!isRecord(raw)) return null
  const renderMode = typeof raw.renderMode === 'string' ? raw.renderMode : ''
  const iconStyle = typeof raw.iconStyle === 'string' ? raw.iconStyle : ''
  if (!isImageRenderMode(renderMode) || !isIconStyle(iconStyle)) return null
  return {
    renderMode,
    iconStyle,
    decorationRule: typeof raw.decorationRule === 'string' ? raw.decorationRule.trim() : ''
  }
}

function sanitizeForm(raw: unknown): FormSpec | null {
  if (!isRecord(raw)) return null
  const radiusLevel = typeof raw.radiusLevel === 'string' ? raw.radiusLevel : ''
  const borderStyle = typeof raw.borderStyle === 'string' ? raw.borderStyle : ''
  const shadowStyle = typeof raw.shadowStyle === 'string' ? raw.shadowStyle : ''
  const fontFamily = typeof raw.fontFamily === 'string' ? raw.fontFamily : ''
  const material = typeof raw.material === 'string' ? raw.material : ''
  if (
    !isRadiusLevel(radiusLevel) ||
    !isBorderStyle(borderStyle) ||
    !isShadowStyle(shadowStyle) ||
    !isFontFamilyStyle(fontFamily) ||
    !isMaterialFeel(material)
  ) {
    return null
  }
  return { radiusLevel, borderStyle, shadowStyle, fontFamily, material }
}

function sanitizeThumbnail(raw: unknown): ThumbnailSpec | null {
  if (!isRecord(raw)) return null
  const swatches = Array.isArray(raw.swatches)
    ? raw.swatches.filter((item): item is string => typeof item === 'string' && COLOR_PATTERN.test(item))
    : []
  const previewToken = typeof raw.previewToken === 'string' ? raw.previewToken.trim() : ''
  if (!swatches.length || !previewToken) return null
  return { swatches: swatches.slice(0, 5), previewToken }
}

export class DefinitionSanitizer {
  /** 白名单式净化：非法结构或含非视觉内容时拒绝 */
  sanitize(raw: unknown): SanitizeResult {
    if (!isRecord(raw)) {
      return { ok: false, code: 'DEF_MISSING_FIELD' }
    }
    const unsafePaths: string[] = []
    checkStrings(raw, 'definition', unsafePaths)
    if (unsafePaths.length) {
      return { ok: false, code: 'DEF_UNSAFE_CONTENT' }
    }

    const palette = sanitizePalette(raw.palette)
    const texture = sanitizeTexture(raw.texture)
    const image = sanitizeImage(raw.image)
    const form = sanitizeForm(raw.form)
    const thumbnail = sanitizeThumbnail(raw.thumbnail)
    if (!palette || !texture || !image || !form || !thumbnail) {
      return { ok: false, code: 'DEF_MISSING_FIELD' }
    }

    const styleId = typeof raw.styleId === 'string' ? raw.styleId.trim() : ''
    const name = typeof raw.name === 'string' ? raw.name.trim() : ''
    const description = typeof raw.description === 'string' ? raw.description.trim() : ''
    const groupId = raw.groupId === 'classic' || raw.groupId === 'visual' ? raw.groupId : null
    const scheme = raw.scheme === 'light' || raw.scheme === 'dark' ? raw.scheme : null
    if (!styleId || !name || !description || !groupId || !scheme) {
      return { ok: false, code: 'DEF_MISSING_FIELD' }
    }

    const decorators = Array.isArray(raw.decorators)
      ? raw.decorators.filter((item): item is string => typeof item === 'string').map((item) => item.trim()).filter(Boolean)
      : []

    const def: StyleDefinition = {
      styleId,
      name,
      description,
      groupId,
      scheme,
      version: typeof raw.version === 'number' && Number.isFinite(raw.version) ? raw.version : 1,
      enabled: false,
      palette,
      texture,
      image,
      form,
      thumbnail,
      applicableScenes: toStringArray(raw.applicableScenes),
      pros: toStringArray(raw.pros),
      cons: toStringArray(raw.cons),
      decorators
    }
    return { ok: true, def }
  }
}

export const definitionSanitizer = new DefinitionSanitizer()