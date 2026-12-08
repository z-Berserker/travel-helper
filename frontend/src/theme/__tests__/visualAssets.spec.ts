import fs from 'node:fs'
import { fileURLToPath } from 'node:url'
import { describe, expect, it } from 'vitest'

const cssPath = fileURLToPath(new URL('../../styles/textures.css', import.meta.url))
const css = fs.readFileSync(cssPath, 'utf8')

describe('视觉强化样式资产', () => {
  it('为全部装饰器提供纹理叠加层', () => {
    for (const className of [
      'deco-cartoon-outline',
      'deco-mecha-cut-corner',
      'deco-neon-glow',
      'deco-pixel-block',
      'deco-ink-paper'
    ]) {
      expect(css).toContain(`html.${className} #app::before`)
    }
  })

  it('纹理不透明度位于 0.06~0.18 可感知区间', () => {
    expect(css).toContain('--wenlv-texture-opacity')
    expect(css).toContain('0.18')
    expect(css).toContain('0.06')
  })

  it('覆盖登录/注册卡片与主要组件', () => {
    for (const selector of [
      '.login-card',
      '.register-card',
      '.el-table',
      '.el-input__wrapper',
      '.el-dialog',
      '.el-drawer',
      '.el-tag',
      '.el-pagination',
      '.chart-card'
    ]) {
      expect(css).toContain(selector)
    }
  })

  it('输出字体、边框、阴影与材质/图标令牌选择器', () => {
    for (const token of [
      '--wenlv-heading-font',
      '--wenlv-border-width',
      '--wenlv-card-shadow',
      "data-material='glass'",
      "data-material='metal'",
      "data-material='paper'",
      "data-material='pixel'",
      "data-icon-style='glow'",
      "data-icon-style='pixel'"
    ]) {
      expect(css).toContain(token)
    }
  })

  it('不包含外链资源', () => {
    expect(css).not.toMatch(/url\(\s*https?:/i)
  })
})