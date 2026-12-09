/**
 * vue-i18n 入口：中/英双语切换。
 * 语言持久化在 localStorage（wenlv-locale），默认跟随浏览器语言，回退 zh-CN。
 * Element Plus 的 locale 在 main.ts 中随语言联动。
 */
import { createI18n } from 'vue-i18n'
import zh from './zh'
import en from './en'

export type AppLocale = 'zh-CN' | 'en-US'

const STORAGE_KEY = 'wenlv-locale'

export function resolveInitialLocale(): AppLocale {
  try {
    const saved = localStorage.getItem(STORAGE_KEY)
    if (saved === 'zh-CN' || saved === 'en-US') {
      return saved
    }
    const browser = (navigator.language || 'zh-CN').toLowerCase()
    return browser.startsWith('en') ? 'en-US' : 'zh-CN'
  } catch {
    return 'zh-CN'
  }
}

export function persistLocale(locale: AppLocale): void {
  try {
    localStorage.setItem(STORAGE_KEY, locale)
    document.documentElement.lang = locale
  } catch {
    /* 忽略 */
  }
}

const i18n = createI18n({
  legacy: false,
  globalInjection: true,
  locale: resolveInitialLocale(),
  fallbackLocale: 'zh-CN',
  messages: { 'zh-CN': zh, 'en-US': en }
})

export default i18n
