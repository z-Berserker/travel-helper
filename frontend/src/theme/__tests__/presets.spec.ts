import { describe, expect, it } from 'vitest'
import { BUILTIN_STYLE_DEFINITIONS, STYLE_SCHEME_COMPARISON } from '../presets'
import { styleRegistry } from '../registry'
import { differentiationChecker } from '../differentiation'
import { styleValidator } from '../validator'

describe('预置风格库', () => {
  it('包含 6 款经典与 4 款视觉风格', () => {
    const classic = BUILTIN_STYLE_DEFINITIONS.filter((item) => item.groupId === 'classic')
    const visual = BUILTIN_STYLE_DEFINITIONS.filter((item) => item.groupId === 'visual')
    expect(classic).toHaveLength(6)
    expect(visual).toHaveLength(4)
    expect(visual.map((item) => item.styleId)).toEqual(['cartoon', 'mecha', 'neon', 'pixel'])
  })

  it('注册中心已启用全部预置风格并分组正确', () => {
    expect(styleRegistry.list('classic')).toHaveLength(6)
    expect(styleRegistry.list('visual')).toHaveLength(4)
  })

  it('每款风格四维度规格与说明完整且通过校验', () => {
    for (const definition of BUILTIN_STYLE_DEFINITIONS) {
      expect(definition.palette.primary).toBeTruthy()
      expect(definition.texture.type).toBeTruthy()
      expect(definition.image.renderMode).toBeTruthy()
      expect(definition.form.radiusLevel).toBeTruthy()
      expect(definition.applicableScenes.length).toBeGreaterThan(0)
      expect(definition.pros.length).toBeGreaterThan(0)
      expect(definition.cons.length).toBeGreaterThan(0)
      expect(styleValidator.validate(definition, []).valid).toBe(true)
    }
  })

  it('视觉风格组每款与经典款至少 2 个维度差异', () => {
    const classic = BUILTIN_STYLE_DEFINITIONS.filter((item) => item.groupId === 'classic')
    const visual = BUILTIN_STYLE_DEFINITIONS.filter((item) => item.groupId === 'visual')
    for (const visualStyle of visual) {
      for (const classicStyle of classic) {
        expect(differentiationChecker.meetsDifference(visualStyle, classicStyle)).toBe(true)
      }
    }
  })

  it('提供纯颜色方案与全维度方案对比数据', () => {
    expect(STYLE_SCHEME_COMPARISON.length).toBeGreaterThanOrEqual(7)
    expect(STYLE_SCHEME_COMPARISON[0].aspect).toBe('变化维度')
  })
})