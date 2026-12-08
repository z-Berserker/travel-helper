import { afterEach, describe, expect, it } from 'vitest'
import { themeApplier } from '../applier'
import { DEFAULT_THEME } from '../constants'

const originalWindow = globalThis.window

afterEach(() => {
  if (originalWindow === undefined) {
    Reflect.deleteProperty(globalThis, 'window')
  } else {
    globalThis.window = originalWindow
  }
  themeApplier.applyAppearance({
    colorSchemeMode: 'follow-theme',
    customPrimary: '',
    cardStyle: 'default',
    bgPattern: 'none',
    radius: 'md'
  })
})

describe('ThemeApplier', () => {
  it('初始偏好包含完整字段', () => {
    const preference = themeApplier.current()
    expect(preference.styleId).toBeTruthy()
    expect(preference.cardStyle).toBeTruthy()
    expect(preference.bgPattern).toBeTruthy()
    expect(preference.radius).toBeTruthy()
    expect(preference.colorSchemeMode).toBe('follow-theme')
  })

  it('切换到启用风格成功', () => {
    const result = themeApplier.apply('mecha')
    expect(result.ok).toBe(true)
    expect(themeApplier.current().styleId).toBe('mecha')
  })

  it('切换不存在风格回退默认风格', () => {
    const result = themeApplier.apply('__missing_style__')
    expect(result.ok).toBe(false)
    if (!result.ok) expect(result.code).toBe('STYLE_UNAVAILABLE')
    expect(themeApplier.current().styleId).toBe(DEFAULT_THEME)
  })

  it('叠加元素风格即时生效', () => {
    themeApplier.apply('qinglv')
    const result = themeApplier.applyAppearance({ cardStyle: 'glass', bgPattern: 'grid', radius: 'lg' })
    expect(result.ok).toBe(true)
    const preference = themeApplier.current()
    expect(preference.cardStyle).toBe('glass')
    expect(preference.bgPattern).toBe('grid')
    expect(preference.radius).toBe('lg')
  })

  it('非法主色格式被拒绝', () => {
    const result = themeApplier.applyAppearance({ customPrimary: 'not-a-color' })
    expect(result.ok).toBe(false)
    if (!result.ok) expect(result.code).toBe('INVALID_COLOR')
  })

  it('低对比度主色自动校正为可读色', () => {
    const result = themeApplier.applyAppearance({ customPrimary: '#eeeeee' })
    expect(result.ok).toBe(true)
    expect(themeApplier.current().customPrimary).not.toBe('#eeeeee')
  })

  it('恢复默认外观保留当前风格', () => {
    themeApplier.apply('ocean')
    themeApplier.applyAppearance({ cardStyle: 'outline' })
    const result = themeApplier.reset()
    expect(result.ok).toBe(true)
    expect(themeApplier.current().styleId).toBe('ocean')
    expect(themeApplier.current().cardStyle).toBe('default')
  })

  it('跟随系统时切换到同组匹配明暗的风格', () => {
    Object.defineProperty(globalThis, 'window', {
      value: { matchMedia: () => ({ matches: true }), dispatchEvent: () => true },
      configurable: true
    })
    themeApplier.apply('qinglv')
    const result = themeApplier.applyAppearance({ colorSchemeMode: 'follow-system' })
    expect(result.ok).toBe(true)
    expect(themeApplier.current().styleId).toBe('midnight')
    expect(themeApplier.preferenceStyleId()).toBe('qinglv')
  })
})