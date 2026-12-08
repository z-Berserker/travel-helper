/**
 * legacyAdapter · 旧 ThemeOption → StyleDefinition 兼容适配
 * 保证存量风格数据可平滑迁移：colors 三点色板迁移为 thumbnail.swatches。
 */
import type { StyleDefinition } from '@/types/style'

export interface LegacyThemeOption {
  key: string
  name: string
  desc: string
  colors: string[]
  dark?: boolean
  group?: 'classic' | 'special'
}

export function legacyGroupToGroupId(group: LegacyThemeOption['group']): 'classic' | 'visual' {
  return group === 'special' ? 'visual' : 'classic'
}

/** 将旧主题选项补齐为完整四维度定义（仅用于迁移兜底） */
export function legacyThemeToStyleDefinition(option: LegacyThemeOption): StyleDefinition {
  const [primary = '#0e9f8a', pageBg = '#f3f8f6', cardBg = '#ffffff'] = option.colors || []
  return {
    styleId: option.key,
    name: option.name,
    description: option.desc,
    groupId: legacyGroupToGroupId(option.group),
    scheme: option.dark ? 'dark' : 'light',
    version: 1,
    enabled: true,
    palette: {
      primary,
      accent: primary,
      pageBg,
      cardBg,
      text: option.dark ? '#e7edf7' : '#1f2d29',
      border: option.dark ? '#273346' : '#dfe9e5'
    },
    texture: { type: 'solid', params: {} },
    image: { renderMode: 'photo', iconStyle: 'natural', decorationRule: '实景照片' },
    form: { radiusLevel: 'lg', borderStyle: 'thin', shadowStyle: 'soft', fontFamily: 'sans', material: 'smooth' },
    thumbnail: { swatches: option.colors.slice(0, 3), previewToken: option.key },
    applicableScenes: ['常规业务浏览'],
    pros: ['通用性强'],
    cons: ['视觉个性较弱'],
    decorators: []
  }
}