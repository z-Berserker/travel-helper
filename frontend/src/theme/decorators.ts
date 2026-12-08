/**
 * StyleDecoratorRegistry · 装饰器注册表
 * 复杂特效（卡通描边 / 机甲切角 / 霓虹光效 / 像素块）注册为具名装饰器，
 * 风格定义通过 decorators 引用，新增特效无需改动核心渲染逻辑。
 */
import type { DecoratorKey } from '@/types/style'

export interface StyleDecoratorRegistry {
  has(key: DecoratorKey): boolean
  register(key: DecoratorKey, className: string): void
  classNameOf(key: DecoratorKey): string | undefined
  list(): readonly DecoratorKey[]
}

const BUILTIN_DECORATORS: ReadonlyArray<[DecoratorKey, string]> = [
  ['cartoon-outline', 'deco-cartoon-outline'],
  ['mecha-cut-corner', 'deco-mecha-cut-corner'],
  ['neon-glow', 'deco-neon-glow'],
  ['pixel-block', 'deco-pixel-block'],
  ['ink-paper', 'deco-ink-paper']
]

export class DefaultStyleDecoratorRegistry implements StyleDecoratorRegistry {
  private readonly map = new Map<DecoratorKey, string>()

  constructor(builtins: ReadonlyArray<[DecoratorKey, string]> = BUILTIN_DECORATORS) {
    builtins.forEach(([key, className]) => this.map.set(key, className))
  }

  has(key: DecoratorKey): boolean {
    return this.map.has(key)
  }

  register(key: DecoratorKey, className: string): void {
    if (!key || !className) return
    this.map.set(key, className)
  }

  classNameOf(key: DecoratorKey): string | undefined {
    return this.map.get(key)
  }

  list(): readonly DecoratorKey[] {
    return [...this.map.keys()]
  }
}

export const styleDecoratorRegistry = new DefaultStyleDecoratorRegistry()

/** 已注册装饰器对应的全部 CSS 类名（用于切换时清理） */
export function allDecoratorClassNames(): string[] {
  return [...new Set([...styleDecoratorRegistry.list()].map((key) => styleDecoratorRegistry.classNameOf(key) || ''))].filter(Boolean)
}