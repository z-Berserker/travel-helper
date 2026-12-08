/**
 * 降级与容错 · 资源降级 / 风格失效回退
 */
import type { StyleErrorCode, StyleId, TextureType } from '@/types/style'
import { APPEARANCE_STORAGE_KEY, DEFAULT_THEME, THEME_STORAGE_KEY } from './constants'
import { themeNotify } from './notify'

export class ResourceFallback {
  private notified = false

  /** 纹理/图像资源加载失败：降级纯色背景并轻提示（同一会话不重复打扰） */
  onTextureLoadFail(styleId: StyleId, texture: TextureType): void {
    void styleId
    void texture
    if (this.notified) return
    this.notified = true
    themeNotify('部分装饰资源加载失败，已降级展示')
    if (typeof window !== 'undefined') {
      window.setTimeout(() => {
        this.notified = false
      }, 4000)
    }
  }
}

export class StyleFallback {
  /** 偏好指向已下线/损坏风格：回退默认风格并清理无效偏好 */
  fallbackToDefault(reason: StyleErrorCode): StyleId {
    void reason
    try {
      if (typeof localStorage !== 'undefined') {
        localStorage.removeItem(THEME_STORAGE_KEY)
        localStorage.removeItem(APPEARANCE_STORAGE_KEY)
      }
    } catch {
      /* 存储不可用时静默 */
    }
    themeNotify('原主题不可用，已恢复默认')
    return DEFAULT_THEME
  }
}

export const resourceFallback = new ResourceFallback()
export const styleFallback = new StyleFallback()