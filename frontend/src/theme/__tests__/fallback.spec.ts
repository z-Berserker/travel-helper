import { afterEach, describe, expect, it } from 'vitest'
import { ResourceFallback, StyleFallback } from '../fallback'
import { setThemeNotifier } from '../notify'
import { DEFAULT_THEME } from '../constants'

const messages: string[] = []

afterEach(() => {
  messages.length = 0
  setThemeNotifier(() => undefined)
})

describe('降级与容错', () => {
  it('资源失败降级提示去重', () => {
    setThemeNotifier((message) => messages.push(message))
    const fallback = new ResourceFallback()
    fallback.onTextureLoadFail('cartoon', 'dots')
    fallback.onTextureLoadFail('cartoon', 'dots')
    expect(messages).toHaveLength(1)
    expect(messages[0]).toContain('部分装饰资源加载失败')
  })

  it('风格失效回退默认并提示', () => {
    setThemeNotifier((message) => messages.push(message))
    const fallback = new StyleFallback()
    const styleId = fallback.fallbackToDefault('STYLE_UNAVAILABLE')
    expect(styleId).toBe(DEFAULT_THEME)
    expect(messages[0]).toContain('原主题不可用')
  })
})