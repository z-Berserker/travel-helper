import { describe, expect, it } from 'vitest'
import { definitionSanitizer } from '../sanitizer'
import { BUILTIN_STYLE_DEFINITIONS } from '../presets'
import type { StyleDefinition } from '@/types/style'

function preset(styleId: string): StyleDefinition {
  const definition = BUILTIN_STYLE_DEFINITIONS.find((item) => item.styleId === styleId)
  if (!definition) throw new Error(`missing preset: ${styleId}`)
  return JSON.parse(JSON.stringify(definition)) as StyleDefinition
}

describe('DefinitionSanitizer', () => {
  it('合法定义通过并清理为纯净结构', () => {
    const result = definitionSanitizer.sanitize(preset('cartoon'))
    expect(result.ok).toBe(true)
    if (result.ok) {
      expect(result.def.styleId).toBe('cartoon')
      expect(result.def.enabled).toBe(false)
    }
  })

  it('包含脚本内容时拒绝', () => {
    const def = preset('qinglv')
    def.description = '清新风格<script>alert(1)</script>'
    const result = definitionSanitizer.sanitize(def)
    expect(result.ok).toBe(false)
    if (!result.ok) expect(result.code).toBe('DEF_UNSAFE_CONTENT')
  })

  it('包含外链资源时拒绝', () => {
    const def = preset('qinglv')
    def.image.decorationRule = '背景图 https://evil.example.com/track.png'
    const result = definitionSanitizer.sanitize(def)
    expect(result.ok).toBe(false)
    if (!result.ok) expect(result.code).toBe('DEF_UNSAFE_CONTENT')
  })

  it('纹理枚举非法时按缺字段拒绝', () => {
    const def = preset('qinglv')
    def.texture = { type: 'unknown' as never, params: {} }
    const result = definitionSanitizer.sanitize(def)
    expect(result.ok).toBe(false)
    if (!result.ok) expect(result.code).toBe('DEF_MISSING_FIELD')
  })

  it('配色格式非法时拒绝', () => {
    const def = preset('qinglv')
    def.palette.primary = 'red'
    const result = definitionSanitizer.sanitize(def)
    expect(result.ok).toBe(false)
  })

  it('非对象输入被拒绝', () => {
    expect(definitionSanitizer.sanitize(null).ok).toBe(false)
    expect(definitionSanitizer.sanitize('x').ok).toBe(false)
  })
})