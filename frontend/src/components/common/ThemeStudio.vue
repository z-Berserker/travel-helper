<template>
  <el-drawer
    :model-value="modelValue"
    title="外观自定义"
    size="400px"
    append-to-body
    class="theme-studio"
    @update:model-value="(value: boolean) => emit('update:modelValue', value)"
  >
    <div class="studio-body">
      <!-- 主题预设 -->
      <section class="studio-section">
        <h4 class="section-title">主题预设</h4>
        <template v-for="group in themeGroups" :key="group.groupId">
          <div class="theme-group-label">{{ group.name }}</div>
          <div class="theme-grid">
            <div v-for="item in themesOf(group.groupId)" :key="item.key" class="theme-card-wrap">
              <button
                type="button"
                class="theme-card"
                :class="{ active: item.key === themeStore.current }"
                :data-preview="item.definition?.thumbnail.previewToken"
                @click="selectTheme(item.key)"
              >
                <span class="theme-swatches">
                  <i v-for="(color, index) in item.colors" :key="index" :style="{ background: color }"></i>
                </span>
                <span class="theme-card-name">{{ item.name }}</span>
                <span v-if="item.key === themeStore.current" class="theme-card-check">✓</span>
              </button>
              <button class="theme-detail-link" type="button" @click="emit('show-detail', item.key)">详情</button>
            </div>
          </div>
        </template>
      </section>

      <!-- 明暗模式 -->
      <section class="studio-section">
        <h4 class="section-title">明暗模式</h4>
        <el-radio-group :model-value="appearance.colorSchemeMode" @update:model-value="onSchemeModeChange">
          <el-radio-button label="follow-theme">跟随主题</el-radio-button>
          <el-radio-button label="follow-system">跟随系统</el-radio-button>
          <el-radio-button label="manual">手动</el-radio-button>
        </el-radio-group>
        <p class="section-hint">深色主题叠加玻璃卡片时会自动提亮卡片，保证文字可读性。</p>
      </section>

      <!-- 自定义主色 -->
      <section class="studio-section">
        <h4 class="section-title">自定义主色</h4>
        <div class="color-row">
          <el-color-picker
            :model-value="appearance.customPrimary || currentColor"
            :predefine="PRESET_COLORS"
            @change="onColorChange"
          />
          <span class="color-hint">
            {{ appearance.customPrimary ? `自定义：${appearance.customPrimary}` : '跟随当前主题' }}
          </span>
          <el-button
            v-if="appearance.customPrimary"
            size="small"
            text
            type="primary"
            @click="applyAppearance({ customPrimary: '' })"
          >
            恢复主题色
          </el-button>
        </div>
        <p class="section-hint">对比度低于 4.5:1 时会自动校正为可读的近似色。</p>
      </section>

      <!-- 卡片风格 -->
      <section class="studio-section">
        <h4 class="section-title">卡片风格</h4>
        <div class="option-grid two-cols">
          <button
            v-for="opt in CARD_STYLES"
            :key="opt.value"
            type="button"
            class="option-card"
            :class="{ active: appearance.cardStyle === opt.value }"
            @click="applyAppearance({ cardStyle: opt.value })"
          >
            <span class="preview" :class="`preview-${opt.value}`"></span>
            <span class="option-label">{{ opt.label }}</span>
          </button>
        </div>
      </section>

      <!-- 背景元素 -->
      <section class="studio-section">
        <h4 class="section-title">背景元素</h4>
        <div class="option-grid three-cols">
          <button
            v-for="opt in BG_PATTERNS"
            :key="opt.value"
            type="button"
            class="option-card"
            :class="{ active: appearance.bgPattern === opt.value }"
            @click="applyAppearance({ bgPattern: opt.value })"
          >
            <span class="preview" :class="`bg-preview-${opt.value}`"></span>
            <span class="option-label">{{ opt.label }}</span>
          </button>
        </div>
      </section>

      <!-- 圆角风格 -->
      <section class="studio-section">
        <h4 class="section-title">圆角风格</h4>
        <el-radio-group :model-value="appearance.radius" @update:model-value="onRadiusChange">
          <el-radio-button label="sm">小圆角</el-radio-button>
          <el-radio-button label="md">标准</el-radio-button>
          <el-radio-button label="lg">大圆角</el-radio-button>
        </el-radio-group>
      </section>

      <div class="studio-footer">
        <el-button @click="resetAll">恢复默认外观</el-button>
      </div>
    </div>
  </el-drawer>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { ElMessage } from 'element-plus'
import {
  useThemeStore,
  type AppearanceSettings,
  type BgPattern,
  type CardStyle,
  type RadiusStyle
} from '@/stores/theme'
import type { ColorSchemeMode, StyleGroupId } from '@/types/style'

defineProps<{ modelValue: boolean }>()
const emit = defineEmits<{
  (event: 'update:modelValue', value: boolean): void
  (event: 'show-detail', styleId: string): void
}>()

const themeStore = useThemeStore()
const themes = computed(() => themeStore.themes)
const themeGroups = computed(() => themeStore.styleGroups)
const appearance = computed(() => themeStore.appearance)
const currentColor = computed(() => themeStore.currentTheme?.colors?.[0] || '#0e9f8a')

const PRESET_COLORS = [
  '#0e9f8a',
  '#2563eb',
  '#ea6a12',
  '#db4a87',
  '#566b63',
  '#7c9cff',
  '#7b5cf6',
  '#16a34a',
  '#dc2626',
  '#0891b2'
]

const CARD_STYLES: { value: CardStyle; label: string }[] = [
  { value: 'default', label: '默认卡片' },
  { value: 'glass', label: '玻璃拟态' },
  { value: 'outline', label: '描边风格' },
  { value: 'soft', label: '柔和阴影' }
]

const BG_PATTERNS: { value: BgPattern; label: string }[] = [
  { value: 'none', label: '纯净' },
  { value: 'aurora', label: '光晕' },
  { value: 'dots', label: '圆点' },
  { value: 'grid', label: '网格' },
  { value: 'waves', label: '波纹' }
]

function themesOf(groupId: StyleGroupId) {
  return themes.value.filter((item) => (item.definition?.groupId || 'classic') === groupId)
}

function applyAppearance(patch: Partial<AppearanceSettings>) {
  const result = themeStore.updateAppearance(patch)
  if (!result.ok) {
    ElMessage({ message: result.message, type: 'warning', duration: 2200 })
  }
}

function selectTheme(key: string) {
  const result = themeStore.apply(key)
  if (!result.ok) {
    ElMessage({ message: result.message, type: 'warning', duration: 2200 })
    return
  }
  const target = themes.value.find((item) => item.key === key)
  if (target) {
    ElMessage({ message: `已切换至「${target.name}」`, type: 'success', duration: 1600 })
  }
}

function onSchemeModeChange(value: string | number | boolean | undefined) {
  const mode = String(value || 'follow-theme') as ColorSchemeMode
  if (mode === 'follow-theme' || mode === 'follow-system' || mode === 'manual') {
    applyAppearance({ colorSchemeMode: mode })
  }
}

function onColorChange(color: string | null) {
  applyAppearance({ customPrimary: color || '' })
}

function onRadiusChange(value: string | number | boolean | undefined) {
  const radius = String(value || 'md') as RadiusStyle
  if (radius === 'sm' || radius === 'md' || radius === 'lg') {
    applyAppearance({ radius })
  }
}

function resetAll() {
  const result = themeStore.resetAppearance()
  if (!result.ok) {
    ElMessage({ message: result.message, type: 'warning', duration: 2200 })
  }
}
</script>

<style scoped>
.studio-body {
  display: flex;
  flex-direction: column;
  gap: 22px;
  padding-bottom: 12px;
}

.studio-section {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.section-title {
  margin: 0;
  font-size: 13px;
  font-weight: 600;
  color: var(--wenlv-text);
}

.section-hint {
  margin: 0;
  font-size: 11px;
  line-height: 1.5;
  color: var(--wenlv-muted);
}

.theme-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 8px;
}

.theme-card-wrap {
  position: relative;
}

.theme-card {
  display: flex;
  align-items: center;
  gap: 8px;
  width: 100%;
  padding: 9px 10px;
  border: 1px solid var(--wenlv-border);
  border-radius: 8px;
  background: var(--wenlv-card-bg);
  cursor: pointer;
  transition: border-color 0.18s ease, box-shadow 0.18s ease, background-color 0.18s ease;
  text-align: left;
}

.theme-card:hover {
  border-color: var(--wenlv-primary);
}

.theme-card[data-preview='cartoon'] {
  background-image: radial-gradient(circle, rgba(255, 122, 69, 0.28) 1px, transparent 1.5px);
  background-size: 10px 10px;
}

.theme-card[data-preview='mecha'] {
  background-image: repeating-linear-gradient(45deg, rgba(255, 106, 0, 0.14) 0 2px, transparent 2px 8px);
}

.theme-card[data-preview='neon'] {
  background-image:
    linear-gradient(rgba(0, 229, 255, 0.14) 1px, transparent 1px),
    linear-gradient(90deg, rgba(0, 229, 255, 0.14) 1px, transparent 1px);
  background-size: 12px 12px;
}

.theme-card[data-preview='pixel'] {
  background-image: conic-gradient(
    from 0deg at 0 0,
    rgba(255, 217, 61, 0.16) 0 25%,
    transparent 0 50%,
    rgba(255, 217, 61, 0.16) 0 75%,
    transparent 0
  );
  background-size: 8px 8px;
}

.theme-card[data-preview='ink'] {
  background-image: repeating-linear-gradient(0deg, rgba(86, 107, 99, 0.12) 0 1px, transparent 1px 5px);
}

.theme-card.active {
  border-color: var(--wenlv-primary);
  background: var(--wenlv-primary-soft);
  box-shadow: 0 0 0 2px var(--wenlv-primary-soft);
}

.theme-detail-link {
  position: absolute;
  top: 3px;
  right: 5px;
  padding: 0;
  border: none;
  background: transparent;
  color: var(--wenlv-muted);
  font-size: 10px;
  cursor: pointer;
}

.theme-detail-link:hover {
  color: var(--wenlv-primary);
}

.theme-group-label {
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.5px;
  color: var(--wenlv-muted);
  margin-top: 2px;
}

.theme-swatches {
  display: inline-flex;
  align-items: center;
  flex-shrink: 0;
}

.theme-swatches i {
  width: 12px;
  height: 12px;
  border-radius: 50%;
  border: 1px solid rgba(127, 127, 127, 0.28);
  margin-left: -4px;
}

.theme-swatches i:first-child {
  margin-left: 0;
}

.theme-card-name {
  font-size: 12px;
  color: var(--wenlv-text);
  flex: 1;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.theme-card-check {
  color: var(--wenlv-primary);
  font-weight: 700;
  font-size: 12px;
}

.color-row {
  display: flex;
  align-items: center;
  gap: 10px;
}

.color-hint {
  flex: 1;
  font-size: 12px;
  color: var(--wenlv-muted);
}

.option-grid {
  display: grid;
  gap: 8px;
}

.option-grid.two-cols {
  grid-template-columns: repeat(2, minmax(0, 1fr));
}

.option-grid.three-cols {
  grid-template-columns: repeat(3, minmax(0, 1fr));
}

.option-card {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 6px;
  padding: 10px 6px;
  border: 1px solid var(--wenlv-border);
  border-radius: 8px;
  background: var(--wenlv-card-bg);
  cursor: pointer;
  transition: border-color 0.18s ease, box-shadow 0.18s ease, background-color 0.18s ease;
}

.option-card:hover {
  border-color: var(--wenlv-primary);
}

.option-card.active {
  border-color: var(--wenlv-primary);
  background: var(--wenlv-primary-soft);
}

.preview {
  display: block;
  width: 100%;
  height: 34px;
  border-radius: 6px;
  background: var(--wenlv-card-bg);
}

.preview-default {
  border: 1px solid var(--wenlv-border);
}

.preview-glass {
  border: 1px solid color-mix(in srgb, var(--wenlv-card-bg) 55%, var(--wenlv-border));
  background: color-mix(in srgb, var(--wenlv-card-bg) 62%, transparent);
  backdrop-filter: blur(6px);
  box-shadow: 0 4px 12px rgba(15, 23, 42, 0.08);
}

.preview-outline {
  border: 2px solid var(--wenlv-primary);
  background: transparent;
}

.preview-soft {
  border: none;
  box-shadow: 0 6px 14px color-mix(in srgb, var(--wenlv-primary) 28%, transparent);
}

.bg-preview-none {
  border: 1px solid var(--wenlv-border);
  background: var(--wenlv-bg);
}

.bg-preview-aurora {
  border: 1px solid var(--wenlv-border);
  background:
    radial-gradient(60% 60% at 15% 20%, color-mix(in srgb, var(--wenlv-primary) 45%, transparent), transparent 70%),
    radial-gradient(60% 60% at 90% 90%, color-mix(in srgb, var(--wenlv-primary-dark) 35%, transparent), transparent 70%),
    var(--wenlv-bg);
}

.bg-preview-dots {
  border: 1px solid var(--wenlv-border);
  background-color: var(--wenlv-bg);
  background-image: radial-gradient(color-mix(in srgb, var(--wenlv-muted) 45%, transparent) 1px, transparent 1.5px);
  background-size: 10px 10px;
}

.bg-preview-grid {
  border: 1px solid var(--wenlv-border);
  background-color: var(--wenlv-bg);
  background-image:
    linear-gradient(to right, color-mix(in srgb, var(--wenlv-border) 85%, transparent) 1px, transparent 1px),
    linear-gradient(to bottom, color-mix(in srgb, var(--wenlv-border) 85%, transparent) 1px, transparent 1px);
  background-size: 12px 12px;
}

.bg-preview-waves {
  border: 1px solid var(--wenlv-border);
  background-color: var(--wenlv-bg);
  background-image: repeating-radial-gradient(
    circle at 50% 130%,
    transparent 0,
    transparent 12px,
    color-mix(in srgb, var(--wenlv-primary) 22%, transparent) 13px,
    transparent 15px
  );
}

.option-label {
  font-size: 11px;
  color: var(--wenlv-muted);
  white-space: nowrap;
}

.studio-footer {
  margin-top: 4px;
  padding-top: 16px;
  border-top: 1px solid var(--wenlv-border-weak);
}
</style>