/**
 * StyleRegistry · 风格注册中心
 * 风格的唯一入口：注册 / 更新 / 启停 / 分组查询 / 变更事件。
 * 注册默认停用，校验通过后需显式 setEnabled(true) 才会进入用户可选清单。
 */
import type {
  StyleDefinition,
  StyleId,
  StyleGroupId,
  StyleRegistrationResult,
  StyleRegistry,
  StyleRegistryEvent,
  StyleValidationReport
} from '@/types/style'
import { definitionSanitizer } from './sanitizer'
import { styleValidator } from './validator'
import { BUILTIN_STYLE_DEFINITIONS } from './presets'

function failedReport(code: 'DEF_DUPLICATE_ID' | 'DEF_MISSING_FIELD' | 'DEF_UNSAFE_CONTENT' | 'STYLE_UNAVAILABLE', message: string): StyleValidationReport {
  return { valid: false, issues: [{ code, message }] }
}

export class DefaultStyleRegistry implements StyleRegistry {
  private readonly definitions = new Map<StyleId, StyleDefinition>()
  private readonly tombstones = new Set<StyleId>()
  private readonly listeners = new Set<(event: StyleRegistryEvent) => void>()

  register(def: StyleDefinition): StyleRegistrationResult {
    const sanitized = definitionSanitizer.sanitize(def)
    if (!sanitized.ok) {
      const message = sanitized.code === 'DEF_UNSAFE_CONTENT'
        ? '定义包含不被允许的内容，无法注册'
        : '定义不完整或字段格式非法，无法注册'
      return { ok: false, report: failedReport(sanitized.code === 'DEF_UNSAFE_CONTENT' ? 'DEF_UNSAFE_CONTENT' : 'DEF_MISSING_FIELD', message) }
    }
    const clean = sanitized.def
    if (this.definitions.has(clean.styleId) || this.tombstones.has(clean.styleId)) {
      return { ok: false, report: failedReport('DEF_DUPLICATE_ID', '风格标识已存在，请更换') }
    }
    clean.enabled = false
    const report = styleValidator.validate(clean, [...this.definitions.values()])
    if (!report.valid) {
      return { ok: false, report }
    }
    this.definitions.set(clean.styleId, clean)
    this.emit({ type: 'registered', styleId: clean.styleId })
    return { ok: true, styleId: clean.styleId, enabled: false }
  }

  update(id: StyleId, patch: Partial<StyleDefinition>): StyleRegistrationResult {
    const existing = this.definitions.get(id)
    if (!existing) {
      return { ok: false, report: failedReport('STYLE_UNAVAILABLE', '待更新的风格不存在') }
    }
    const merged: StyleDefinition = { ...existing, ...patch, styleId: id }
    const sanitized = definitionSanitizer.sanitize(merged)
    if (!sanitized.ok) {
      const message = sanitized.code === 'DEF_UNSAFE_CONTENT'
        ? '定义包含不被允许的内容，无法注册'
        : '定义不完整或字段格式非法，无法注册'
      return { ok: false, report: failedReport(sanitized.code === 'DEF_UNSAFE_CONTENT' ? 'DEF_UNSAFE_CONTENT' : 'DEF_MISSING_FIELD', message) }
    }
    const clean = sanitized.def
    clean.enabled = existing.enabled
    const others = [...this.definitions.values()].filter((item) => item.styleId !== id)
    const report = styleValidator.validate(clean, others)
    if (!report.valid) {
      return { ok: false, report }
    }
    this.definitions.set(id, clean)
    this.emit({ type: 'updated', styleId: id })
    return { ok: true, styleId: id, enabled: clean.enabled }
  }

  setEnabled(id: StyleId, enabled: boolean): void {
    const def = this.definitions.get(id)
    if (!def) return
    def.enabled = enabled
    this.emit({ type: enabled ? 'enabled' : 'disabled', styleId: id })
  }

  get(id: StyleId): StyleDefinition | undefined {
    return this.definitions.get(id)
  }

  list(group?: StyleGroupId, includeDisabled = false): readonly StyleDefinition[] {
    return [...this.definitions.values()].filter((item) => {
      if (group && item.groupId !== group) return false
      if (!includeDisabled && !item.enabled) return false
      return true
    })
  }

  on(listener: (event: StyleRegistryEvent) => void): () => void {
    this.listeners.add(listener)
    return () => this.listeners.delete(listener)
  }

  /** 删除风格（保留 tombstone 防标识复用） */
  remove(id: StyleId): void {
    if (!this.definitions.has(id)) return
    this.definitions.delete(id)
    this.tombstones.add(id)
  }

  private emit(event: StyleRegistryEvent): void {
    this.listeners.forEach((listener) => {
      try {
        listener(event)
      } catch {
        /* 单个订阅者异常不影响注册流程 */
      }
    })
  }
}

export const styleRegistry = new DefaultStyleRegistry()

let builtinLoaded = false

/** 加载内置预置风格：经安全消毒 + 校验后注册并启用 */
export function ensureBuiltinStyles(): void {
  if (builtinLoaded) return
  builtinLoaded = true
  for (const definition of BUILTIN_STYLE_DEFINITIONS) {
    const result = styleRegistry.register(definition)
    if (result.ok) {
      styleRegistry.setEnabled(result.styleId, true)
    } else {
      console.warn(`[theme] 内置风格「${definition.styleId}」注册失败`, result.report.issues)
    }
  }
}

ensureBuiltinStyles()