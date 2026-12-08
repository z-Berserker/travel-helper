import { afterEach, describe, expect, it } from 'vitest'
import { SystemSchemeWatcher } from '../systemScheme'

const originalWindow = globalThis.window

afterEach(() => {
  if (originalWindow === undefined) {
    Reflect.deleteProperty(globalThis, 'window')
  } else {
    globalThis.window = originalWindow
  }
})

describe('SystemSchemeWatcher', () => {
  it('跟随主题时使用风格自身基调', () => {
    const watcher = new SystemSchemeWatcher()
    expect(watcher.resolve('follow-theme', 'dark')).toBe('dark')
    expect(watcher.resolve('follow-theme', 'light')).toBe('light')
  })

  it('手动模式固定为风格定义基调', () => {
    const watcher = new SystemSchemeWatcher()
    expect(watcher.resolve('manual', 'light')).toBe('light')
  })

  it('跟随系统时读取 prefers-color-scheme', () => {
    Object.defineProperty(globalThis, 'window', {
      value: { matchMedia: () => ({ matches: true }) },
      configurable: true
    })
    const watcher = new SystemSchemeWatcher()
    expect(watcher.resolve('follow-system', 'light')).toBe('dark')
  })

  it('无浏览器环境时回退浅色', () => {
    Object.defineProperty(globalThis, 'window', { value: undefined, configurable: true })
    const watcher = new SystemSchemeWatcher()
    expect(watcher.resolve('follow-system', 'dark')).toBe('light')
  })
})