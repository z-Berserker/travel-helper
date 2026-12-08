<template>
  <el-dropdown trigger="click" class="theme-switcher" @command="onSelect">
    <button class="theme-trigger" :class="{ compact }" type="button" :title="`当前主题：${current.name}`">
      <span class="theme-icon">🎨</span>
      <template v-if="!compact">
        <span class="theme-label">{{ current.name }}</span>
        <span class="theme-caret">▾</span>
      </template>
    </button>
    <template #dropdown>
      <el-dropdown-menu class="theme-dropdown">
        <div class="theme-dropdown-title">选择界面风格</div>
        <template v-for="group in themeGroups" :key="group.groupId">
          <div class="theme-group-label">{{ group.name }}</div>
          <el-dropdown-item
            v-for="item in themesOf(group.groupId)"
            :key="item.key"
            :command="item.key"
            class="theme-option"
            :class="{ active: item.key === current.key }"
          >
            <span class="theme-thumb" :data-preview="item.definition?.thumbnail.previewToken">
              <i v-for="(color, index) in item.colors" :key="index" :style="{ background: color }"></i>
            </span>
            <span class="theme-meta">
              <span class="theme-name">{{ item.name }}</span>
              <span class="theme-desc">{{ item.desc }}</span>
            </span>
            <button
              class="theme-detail-btn"
              type="button"
              title="查看风格详情"
              @click.stop.prevent="openDetail(item.key)"
            >
              ⓘ
            </button>
            <span v-if="item.key === current.key" class="theme-check">✓</span>
          </el-dropdown-item>
        </template>
        <div class="theme-divider"></div>
        <el-dropdown-item command="__studio__" class="theme-studio-entry">
          <span class="studio-icon">⚙️</span>
          <span class="theme-meta">
            <span class="theme-name">自定义外观</span>
            <span class="theme-desc">卡片风格 · 背景元素 · 主色 · 圆角 · 明暗</span>
          </span>
        </el-dropdown-item>
      </el-dropdown-menu>
    </template>
  </el-dropdown>
  <ThemeStudio v-model="studioOpen" @show-detail="openDetail" />
  <StyleDetailPanel v-model="detailOpen" :style-id="detailStyleId" />
  <transition name="theme-flash">
    <div v-if="switchFlash" class="theme-flash">
      <span class="theme-flash-icon">{{ switchFlash.icon }}</span>
      <span class="theme-flash-name">{{ switchFlash.name }}</span>
    </div>
  </transition>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { useThemeStore } from '@/stores/theme'
import type { StyleGroupId } from '@/types/style'
import ThemeStudio from './ThemeStudio.vue'
import StyleDetailPanel from './StyleDetailPanel.vue'

withDefaults(defineProps<{ compact?: boolean }>(), { compact: false })

const themeStore = useThemeStore()
const themes = computed(() => themeStore.themes)
const themeGroups = computed(() => themeStore.styleGroups)
const current = computed(() => themeStore.currentTheme)
const studioOpen = ref(false)
const detailOpen = ref(false)
const detailStyleId = ref('')
const switchFlash = ref<{ name: string; icon: string } | null>(null)
let flashTimer: ReturnType<typeof setTimeout> | undefined

onBeforeUnmount(() => {
  if (flashTimer) {
    clearTimeout(flashTimer)
  }
})

function themesOf(groupId: StyleGroupId) {
  return themes.value.filter((item) => (item.definition?.groupId || 'classic') === groupId)
}

function openDetail(key: string) {
  detailStyleId.value = key
  detailOpen.value = true
}

function onSelect(key: string) {
  if (key === '__studio__') {
    studioOpen.value = true
    return
  }
  if (key === current.value.key) {
    return
  }
  const result = themeStore.apply(key)
  if (!result.ok) {
    ElMessage({ message: result.message, type: 'warning', duration: 2200 })
    return
  }
  const target = themes.value.find((item) => item.key === key)
  if (target) {
    switchFlash.value = { name: target.name, icon: '✨' }
    if (flashTimer) {
      clearTimeout(flashTimer)
    }
    flashTimer = setTimeout(() => {
      switchFlash.value = null
    }, 900)
    ElMessage({ message: `已切换至「${target.name}」`, type: 'success', duration: 1600 })
  }
}
</script>

<style scoped>
.theme-trigger {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  height: 34px;
  padding: 0 12px;
  border: 1px solid var(--wenlv-border);
  border-radius: 17px;
  background: var(--wenlv-card-bg);
  color: var(--wenlv-text);
  font-size: 13px;
  cursor: pointer;
  transition: background-color 0.2s ease, border-color 0.2s ease, color 0.2s ease;
}

.theme-trigger:hover {
  background: var(--wenlv-hover-bg);
  border-color: var(--wenlv-primary);
  color: var(--wenlv-primary);
}

.theme-trigger.compact {
  width: 36px;
  height: 36px;
  padding: 0;
  justify-content: center;
  border-radius: 50%;
  font-size: 16px;
  box-shadow: var(--wenlv-shadow);
}

.theme-icon {
  font-size: 15px;
  line-height: 1;
}

.theme-label {
  max-width: 88px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.theme-caret {
  color: var(--wenlv-muted);
  font-size: 11px;
}

.theme-dropdown {
  padding: 6px;
  max-height: 72vh;
  overflow-y: auto;
}

.theme-group-label {
  padding: 8px 12px 4px;
  font-size: 11px;
  font-weight: 600;
  letter-spacing: 0.5px;
  color: var(--wenlv-muted);
}

.theme-dropdown-title {
  padding: 8px 12px 6px;
  font-size: 12px;
  color: var(--wenlv-muted);
}

.theme-option {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 260px;
  padding: 9px 12px;
  border-radius: 8px;
}

.theme-option.active {
  background: var(--wenlv-active-bg);
}

.theme-thumb {
  position: relative;
  display: inline-flex;
  width: 48px;
  height: 32px;
  border-radius: 7px;
  overflow: hidden;
  border: 1px solid var(--wenlv-border);
  flex-shrink: 0;
}

.theme-thumb i {
  flex: 1;
  height: 100%;
}

.theme-thumb::after {
  content: '';
  position: absolute;
  inset: 0;
  pointer-events: none;
}

.theme-thumb[data-preview='cartoon'] {
  border: 2px solid #2b2b2b;
  border-radius: 9px;
  box-shadow: 2px 2px 0 rgba(43, 43, 43, 0.8);
}

.theme-thumb[data-preview='cartoon']::after {
  background-image: radial-gradient(circle, rgba(255, 122, 69, 0.6) 1.4px, transparent 1.8px);
  background-size: 8px 8px;
}

.theme-thumb[data-preview='mecha'] {
  border-radius: 1px;
  clip-path: polygon(0 0, calc(100% - 9px) 0, 100% 9px, 100% 100%, 0 100%);
}

.theme-thumb[data-preview='mecha']::after {
  background-image: repeating-linear-gradient(45deg, rgba(255, 106, 0, 0.42) 0 2px, transparent 2px 6px);
}

.theme-thumb[data-preview='neon'] {
  box-shadow: 0 0 10px rgba(0, 229, 255, 0.45);
}

.theme-thumb[data-preview='neon']::after {
  background-image:
    linear-gradient(rgba(0, 229, 255, 0.45) 1px, transparent 1px),
    linear-gradient(90deg, rgba(0, 229, 255, 0.45) 1px, transparent 1px);
  background-size: 8px 8px;
}

.theme-thumb[data-preview='pixel'] {
  border-radius: 0;
  border: 2px solid #4a4b6d;
  box-shadow: 2px 2px 0 rgba(0, 0, 0, 0.6);
}

.theme-thumb[data-preview='pixel']::after {
  background-image: conic-gradient(
    from 0deg at 0 0,
    rgba(255, 217, 61, 0.3) 0 25%,
    transparent 0 50%,
    rgba(255, 217, 61, 0.3) 0 75%,
    transparent 0
  );
  background-size: 8px 8px;
}

.theme-thumb[data-preview='ink']::after {
  background-image: repeating-linear-gradient(0deg, rgba(86, 107, 99, 0.28) 0 1px, transparent 1px 4px);
}

.theme-flash {
  position: fixed;
  left: 50%;
  top: 50%;
  z-index: 4000;
  transform: translate(-50%, -50%);
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 14px 26px;
  border-radius: 999px;
  background: color-mix(in srgb, var(--wenlv-card-bg) 88%, transparent);
  color: var(--wenlv-text);
  border: 1px solid var(--wenlv-primary);
  box-shadow: 0 18px 50px rgba(0, 0, 0, 0.25), 0 0 24px color-mix(in srgb, var(--wenlv-primary) 30%, transparent);
  backdrop-filter: blur(12px);
  pointer-events: none;
  font-size: 15px;
  font-weight: 600;
}

.theme-flash-icon {
  font-size: 18px;
}

.theme-flash-enter-active,
.theme-flash-leave-active {
  transition: opacity 0.22s ease, transform 0.22s ease;
}

.theme-flash-enter-from,
.theme-flash-leave-to {
  opacity: 0;
  transform: translate(-50%, -50%) scale(0.88);
}

.theme-meta {
  display: flex;
  flex-direction: column;
  gap: 2px;
  flex: 1;
  min-width: 0;
}

.theme-name {
  font-size: 13px;
  font-weight: 600;
  color: var(--wenlv-text);
  line-height: 1.2;
}

.theme-desc {
  font-size: 11px;
  color: var(--wenlv-muted);
  line-height: 1.2;
}

.theme-detail-btn {
  flex-shrink: 0;
  width: 22px;
  height: 22px;
  padding: 0;
  border: none;
  border-radius: 50%;
  background: transparent;
  color: var(--wenlv-muted);
  cursor: pointer;
  font-size: 13px;
  line-height: 22px;
}

.theme-detail-btn:hover {
  background: var(--wenlv-primary-soft);
  color: var(--wenlv-primary);
}

.theme-check {
  color: var(--wenlv-primary);
  font-weight: 700;
  flex-shrink: 0;
}

.theme-divider {
  height: 1px;
  margin: 6px 8px;
  background: var(--wenlv-border-weak);
}

.theme-studio-entry {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 260px;
  padding: 9px 12px;
  border-radius: 8px;
}

.studio-icon {
  font-size: 15px;
  line-height: 1;
}
</style>