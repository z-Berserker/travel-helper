/**
 * ThemeChangeBus · 主题变更广播
 * 向后兼容现有 `wenlv-theme-change` window 自定义事件，供图表 / 地图等依赖组件重绘。
 */
import type { ThemeChangeEvent } from '@/types/style'
import type { ThemeChangeBus } from '@/types/style'

type ThemeChangeListener = (event: ThemeChangeEvent) => void

export class DefaultThemeChangeBus implements ThemeChangeBus {
  private readonly listeners = new Set<ThemeChangeListener>()

  emit(event: ThemeChangeEvent): void {
    this.listeners.forEach((listener) => {
      try {
        listener(event)
      } catch {
        /* 单个订阅者异常不影响其它订阅者 */
      }
    })
    if (typeof window !== 'undefined') {
      window.dispatchEvent(new CustomEvent('wenlv-theme-change', { detail: event.styleId }))
    }
  }

  subscribe(listener: ThemeChangeListener): () => void {
    this.listeners.add(listener)
    return () => this.listeners.delete(listener)
  }
}

export const themeChangeBus = new DefaultThemeChangeBus()