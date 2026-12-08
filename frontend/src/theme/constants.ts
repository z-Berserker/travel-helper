/**
 * 主题风格系统 · 常量与默认偏好
 */
import type { AppearancePreference } from '@/types/style'

export const THEME_STORAGE_KEY = 'wenlv-theme'
export const APPEARANCE_STORAGE_KEY = 'wenlv-appearance'
export const DEFAULT_THEME = 'qinglv'

export const DEFAULT_APPEARANCE: AppearancePreference = {
  styleId: DEFAULT_THEME,
  cardStyle: 'default',
  bgPattern: 'none',
  radius: 'md',
  customPrimary: '',
  colorSchemeMode: 'follow-theme'
}