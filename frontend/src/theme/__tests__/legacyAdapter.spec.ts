import { describe, expect, it } from 'vitest'
import { legacyThemeToStyleDefinition, legacyGroupToGroupId } from '../legacyAdapter'

describe('legacyAdapter', () => {
  it('旧主题分组映射为经典/视觉分组', () => {
    expect(legacyGroupToGroupId('classic')).toBe('classic')
    expect(legacyGroupToGroupId('special')).toBe('visual')
    expect(legacyGroupToGroupId(undefined)).toBe('classic')
  })

  it('旧 ThemeOption 可迁移为完整四维度定义', () => {
    const definition = legacyThemeToStyleDefinition({
      key: 'legacy_theme',
      name: '旧主题',
      desc: '旧描述',
      colors: ['#123456', '#f5f5f5', '#ffffff'],
      dark: false,
      group: 'special'
    })
    expect(definition.styleId).toBe('legacy_theme')
    expect(definition.groupId).toBe('visual')
    expect(definition.scheme).toBe('light')
    expect(definition.thumbnail.swatches).toEqual(['#123456', '#f5f5f5', '#ffffff'])
    expect(definition.texture.type).toBe('solid')
    expect(definition.image.renderMode).toBe('photo')
    expect(definition.form.radiusLevel).toBe('lg')
  })
})