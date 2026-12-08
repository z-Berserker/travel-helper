import { describe, expect, it } from 'vitest'
import { styleValidator } from '../validator'
import { BUILTIN_STYLE_DEFINITIONS } from '../presets'
import type { StyleDefinition } from '@/types/style'

function find(styleId: string): StyleDefinition {
  const definition = BUILTIN_STYLE_DEFINITIONS.find((item) => item.styleId === styleId)
  if (!definition) throw new Error(`missing preset: ${styleId}`)
  return JSON.parse(JSON.stringify(definition)) as StyleDefinition
}

describe('StyleValidator', () => {
  it('完整预置定义可通过校验', () => {
    const report = styleValidator.validate(find('qinglv'), [])
    expect(report.valid).toBe(true)
    expect(report.issues).toHaveLength(0)
  })

  it('缺少必填字段被拦截', () => {
    const def = find('qinglv')
    def.name = ''
    const report = styleValidator.validate(def, [])
    expect(report.valid).toBe(false)
    expect(report.issues.some((item) => item.code === 'DEF_MISSING_FIELD' && item.field === 'name')).toBe(true)
  })

  it('标识重复被拦截', () => {
    const def = find('qinglv')
    const report = styleValidator.validate(def, [find('qinglv')])
    expect(report.issues.some((item) => item.code === 'DEF_DUPLICATE_ID')).toBe(true)
  })

  it('正文对比度不足被拦截', () => {
    const def = find('qinglv')
    def.palette.text = '#ffffff'
    def.palette.cardBg = '#ffffff'
    const report = styleValidator.validate(def, [])
    expect(report.issues.some((item) => item.code === 'DEF_LOW_CONTRAST')).toBe(true)
  })

  it('视觉风格组仅换色被拦截', () => {
    const source = find('mecha')
    const colorOnly = JSON.parse(JSON.stringify(source)) as StyleDefinition
    colorOnly.styleId = 'copycat'
    colorOnly.name = '仿机甲'
    colorOnly.palette = { ...colorOnly.palette, primary: '#00ff00', accent: '#00aa00' }
    const report = styleValidator.validate(colorOnly, [source])
    expect(report.valid).toBe(false)
    expect(report.issues.some((item) => item.code === 'DEF_COLOR_ONLY')).toBe(true)
  })

  it('纹理枚举非法被拦截', () => {
    const def = find('qinglv')
    def.texture = { type: 'unknown' as never, params: {} }
    const report = styleValidator.validate(def, [])
    expect(report.issues.some((item) => item.field === 'texture.type')).toBe(true)
  })

  it('缺少适用场景与优缺点说明被拦截', () => {
    const def = find('qinglv')
    def.applicableScenes = []
    def.pros = []
    def.cons = []
    const report = styleValidator.validate(def, [])
    const fields = report.issues.map((item) => item.field)
    expect(fields).toContain('applicableScenes')
    expect(fields).toContain('pros/cons')
  })
})