/**
 * SystemSchemeWatcher · 明暗三态解析与系统偏好监听
 * follow-theme：跟随所选风格自身基调；follow-system：跟随操作系统；manual：固定为风格定义基调。
 */
import type { ColorSchemeMode, ColorScheme } from '@/types/style'

export class SystemSchemeWatcher {
  resolve(mode: ColorSchemeMode, styleScheme: ColorScheme): ColorScheme {
    if (mode === 'follow-system') {
      return this.systemScheme()
    }
    return styleScheme
  }

  /** 当前系统明暗基调 */
  systemScheme(): ColorScheme {
    if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') {
      return 'light'
    }
    return window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light'
  }

  /** 订阅系统明暗变化，返回取消函数 */
  start(onChange: (resolved: ColorScheme) => void): () => void {
    if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') {
      return () => undefined
    }
    const mediaQuery = window.matchMedia('(prefers-color-scheme: dark)')
    const handler = (event: MediaQueryListEvent): void => {
      onChange(event.matches ? 'dark' : 'light')
    }
    if (typeof mediaQuery.addEventListener === 'function') {
      mediaQuery.addEventListener('change', handler)
      return () => mediaQuery.removeEventListener('change', handler)
    }
    mediaQuery.addListener(handler)
    return () => mediaQuery.removeListener(handler)
  }
}

export const systemSchemeWatcher = new SystemSchemeWatcher()