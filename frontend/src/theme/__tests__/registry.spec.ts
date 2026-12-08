import { describe, expect, it } from 'vitest'
import { DefaultStyleRegistry } from '../registry'
import { BUILTIN_STYLE_DEFINITIONS } from '../presets'
import type { StyleDefinition } from '@/types/style'

function preset(styleId: string): StyleDefinition {
  const definition = BUILTIN_STYLE_DEFINITIONS.find((item) => item.styleId === styleId)
  if (!definition) throw new Error(`missing preset: ${styleId}`)
  return JSON.parse(JSON.stringify(definition)) as StyleDefinition
}

describe('StyleRegistry', () => {
  it('注册默认停用，启用后进入可选清单', () => {
    const registry = new DefaultStyleRegistry()
    const result = registry.register(preset('qinglv'))
    expect(result.ok).toBe(true)
    if (!result.ok) return
    expect(result.enabled).toBe(false)
    expect(registry.list()).toHaveLength(0)
    registry.setEnabled('qinglv', true)
    expect(registry.list()).toHaveLength(1)
    expect(registry.list('classic')).toHaveLength(1)
  })

  it('重复标识被拒绝', () => {
    const registry = new DefaultStyleRegistry()
    registry.register(preset('qinglv'))
    const result = registry.register(preset('qinglv'))
    expect(result.ok).toBe(false)
    if (!result.ok) {
      expect(result.report.issues.some((item) => item.code === 'DEF_DUPLICATE_ID')).toBe(true)
    }
  })

  it('删除后标识进入 tombstone，不可复用', () => {
    const registry = new DefaultStyleRegistry()
    registry.register(preset('ocean'))
    registry.remove('ocean')
    const result = registry.register(preset('ocean'))
    expect(result.ok).toBe(false)
  })

  it('更新保持原有启用状态并重新校验', () => {
    const registry = new DefaultStyleRegistry()
    const registered = registry.register(preset('qinglv'))
    expect(registered.ok).toBe(true)
    registry.setEnabled('qinglv', true)
    const updated = registry.update('qinglv', { description: '新的描述' })
    expect(updated.ok).toBe(true)
    if (updated.ok) expect(updated.enabled).toBe(true)
    expect(registry.get('qinglv')?.description).toBe('新的描述')
  })

  it('更新不存在的风格返回失败', () => {
    const registry = new DefaultStyleRegistry()
    const result = registry.update('missing', { name: 'x' })
    expect(result.ok).toBe(false)
  })

  it('变更事件可被订阅与取消', () => {
    const registry = new DefaultStyleRegistry()
    const events: string[] = []
    const unsubscribe = registry.on((event) => events.push(`${event.type}:${event.styleId}`))
    registry.register(preset('qinglv'))
    unsubscribe()
    registry.setEnabled('qinglv', true)
    expect(events).toHaveLength(1)
    expect(events[0]).toBe('registered:qinglv')
  })
})