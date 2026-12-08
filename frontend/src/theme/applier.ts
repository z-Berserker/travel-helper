/**
 * ThemeApplier · 主题应用编排
 * 编排「校验存在且启用 → 明暗解析 → 令牌生成 → 批量写 DOM → 持久化 → 广播」全流程。
 */
import type {
  AppearancePreference,
  ApplyResult,
  ColorScheme,
  StyleDefinition,
  ThemeChangeEvent,
  ThemeTokenSet
} from '@/types/style'
import { isBgPattern, isCardStyle, isColorSchemeMode, isRadiusLevel } from '@/types/style'
import { DEFAULT_APPEARANCE, DEFAULT_THEME, APPEARANCE_STORAGE_KEY, THEME_STORAGE_KEY } from './constants'
import { styleRegistry } from './registry'
import { themeTokenGenerator } from './tokenGenerator'
import { allDecoratorClassNames, styleDecoratorRegistry } from './decorators'
import { systemSchemeWatcher } from './systemScheme'
import { crossTabThemeSync } from './crossTabSync'
import { themeChangeBus } from './changeBus'
import { contrastChecker, isValidColor } from './contrast'
import { themeNotify } from './notify'

function readStoredPreference(): AppearancePreference {
  const fallback: AppearancePreference = { ...DEFAULT_APPEARANCE }
  if (typeof window === 'undefined') return fallback
  let storedTheme = ''
  let parsed: Partial<AppearancePreference> = {}
  let urlTheme = ''
  try {
    storedTheme = localStorage.getItem(THEME_STORAGE_KEY) || ''
    const raw = localStorage.getItem(APPEARANCE_STORAGE_KEY)
    if (raw) {
      parsed = JSON.parse(raw) as Partial<AppearancePreference>
    }
    const param = new URLSearchParams(window.location.search).get('theme')
    if (param && styleRegistry.get(param)?.enabled) {
      urlTheme = param
    }
  } catch {
    return fallback
  }
  const styleId =
    urlTheme ||
    (typeof parsed.styleId === 'string' && parsed.styleId ? parsed.styleId : storedTheme) ||
    DEFAULT_THEME
  return {
    styleId,
    cardStyle: isCardStyle(parsed.cardStyle || '') ? (parsed.cardStyle as AppearancePreference['cardStyle']) : 'default',
    bgPattern: isBgPattern(parsed.bgPattern || '') ? (parsed.bgPattern as AppearancePreference['bgPattern']) : 'none',
    radius: isRadiusLevel(parsed.radius || '') ? (parsed.radius as AppearancePreference['radius']) : 'md',
    customPrimary: typeof parsed.customPrimary === 'string' ? parsed.customPrimary : '',
    colorSchemeMode: isColorSchemeMode(parsed.colorSchemeMode || '')
      ? (parsed.colorSchemeMode as AppearancePreference['colorSchemeMode'])
      : 'follow-theme'
  }
}

export class ThemeApplier {
  private preference: AppearancePreference = readStoredPreference()
  private activeStyleId: string = this.preference.styleId
  private started = false
  private storageWarned = false

  /** 当前实际生效的偏好快照（styleId 为解析后实际应用的风格） */
  current(): Readonly<AppearancePreference> {
    return { ...this.preference, styleId: this.activeStyleId }
  }

  /** 用户选择的风格标识（未被"跟随系统"替换前） */
  preferenceStyleId(): string {
    return this.preference.styleId
  }

  /** 切换风格 */
  apply(styleId: string): ApplyResult {
    const style = styleRegistry.get(styleId)
    if (!style || !style.enabled) {
      this.preference = { ...DEFAULT_APPEARANCE, styleId: DEFAULT_THEME }
      this.commit('local')
      themeNotify('原主题不可用，已恢复默认')
      return { ok: false, code: 'STYLE_UNAVAILABLE', message: '原主题不可用，已恢复默认' }
    }
    this.preference = { ...this.preference, styleId }
    return this.commit('local')
  }

  /** 叠加元素风格（卡片 / 背景 / 圆角 / 主色 / 明暗模式） */
  applyAppearance(patch: Partial<AppearancePreference>): ApplyResult {
    let next: AppearancePreference = { ...this.preference, ...patch }
    if (patch.customPrimary !== undefined) {
      const custom = patch.customPrimary.trim()
      if (custom && !isValidColor(custom)) {
        return { ok: false, code: 'INVALID_COLOR', message: '主色格式非法，请重新选择' }
      }
      if (custom) {
        const style = styleRegistry.get(next.styleId)
        const background = style?.palette.cardBg || '#ffffff'
        if (!contrastChecker.meets(contrastChecker.ratio(custom, background), 'AA')) {
          const safe = contrastChecker.suggestAccessible(custom, background)
          next = { ...next, customPrimary: safe }
          themeNotify(`该颜色对比度不足，已自动校正为 ${safe}`)
        }
      }
    }
    this.preference = next
    return this.commit('local')
  }

  /** 恢复默认外观（保留当前风格） */
  reset(): ApplyResult {
    const styleId = this.preference.styleId
    this.preference = { ...DEFAULT_APPEARANCE, styleId }
    return this.commit('local')
  }

  /** 启动环境订阅：系统明暗变化 + 跨页同步 */
  start(): void {
    if (this.started || typeof window === 'undefined') return
    this.started = true

    systemSchemeWatcher.start(() => {
      if (this.preference.colorSchemeMode === 'follow-system') {
        this.commit('local', true)
      }
    })

    crossTabThemeSync.start((event) => {
      this.preference = { ...DEFAULT_APPEARANCE, ...event.appearance }
      this.commit('remote', true)
    })
  }

  private resolveStyle(): StyleDefinition {
    const preferred = styleRegistry.get(this.preference.styleId)
    let style: StyleDefinition
    if (preferred && preferred.enabled) {
      style = preferred
    } else {
      style = styleRegistry.get(DEFAULT_THEME) || styleRegistry.list()[0]
      this.preference = { ...this.preference, styleId: style.styleId }
    }

    // 跟随系统：自动切换到同组内明暗基调匹配的风格
    if (this.preference.colorSchemeMode === 'follow-system') {
      const systemScheme = systemSchemeWatcher.systemScheme()
      if (style.scheme !== systemScheme) {
        const match = styleRegistry.list(style.groupId).find((item) => item.scheme === systemScheme)
        if (match) {
          this.activeStyleId = match.styleId
          return match
        }
      }
    }

    this.activeStyleId = style.styleId
    return style
  }

  private commit(source: 'local' | 'remote', skipPersist = false): ApplyResult {
    const style = this.resolveStyle()
    const resolved = systemSchemeWatcher.resolve(this.preference.colorSchemeMode, style.scheme)
    const tokens = themeTokenGenerator.generate(style, this.preference, resolved)
    this.writeDom(tokens, resolved)
    if (!skipPersist) {
      this.persist()
    }
    const event: ThemeChangeEvent = {
      styleId: style.styleId,
      appearance: { ...this.preference },
      source
    }
    themeChangeBus.emit(event)
    if (source === 'local') {
      crossTabThemeSync.notifyLocal(event)
    }
    return { ok: true }
  }

  private writeDom(tokens: ThemeTokenSet, resolved: ColorScheme): void {
    if (typeof document === 'undefined') return
    const root = document.documentElement
    Object.entries(tokens.attributes).forEach(([name, value]) => root.setAttribute(name, value))
    root.classList.toggle('dark', resolved === 'dark')
    Object.entries(tokens.cssVars).forEach(([name, value]) => root.style.setProperty(name, value))
    allDecoratorClassNames().forEach((name) => root.classList.remove(name))
    tokens.decorators.forEach((key) => {
      const className = styleDecoratorRegistry.classNameOf(key)
      if (className) root.classList.add(className)
    })
    root.style.colorScheme = resolved
  }

  private persist(): void {
    if (typeof localStorage === 'undefined') return
    try {
      localStorage.setItem(THEME_STORAGE_KEY, this.preference.styleId)
      localStorage.setItem(APPEARANCE_STORAGE_KEY, JSON.stringify(this.preference))
    } catch {
      if (!this.storageWarned) {
        this.storageWarned = true
        themeNotify('当前环境无法保存偏好，下次进入可能恢复默认')
      }
    }
  }
}

export const themeApplier = new ThemeApplier()