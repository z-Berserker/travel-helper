/**
 * StyleValidator · 风格定义完整性 / 唯一性 / 对比度 / 多维差异校验
 */
import type { StyleDefinition, StyleErrorCode, StyleValidationIssue, StyleValidationReport } from '@/types/style'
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
import { contrastChecker, isValidColor } from './contrast'
import { differentiationChecker } from './differentiation'

const STYLE_ID_PATTERN = /^[a-z0-9_]{1,20}$/

const PALETTE_KEYS = ['primary', 'accent', 'pageBg', 'cardBg', 'text', 'border'] as const

function issue(code: StyleErrorCode, field: string, message: string): StyleValidationIssue {
  return { code, field, message }
}

export class StyleValidator {
  /** existing 为当前已注册定义快照；视觉组新风格需与同组每个风格 ≥2 维度差异 */
  validate(def: StyleDefinition, existing: readonly StyleDefinition[]): StyleValidationReport {
    const issues: StyleValidationIssue[] = []

    if (!STYLE_ID_PATTERN.test(def.styleId)) {
      issues.push(issue('DEF_INVALID_VALUE', 'styleId', '风格标识须由小写字母、数字与下划线组成，且不超过 20 个字符'))
    }
    if (!def.name?.trim()) {
      issues.push(issue('DEF_MISSING_FIELD', 'name', '风格名称为必填项'))
    }
    if (!def.description?.trim()) {
      issues.push(issue('DEF_MISSING_FIELD', 'description', '风格描述为必填项'))
    }
    if (def.groupId !== 'classic' && def.groupId !== 'visual') {
      issues.push(issue('DEF_INVALID_VALUE', 'groupId', '所属分组取值非法'))
    }
    if (def.scheme !== 'light' && def.scheme !== 'dark') {
      issues.push(issue('DEF_INVALID_VALUE', 'scheme', '明暗基调取值非法'))
    }

    for (const key of PALETTE_KEYS) {
      if (!isValidColor(def.palette?.[key] || '')) {
        issues.push(issue('DEF_INVALID_VALUE', `palette.${key}`, `配色「${key}」缺失或格式非法`))
      }
    }

    if (isValidColor(def.palette?.text || '')) {
      const ratioCard = contrastChecker.ratio(def.palette.text, def.palette.cardBg)
      const ratioPage = contrastChecker.ratio(def.palette.text, def.palette.pageBg)
      const minRatio = Math.min(ratioCard, ratioPage)
      if (!contrastChecker.meets(minRatio, 'AA')) {
        issues.push(
          issue(
            'DEF_LOW_CONTRAST',
            'palette.text',
            `正文文字与背景对比度 ${minRatio.toFixed(2)}:1，低于 4.5:1 可读性要求`
          )
        )
      }
    }

    if (!isTextureType(def.texture?.type || '')) {
      issues.push(issue('DEF_INVALID_VALUE', 'texture.type', '纹理类型不在系统支持的白名单内'))
    }
    if (!isImageRenderMode(def.image?.renderMode || '')) {
      issues.push(issue('DEF_INVALID_VALUE', 'image.renderMode', '图像呈现方式不在系统支持的白名单内'))
    }
    if (!isIconStyle(def.image?.iconStyle || '')) {
      issues.push(issue('DEF_INVALID_VALUE', 'image.iconStyle', '图标风格不在系统支持的白名单内'))
    }
    if (!isRadiusLevel(def.form?.radiusLevel || '')) {
      issues.push(issue('DEF_INVALID_VALUE', 'form.radiusLevel', '圆角档位取值非法'))
    }
    if (!isBorderStyle(def.form?.borderStyle || '')) {
      issues.push(issue('DEF_INVALID_VALUE', 'form.borderStyle', '边框样式取值非法'))
    }
    if (!isShadowStyle(def.form?.shadowStyle || '')) {
      issues.push(issue('DEF_INVALID_VALUE', 'form.shadowStyle', '阴影样式取值非法'))
    }
    if (!isFontFamilyStyle(def.form?.fontFamily || '')) {
      issues.push(issue('DEF_INVALID_VALUE', 'form.fontFamily', '字体族风格取值非法'))
    }
    if (!isMaterialFeel(def.form?.material || '')) {
      issues.push(issue('DEF_INVALID_VALUE', 'form.material', '材质感取值非法'))
    }

    if (!def.thumbnail?.swatches?.length || !def.thumbnail?.previewToken) {
      issues.push(issue('DEF_MISSING_FIELD', 'thumbnail', '缩略预览信息为必填项'))
    }
    if (!def.applicableScenes?.length) {
      issues.push(issue('DEF_MISSING_FIELD', 'applicableScenes', '适用场景说明为必填项'))
    }
    if (!def.pros?.length || !def.cons?.length) {
      issues.push(issue('DEF_MISSING_FIELD', 'pros/cons', '优点与缺点说明均为必填项'))
    }

    const sameId = existing.find((item) => item.styleId === def.styleId)
    if (sameId) {
      issues.push(issue('DEF_DUPLICATE_ID', 'styleId', '风格标识已存在（含已停用未清理的标识），请更换'))
    }
    const sameName = existing.find((item) => item.groupId === def.groupId && item.name === def.name)
    if (sameName) {
      issues.push(issue('DEF_DUPLICATE_ID', 'name', '同一分组内已存在同名风格，请更换名称'))
    }

    if (def.groupId === 'visual') {
      const visualSiblings = existing.filter((item) => item.groupId === 'visual' && item.styleId !== def.styleId)
      const weakSiblings = visualSiblings.filter((item) => !differentiationChecker.meetsDifference(def, item))
      if (weakSiblings.length) {
        issues.push(
          issue(
            'DEF_COLOR_ONLY',
            'visualDimension',
            `与「${weakSiblings[0].name}」视觉差异不足（需至少 2 个视觉维度可辨识），禁止仅换色风格进入视觉风格组`
          )
        )
      }
    }

    return { valid: issues.length === 0, issues }
  }
}

export const styleValidator = new StyleValidator()