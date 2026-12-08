import { describe, expect, it } from 'vitest'
import { differentiationChecker } from '../differentiation'
import { BUILTIN_STYLE_DEFINITIONS } from '../presets'
import type { StyleDefinition } from '@/types/style'

function find(styleId: string): StyleDefinition {
  const definition = BUILTIN_STYLE_DEFINITIONS.find((item) => item.styleId === styleId)
  if (!definition) throw new Error(`missing preset: ${styleId}`)
  return JSON.parse(JSON.stringify(definition)) as StyleDefinition
}

describe('DifferentiationChecker', () => {
  it('卡通与机甲在四个维度均有差异', () => {
    const dims = differentiationChecker.differingDimensions(find('cartoon'), find('mecha'))
    expect(dims.length).toBe(4)
    expect(differentiationChecker.meetsDifference(find('cartoon'), find('mecha'))).toBe(true)
  })

  it('仅换色风格不满足多维差异', () => {
    const source = find('mecha')
    const colorOnly: StyleDefinition = {
      ...JSON.parse(JSON.stringify(source)),
      styleId: 'color_only',
      name: '仅换色',
      palette: { ...source.palette, primary: '#00ff00', accent: '#00aa00' }
    }
    expect(differentiationChecker.differingDimensions(colorOnly, source)).toEqual(['palette'])
    expect(differentiationChecker.meetsDifference(colorOnly, source)).toBe(false)
  })

  it('纹理参数变化也构成纹理维度差异', () => {
    const source = find('pixel')
    const variant: StyleDefinition = {
      ...JSON.parse(JSON.stringify(source)),
      texture: { type: 'pixel-block', params: { scale: '8px' } }
    }
    expect(differentiationChecker.differingDimensions(variant, source)).toContain('texture')
  })
})