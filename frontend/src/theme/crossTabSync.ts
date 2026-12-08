/**
 * CrossTabThemeSync · 同源多页面主题同步
 * 优先使用 BroadcastChannel；同时兜底监听 localStorage storage 事件。
 */
import type { ThemeChangeEvent } from '@/types/style'
import { APPEARANCE_STORAGE_KEY, THEME_STORAGE_KEY } from './constants'

const CHANNEL_NAME = 'wenlv-theme-sync'

export class CrossTabThemeSync {
  private channel: BroadcastChannel | null = null

  start(onRemoteChange: (event: ThemeChangeEvent) => void): () => void {
    if (typeof window === 'undefined') {
      return () => undefined
    }

    const handlePayload = (payload: unknown): void => {
      if (!payload || typeof payload !== 'object') return
      const event = payload as Partial<ThemeChangeEvent>
      if (!event.styleId || !event.appearance) return
      onRemoteChange({
        styleId: event.styleId,
        appearance: event.appearance,
        source: 'remote'
      })
    }

    const storageHandler = (event: StorageEvent): void => {
      if (event.key !== APPEARANCE_STORAGE_KEY && event.key !== THEME_STORAGE_KEY) return
      try {
        const raw = localStorage.getItem(APPEARANCE_STORAGE_KEY)
        if (!raw) return
        const parsed = JSON.parse(raw) as Partial<ThemeChangeEvent>
        if (parsed && typeof parsed === 'object') {
          handlePayload({ ...parsed, source: 'remote' })
        }
      } catch {
        /* 无效存储内容忽略 */
      }
    }
    window.addEventListener('storage', storageHandler)

    if (typeof BroadcastChannel !== 'undefined') {
      try {
        this.channel = new BroadcastChannel(CHANNEL_NAME)
        this.channel.onmessage = (message: MessageEvent) => handlePayload(message.data)
      } catch {
        this.channel = null
      }
    }

    return () => {
      window.removeEventListener('storage', storageHandler)
      if (this.channel) {
        this.channel.close()
        this.channel = null
      }
    }
  }

  notifyLocal(event: ThemeChangeEvent): void {
    if (this.channel) {
      try {
        this.channel.postMessage(event)
      } catch {
        /* 通道关闭时忽略 */
      }
    }
  }
}

export const crossTabThemeSync = new CrossTabThemeSync()