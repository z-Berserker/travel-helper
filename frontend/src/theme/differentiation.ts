/**
 * DifferentiationChecker · 四维度视觉差异判定
 * 规则：两个风格必须在 ≥2 个视觉维度上存在可辨识差异，禁止"仅换色"作为独立视觉风格。
 */
import type { StyleDefinition, VisualDimension } from '@/types/style'

function paletteEquals(a: StyleDefinition, b: StyleDefinition): boolean {
  const pa = a.palette
  const pb = b.palette
  return (
    pa.primary.toLowerCase() === pb.primary.toLowerCase() &&
    pa.accent.toLowerCase() === pb.accent.toLowerCase() &&
    pa.pageBg.toLowerCase() === pb.pageBg.toLowerCase() &&
    pa.cardBg.toLowerCase() === pb.cardBg.toLowerCase() &&
    pa.text.toLowerCase() === pb.text.toLowerCase() &&
    pa.border.toLowerCase() === pb.border.toLowerCase()
  )
}

function textureEquals(a: StyleDefinition, b: StyleDefinition): boolean {
  if (a.texture.type !== b.texture.type) return false
  const pa = a.texture.params || {}
  const pb = b.texture.params || {}
  const keys = new Set([...Object.keys(pa), ...Object.keys(pb)])
  for (const key of keys) {
    if ((pa[key] || '') !== (pb[key] || '')) return false
  }
  return true
}

function imageEquals(a: StyleDefinition, b: StyleDefinition): boolean {
  return (
    a.image.renderMode === b.image.renderMode &&
    a.image.iconStyle === b.image.iconStyle &&
    a.image.decorationRule === b.image.decorationRule
  )
}

function formEquals(a: StyleDefinition, b: StyleDefinition): boolean {
  return (
    a.form.radiusLevel === b.form.radiusLevel &&
    a.form.borderStyle === b.form.borderStyle &&
    a.form.shadowStyle === b.form.shadowStyle &&
    a.form.fontFamily === b.form.fontFamily &&
    a.form.material === b.form.material
  )
}

export class DifferentiationChecker {
  /** 返回两个风格存在可辨识差异的视觉维度列表 */
  differingDimensions(a: StyleDefinition, b: StyleDefinition): readonly VisualDimension[] {
    const diffs: VisualDimension[] = []
    if (!paletteEquals(a, b)) diffs.push('palette')
    if (!textureEquals(a, b)) diffs.push('texture')
    if (!imageEquals(a, b)) diffs.push('image')
    if (!formEquals(a, b)) diffs.push('form')
    return diffs
  }

  /** 是否满足"≥2 个视觉维度可辨识差异" */
  meetsDifference(a: StyleDefinition, b: StyleDefinition): boolean {
    return this.differingDimensions(a, b).length >= 2
  }
}

export const differentiationChecker = new DifferentiationChecker()