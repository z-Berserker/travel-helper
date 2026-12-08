import { describe, expect, it } from 'vitest'
import { ContrastChecker, contrastChecker, isValidColor, mixColor, parseColor } from '../contrast'

describe('ContrastChecker', () => {
  it('黑白对比度为 21:1', () => {
    expect(contrastChecker.ratio('#000000', '#ffffff')).toBeCloseTo(21, 4)
  })

  it('相同颜色对比度为 1:1', () => {
    expect(contrastChecker.ratio('#0e9f8a', '#0e9f8a')).toBeCloseTo(1, 4)
  })

  it('AA 阈值为 4.5:1', () => {
    expect(contrastChecker.meets(4.5, 'AA')).toBe(true)
    expect(contrastChecker.meets(4.49, 'AA')).toBe(false)
  })

  it('suggestAccessible 返回满足 AA 的近似色', () => {
    const safe = new ContrastChecker().suggestAccessible('#cccccc', '#ffffff')
    expect(contrastChecker.meets(contrastChecker.ratio(safe, '#ffffff'), 'AA')).toBe(true)
  })

  it('已达标颜色原样返回', () => {
    expect(contrastChecker.suggestAccessible('#000000', '#ffffff')).toBe('#000000')
  })

  it('支持 3 位 hex、6 位 hex 与 rgb()', () => {
    expect(parseColor('#fff')).toEqual({ r: 255, g: 255, b: 255 })
    expect(parseColor('#0e9f8a')).toEqual({ r: 14, g: 159, b: 138 })
    expect(parseColor('rgb(14, 159, 138)')).toEqual({ r: 14, g: 159, b: 138 })
    expect(parseColor('not-a-color')).toBeNull()
    expect(isValidColor('#abc')).toBe(true)
    expect(isValidColor('transparent')).toBe(false)
  })

  it('mixColor 可按权重混合颜色', () => {
    expect(mixColor('#000000', 0.5, '#ffffff')).toBe('#808080')
  })
})