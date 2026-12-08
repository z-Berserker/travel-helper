/**
 * 主题轻提示通道
 * 默认派发 window 事件，由应用入口注册 Element Plus 消息实现；核心逻辑保持框架无关。
 */
type ThemeNotifier = (message: string) => void

let notifier: ThemeNotifier | null = null

export function setThemeNotifier(next: ThemeNotifier): void {
  notifier = next
}

export function themeNotify(message: string): void {
  if (!message) return
  if (notifier) {
    notifier(message)
    return
  }
  if (typeof window !== 'undefined') {
    window.dispatchEvent(new CustomEvent('wenlv-theme-notice', { detail: message }))
  }
}