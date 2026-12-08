/**
 * StyleGroupCatalog · 风格分组目录
 * 内置「经典配色组」与「视觉风格组」，支持扩展分组。
 */
import type { StyleGroup, StyleGroupId } from '@/types/style'

export const DEFAULT_GROUP_ID: StyleGroupId = 'classic'

const GROUPS: StyleGroup[] = [
  {
    groupId: 'classic',
    name: '经典配色组',
    description: '以配色与明暗为主，纹理与形态克制、通用',
    order: 1
  },
  {
    groupId: 'visual',
    name: '视觉风格组',
    description: '在配色、纹理、图像与形态上具备显著差异的沉浸式风格',
    order: 2
  }
]

export class StyleGroupCatalog {
  private readonly groupsMap = new Map<StyleGroupId, StyleGroup>()

  constructor(groups: StyleGroup[] = GROUPS) {
    groups.forEach((group) => this.groupsMap.set(group.groupId, { ...group }))
  }

  groups(): readonly StyleGroup[] {
    return [...this.groupsMap.values()].sort((a, b) => a.order - b.order)
  }

  resolveGroup(styleId: StyleGroupId): StyleGroup | undefined {
    return this.groupsMap.get(styleId)
  }

  register(group: StyleGroup): void {
    this.groupsMap.set(group.groupId, { ...group })
  }
}

export const styleGroupCatalog = new StyleGroupCatalog()