<template>
  <transition name="slide-fade">
    <div v-if="visible && photo" class="culture-popup">
      <div class="popup-card">
        <!-- 关闭按钮 -->
        <button class="popup-close" @click="close">×</button>

        <!-- 顶部图片区 -->
        <div class="popup-hero" @click="previewVisible = true">
          <img v-if="photo.img" :src="photo.img" :alt="photo.name" class="hero-img" />
          <div v-else class="hero-fallback">暂无图片</div>
          <div class="hero-zoom-hint">🔍 点击查看大图</div>
        </div>

        <div class="popup-body">
          <!-- 标题行 -->
          <div class="popup-title-row">
            <h3 class="popup-title">{{ photo.name }}</h3>
            <span v-if="attraction?.heat" class="heat-badge">🔥{{ heatLabel }}</span>
          </div>

          <!-- 信息行 -->
          <div class="popup-info-row">
            <span class="info-item">📍 {{ photo.city || photo.name }}</span>
            <span v-if="attraction?.level" class="info-tag level">{{ attraction.level }}</span>
            <span v-if="attraction?.category" class="info-tag">{{ attraction.category }}</span>
            <span class="info-item">建议游玩 {{ suggestDays }}</span>
          </div>

          <!-- 文化简介 -->
          <div v-if="attraction?.description" class="popup-section">
            <div class="section-title">📖 景区简介</div>
            <p class="section-text">{{ attraction.description }}</p>
          </div>

          <!-- AI 生成的文化背景详情 -->
          <div class="popup-section ai-section">
            <div class="section-title">✨ 当地文化背景</div>
            <div v-if="aiLoading && !aiText" class="ai-skeleton">
              <div v-for="i in 4" :key="i" class="skeleton-line" :style="{ width: skeletonWidth(i) }" />
            </div>
            <template v-if="aiSections.length">
              <div v-for="sec in aiSections" :key="sec.label" class="ai-block">
                <div class="ai-block-label">
                  <span class="ai-icon">{{ sectionIcon(sec.label) }}</span>{{ sec.label }}
                </div>
                <p class="ai-block-text">{{ sec.text }}</p>
              </div>
            </template>
            <p v-else-if="!aiLoading && aiText" class="ai-fallback-text">{{ aiText }}</p>
          </div>

          <!-- 底部按钮 -->
          <div class="popup-actions">
            <button class="btn-add" @click="addToDest">
              <span>＋</span> {{ addLabel || '添加至目的地' }}
            </button>
          </div>
        </div>
      </div>

      <!-- 图片大图预览 -->
      <teleport to="body">
        <div v-if="previewVisible" class="image-preview-mask" @click="previewVisible = false">
          <img :src="photo.img" :alt="photo.name" class="preview-img" />
          <div class="preview-close-hint">点击任意处关闭</div>
        </div>
      </teleport>
    </div>
  </transition>
</template>

<script setup lang="ts">
import { ref, computed, watch } from 'vue'
import { chatStream } from '@/api/ai'
import type { PhotoMarker } from './BaiduMap.vue'
import type { Attraction } from '@/api/attraction'

const props = defineProps<{
  visible: boolean
  photo: PhotoMarker | null
  attraction?: Attraction | null
  /** 底部按钮文案，默认“添加至目的地” */
  addLabel?: string
}>()

const emit = defineEmits<{
  (e: 'update:visible', v: boolean): void
  (e: 'add-to-dest', p: PhotoMarker): void
}>()

const previewVisible = ref(false)
const aiLoading = ref(false)
const aiText = ref('')
const aiSections = ref<{ label: string; text: string }[]>([])

const heatLabel = computed(() => {
  const h = props.attraction?.heat || 0
  if (h >= 10000) return '10'
  if (h >= 5000) return '8'
  if (h >= 2000) return '6'
  return '4'
})

const suggestDays = computed(() => {
  const cat = props.attraction?.category || ''
  if (cat.includes('乐园') || cat.includes('动物园')) return '1 天'
  if (cat.includes('人文') || cat.includes('历史')) return '2-3 天'
  if (cat.includes('自然')) return '1-2 天'
  return '1-2 天'
})

function close() {
  emit('update:visible', false)
}

function addToDest() {
  if (props.photo) emit('add-to-dest', props.photo)
}

function skeletonWidth(i: number) {
  const widths = ['100%', '85%', '92%', '70%']
  return widths[(i - 1) % widths.length]
}

function sectionIcon(label: string): string {
  if (label.includes('文化') || label.includes('历史')) return '🏛️'
  if (label.includes('景点')) return '🏞️'
  if (label.includes('美食') || label.includes('餐饮')) return '🍜'
  if (label.includes('住宿') || label.includes('酒店')) return '🏨'
  if (label.includes('交通')) return '🚗'
  if (label.includes('提示') || label.includes('注意')) return '💡'
  return '📍'
}

/** 解析 AI 返回的带【】标记的文本为分块 */
function parseAiSections(text: string): { label: string; text: string }[] {
  const sections: { label: string; text: string }[] = []
  const regex = /【([^】]+)】([\s\S]*?)(?=【[^】]+】|$)/g
  let match: RegExpExecArray | null
  while ((match = regex.exec(text)) !== null) {
    const label = match[1].trim()
    const content = match[2].trim()
    if (label && content) sections.push({ label, text: content })
  }
  return sections
}

/** 调用 AI 生成当地文化背景 */
async function loadCultureInfo() {
  if (!props.photo) return
  aiLoading.value = true
  aiText.value = ''
  aiSections.value = []

  const name = props.photo.name
  const city = props.photo.city || props.photo.name
  const prompt = `请简要介绍旅游景点「${name}」（位于${city}）的当地文化背景信息。请严格按以下格式输出，每块用【】标记，内容精炼（每块2-4句话）：
【文化历史】该地历史文化底蕴简介
【热门景点】周边值得游玩的景点推荐
【必品尝美食】当地特色美食推荐
【热门住宿区】推荐住宿区域或类型
【旅行提示】游玩注意事项或最佳季节`

  let full = ''
  await chatStream({ message: prompt }, {
    onChunk: (chunk) => {
      full += chunk
      aiText.value = full
      const parsed = parseAiSections(full)
      if (parsed.length) aiSections.value = parsed
    },
    onDone: () => {
      aiLoading.value = false
      const parsed = parseAiSections(full)
      aiSections.value = parsed.length ? parsed : []
      if (!parsed.length) aiText.value = full
    },
    onError: () => {
      aiLoading.value = false
      aiText.value = '文化背景信息加载失败，请稍后重试。'
    }
  })
}

// 弹窗打开时加载 AI 文化背景
watch(() => props.visible, (v) => {
  if (v && props.photo) {
    loadCultureInfo()
  }
})
</script>

<style scoped>
.culture-popup {
  position: absolute;
  top: 16px;
  right: 16px;
  z-index: 100;
  width: 380px;
  max-height: calc(100% - 32px);
}

.popup-card {
  position: relative;
  background: var(--wenlv-card-bg);
  border-radius: 14px;
  box-shadow: 0 8px 32px rgba(0, 0, 0, 0.18);
  overflow: hidden;
  display: flex;
  flex-direction: column;
  max-height: calc(100vh - 160px);
}

.popup-close {
  position: absolute;
  top: 10px;
  right: 10px;
  z-index: 10;
  width: 30px;
  height: 30px;
  border: none;
  border-radius: 50%;
  background: rgba(0, 0, 0, 0.45);
  color: #fff;
  font-size: 18px;
  cursor: pointer;
  display: flex;
  align-items: center;
  justify-content: center;
  transition: background 0.2s;
}
.popup-close:hover {
  background: rgba(0, 0, 0, 0.7);
}

/* ---- 图片区 ---- */
.popup-hero {
  position: relative;
  width: 100%;
  height: 200px;
  cursor: zoom-in;
  overflow: hidden;
  flex-shrink: 0;
}
.hero-img {
  width: 100%;
  height: 100%;
  object-fit: cover;
  display: block;
  transition: transform 0.3s;
}
.popup-hero:hover .hero-img {
  transform: scale(1.05);
}
.hero-fallback {
  width: 100%;
  height: 100%;
  background: var(--wenlv-soft-bg);
  color: var(--wenlv-muted);
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 14px;
}
.hero-zoom-hint {
  position: absolute;
  bottom: 10px;
  left: 50%;
  transform: translateX(-50%);
  background: rgba(0, 0, 0, 0.5);
  color: #fff;
  font-size: 12px;
  padding: 3px 10px;
  border-radius: 12px;
  opacity: 0;
  transition: opacity 0.2s;
}
.popup-hero:hover .hero-zoom-hint {
  opacity: 1;
}

/* ---- 内容区 ---- */
.popup-body {
  padding: 18px 20px;
  overflow-y: auto;
  flex: 1;
}

.popup-title-row {
  display: flex;
  align-items: center;
  gap: 8px;
  margin-bottom: 10px;
}
.popup-title {
  font-size: 20px;
  font-weight: 700;
  color: var(--wenlv-text);
  margin: 0;
  flex: 1;
}
.heat-badge {
  background: linear-gradient(135deg, #ff7d00, #f53f3f);
  color: #fff;
  font-size: 12px;
  font-weight: 600;
  padding: 3px 8px;
  border-radius: 10px;
  white-space: nowrap;
}

.popup-info-row {
  display: flex;
  align-items: center;
  flex-wrap: wrap;
  gap: 6px;
  font-size: 13px;
  color: var(--wenlv-muted);
  margin-bottom: 16px;
}
.info-item {
  color: var(--wenlv-muted);
}
.info-tag {
  background: var(--wenlv-soft-bg);
  color: var(--wenlv-muted);
  padding: 2px 8px;
  border-radius: 4px;
  font-size: 12px;
}
.info-tag.level {
  background: var(--wenlv-primary-soft);
  color: var(--wenlv-primary);
  font-weight: 600;
}

/* ---- 区块 ---- */
.popup-section {
  margin-bottom: 16px;
}
.section-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--wenlv-text);
  margin-bottom: 8px;
}
.section-text {
  font-size: 13px;
  color: var(--wenlv-muted);
  line-height: 1.7;
  margin: 0;
}

/* ---- AI 文化背景区块 ---- */
.ai-section {
  background: var(--wenlv-soft-bg);
  border-radius: 10px;
  padding: 14px 16px;
}
.ai-skeleton {
  display: flex;
  flex-direction: column;
  gap: 10px;
}
.skeleton-line {
  height: 14px;
  background: linear-gradient(90deg, #ececec, #f5f5f5, #ececec);
  border-radius: 4px;
  animation: sk 1.4s infinite;
}
@keyframes sk {
  0% { background-position: 0 0; }
  100% { background-position: 200px 0; }
}
.ai-block {
  margin-bottom: 12px;
}
.ai-block:last-child {
  margin-bottom: 0;
}
.ai-block-label {
  font-size: 13px;
  font-weight: 600;
  color: var(--wenlv-primary);
  margin-bottom: 4px;
  display: flex;
  align-items: center;
  gap: 4px;
}
.ai-icon {
  font-size: 14px;
}
.ai-block-text {
  font-size: 13px;
  color: var(--wenlv-muted);
  line-height: 1.7;
  margin: 0;
}
.ai-fallback-text {
  font-size: 13px;
  color: var(--wenlv-muted);
  line-height: 1.7;
  margin: 0;
  white-space: pre-wrap;
}

/* ---- 底部按钮 ---- */
.popup-actions {
  padding: 14px 20px;
  border-top: 1px solid var(--wenlv-border-weak);
  flex-shrink: 0;
}
.btn-add {
  width: 100%;
  height: 42px;
  border: none;
  border-radius: 10px;
  background: linear-gradient(135deg, var(--wenlv-primary), var(--wenlv-primary-dark));
  color: #fff;
  font-size: 15px;
  font-weight: 600;
  cursor: pointer;
  transition: opacity 0.2s;
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 4px;
}
.btn-add:hover {
  opacity: 0.92;
}
.btn-add:active {
  opacity: 0.85;
}

/* ---- 大图预览 ---- */
.image-preview-mask {
  position: fixed;
  top: 0;
  left: 0;
  right: 0;
  bottom: 0;
  z-index: 9999;
  background: rgba(0, 0, 0, 0.85);
  display: flex;
  align-items: center;
  justify-content: center;
  cursor: zoom-out;
}
.preview-img {
  max-width: 90vw;
  max-height: 85vh;
  border-radius: 8px;
  box-shadow: 0 4px 30px rgba(0, 0, 0, 0.5);
}
.preview-close-hint {
  position: absolute;
  bottom: 30px;
  left: 50%;
  transform: translateX(-50%);
  color: rgba(255, 255, 255, 0.7);
  font-size: 13px;
}

/* ---- 动画 ---- */
.slide-fade-enter-active,
.slide-fade-leave-active {
  transition: all 0.3s ease;
}
.slide-fade-enter-from,
.slide-fade-leave-to {
  opacity: 0;
  transform: translateX(30px);
}
</style>
