import { afterEach, beforeEach, describe, expect, it } from 'vitest'
import { themeApplier } from '../applier'

interface FakeElement {
  attributes: Map<string, string>
  classes: Set<string>
  styles: Map<string, string>
  setAttribute: (name: string, value: string) => void
  classList: {
    toggle: (name: string, force?: boolean) => void
    add: (name: string) => void
    remove: (name: string) => void
  }
  style: {
    setProperty: (name: string, value: string) => void
    colorScheme: string
  }
}

let fakeRoot: FakeElement

beforeEach(() => {
  const attributes = new Map<string, string>()
  const classes = new Set<string>()
  const styles = new Map<string, string>()
  fakeRoot = {
    attributes,
    classes,
    styles,
    setAttribute(name, value) {
      attributes.set(name, value)
    },
    classList: {
      toggle(name, force) {
        if (force === false) {
          classes.delete(name)
        } else {
          classes.add(name)
        }
      },
      add(name) {
        classes.add(name)
      },
      remove(name) {
        classes.delete(name)
      }
    },
    style: {
      setProperty(name, value) {
        styles.set(name, value)
      },
      colorScheme: ''
    }
  }
  Object.defineProperty(globalThis, 'document', {
    value: { documentElement: fakeRoot },
    configurable: true
  })
})

afterEach(() => {
  Reflect.deleteProperty(globalThis, 'document')
})

describe('ThemeApplier DOM 写入', () => {
  it('切换风格写入 data-*、CSS 变量与装饰器类', () => {
    const result = themeApplier.apply('cartoon')
    expect(result.ok).toBe(true)
    expect(fakeRoot.attributes.get('data-theme')).toBe('cartoon')
    expect(fakeRoot.styles.get('--wenlv-primary')).toBe('#ff7a45')
    expect(fakeRoot.classes.has('deco-cartoon-outline')).toBe(true)
    expect(fakeRoot.classes.has('dark')).toBe(false)
  })

  it('切换风格清理旧装饰器类并更新暗色标记', () => {
    themeApplier.apply('cartoon')
    themeApplier.apply('mecha')
    expect(fakeRoot.classes.has('deco-cartoon-outline')).toBe(false)
    expect(fakeRoot.classes.has('deco-mecha-cut-corner')).toBe(true)
    expect(fakeRoot.classes.has('dark')).toBe(true)
    expect(fakeRoot.attributes.get('data-theme')).toBe('mecha')
  })

  it('元素风格写入 data-* 属性', () => {
    themeApplier.applyAppearance({ cardStyle: 'glass', bgPattern: 'grid', radius: 'lg' })
    expect(fakeRoot.attributes.get('data-card-style')).toBe('glass')
    expect(fakeRoot.attributes.get('data-bg-pattern')).toBe('grid')
    expect(fakeRoot.attributes.get('data-radius')).toBe('lg')
  })
})