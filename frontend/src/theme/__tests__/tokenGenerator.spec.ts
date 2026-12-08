import { describe, expect, it } from 'vitest'
import { glassCardMix, themeTokenGenerator } from '../tokenGenerator'
import { BUILTIN_STYLE_DEFINITIONS } from '../presets'
import { DEFAULT_APPEARANCE } from '../constants'
import type { StyleDefinition } from '@/types/style'

function preset(styleId: string): StyleDefinition {
  const definition = BUILTIN_STYLE_DEFINITIONS.find((item) => item.styleId === styleId)
  if (!definition) throw new Error(`missing preset: ${styleId}`)
  return JSON.parse(JSON.stringify(definition)) as StyleDefinition
}

describe('ThemeTokenGenerator', () => {
  it('四维度正确映射为 CSS 变量、DOM 属性与装饰器', () => {
    const tokens = themeTokenGenerator.generate(preset('cartoon'), DEFAULT_APPEARANCE, 'light')
    expect(tokens.attributes['data-theme']).toBe('cartoon')
    expect(tokens.attributes['data-card-style']).toBe('default')
    expect(tokens.attributes['data-bg-pattern']).toBe('none')
    expect(tokens.attributes['data-radius']).toBe('md')
    expect(tokens.cssVars['--wenlv-primary']).toBe('#ff7a45')
    expect(tokens.cssVars['--wenlv-bg']).toBe('#fff7ec')
    expect(tokens.cssVars['--wenlv-font-family']).toContain('YouYuan')
    expect(tokens.decorators).toContain('cartoon-outline')
  })

  it('自定义主色覆盖主题主色', () => {
    const appearance = { ...DEFAULT_APPEARANCE, customPrimary: '#123456' }
    const tokens = themeTokenGenerator.generate(preset('ocean'), appearance, 'light')
    expect(tokens.cssVars['--wenlv-primary']).toBe('#123456')
    expect(tokens.cssVars['--el-color-primary']).toBe('#123456')
  })

  it('机甲风格生成切角装饰器与工业字体', () => {
    const tokens = themeTokenGenerator.generate(preset('mecha'), DEFAULT_APPEARANCE, 'dark')
    expect(tokens.decorators).toContain('mecha-cut-corner')
    expect(tokens.cssVars['--wenlv-font-family']).toContain('Bahnschrift')
  })

  it('组合补偿规则表覆盖深浅色玻璃卡片', () => {
    expect(glassCardMix('dark', 'glass')).toBe('80%')
    expect(glassCardMix('light', 'glass')).toBe('64%')
    expect(glassCardMix('light', 'default')).toBe('68%')
  })

  it('注入纹理、标题字体、边框、阴影与材质/图标属性', () => {
    const tokens = themeTokenGenerator.generate(preset('mecha'), DEFAULT_APPEARANCE, 'dark')
    expect(tokens.cssVars['--wenlv-heading-font']).toContain('Bahnschrift')
    expect(tokens.cssVars['--wenlv-border-width']).toBe('1px')
    expect(tokens.cssVars['--wenlv-card-shadow']).toContain('rgba(0, 0, 0, 0.45)')
    expect(tokens.cssVars['--wenlv-texture-size']).toBeDefined()
    expect(tokens.attributes['data-material']).toBe('metal')
    expect(tokens.attributes['data-icon-style']).toBe('geometric')
    expect(tokens.attributes['data-border-style']).toBe('metal')
    expect(tokens.attributes['data-shadow-style']).toBe('deep')
  })

  it('纹理强度映射到可感知区间', () => {
    const cartoon = themeTokenGenerator.generate(preset('cartoon'), DEFAULT_APPEARANCE, 'light')
    const qinglv = themeTokenGenerator.generate(preset('qinglv'), DEFAULT_APPEARANCE, 'light')
    expect(cartoon.cssVars['--wenlv-texture-opacity']).toBe('0.18')
    expect(qinglv.cssVars['--wenlv-texture-opacity']).toBe('0.06')
  })

  it('pixel 风格注入像素纹理尺寸与等宽字体', () => {
    const tokens = themeTokenGenerator.generate(preset('pixel'), DEFAULT_APPEARANCE, 'dark')
    expect(tokens.cssVars['--wenlv-texture-scale']).toBe('4px')
    expect(tokens.cssVars['--wenlv-font-family']).toContain('Courier New')
    expect(tokens.decorators).toContain('pixel-block')
  })
})