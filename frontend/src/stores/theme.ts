import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import type {
  AppearancePreference,
  ApplyResult,
  BgPattern,
  CardStyle,
  RadiusLevel,
  StyleDefinition,
  StyleGroup
} from '@/types/style'
import {
  DEFAULT_APPEARANCE,
  DEFAULT_THEME,
  APPEARANCE_STORAGE_KEY,
  THEME_STORAGE_KEY,
  styleGroupCatalog,
  styleRegistry,
  systemSchemeWatcher,
  themeApplier,
  themeChangeBus
} from '@/theme'

export type { CardStyle, BgPattern, RadiusLevel }
/** 兼容旧接口的圆角档位别名 */
export type RadiusStyle = RadiusLevel

/** 兼容旧接口的主题选项视图 */
export interface ThemeOption {
  key: string
  name: string
  desc: string
  /** 预览色板：[主色, 页面背景, 卡片背景] */
  colors: string[]
  dark?: boolean
  /** 主题分组：经典配色 / 特色风格（由 groupId 映射，兼容旧组件） */
  group?: 'classic' | 'special'
  definition?: StyleDefinition
}

export type AppearanceSettings = AppearancePreference

export { DEFAULT_APPEARANCE, DEFAULT_THEME, THEME_STORAGE_KEY, APPEARANCE_STORAGE_KEY }

function toThemeOption(definition: StyleDefinition): ThemeOption {
  return {
    key: definition.styleId,
    name: definition.name,
    desc: definition.description,
    colors: definition.thumbnail.swatches,
    dark: definition.scheme === 'dark',
    group: definition.groupId === 'visual' ? 'special' : 'classic',
    definition
  }
}

export const useThemeStore = defineStore('theme', () => {
  const initialPreference = themeApplier.current()
  const current = ref(initialPreference.styleId)
  const appearance = ref<AppearanceSettings>({ ...initialPreference })
  const definitions = ref<StyleDefinition[]>([...styleRegistry.list()])
  const styleGroups = computed<readonly StyleGroup[]>(() => styleGroupCatalog.groups())
  const themes = computed<ThemeOption[]>(() => definitions.value.map(toThemeOption))
  const currentTheme = computed<ThemeOption>(
    () => themes.value.find((item) => item.key === current.value) || themes.value[0]
  )
  const isDark = computed(() => {
    const definition = definitions.value.find((item) => item.styleId === current.value)
    if (!definition) return false
    return systemSchemeWatcher.resolve(appearance.value.colorSchemeMode, definition.scheme) === 'dark'
  })

  function syncFromApplier(): void {
    const preference = themeApplier.current()
    current.value = preference.styleId
    appearance.value = { ...preference }
    definitions.value = [...styleRegistry.list()]
  }

  // 注册中心变化（运行时新增/启停风格）与跨页主题变更均同步到响应式状态
  styleRegistry.on(() => {
    definitions.value = [...styleRegistry.list()]
  })
  themeChangeBus.subscribe(() => syncFromApplier())

  function getDefinition(styleId: string): StyleDefinition | undefined {
    return styleRegistry.get(styleId)
  }

  function apply(key: string): ApplyResult {
    const result = themeApplier.apply(key)
    syncFromApplier()
    return result
  }

  function init(): void {
    themeApplier.start()
    themeApplier.apply(themeApplier.preferenceStyleId())
    syncFromApplier()
  }

  function updateAppearance(patch: Partial<AppearanceSettings>): ApplyResult {
    const result = themeApplier.applyAppearance(patch)
    syncFromApplier()
    return result
  }

  function resetAppearance(): ApplyResult {
    const result = themeApplier.reset()
    syncFromApplier()
    return result
  }

  return {
    current,
    currentTheme,
    isDark,
    themes,
    styleGroups,
    definitions,
    appearance,
    getDefinition,
    apply,
    init,
    updateAppearance,
    resetAppearance
  }
})