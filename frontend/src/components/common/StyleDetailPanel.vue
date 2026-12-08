<template>
  <el-dialog
    :model-value="modelValue"
    title="风格详情"
    width="760px"
    append-to-body
    class="style-detail-panel"
    @update:model-value="(value: boolean) => emit('update:modelValue', value)"
  >
    <div v-if="definition" class="detail-body">
      <header class="detail-header">
        <div class="detail-heading">
          <h3 class="detail-name">{{ definition.name }}</h3>
          <p class="detail-desc">{{ definition.description }}</p>
        </div>
        <div class="detail-tags">
          <el-tag size="small" effect="plain">{{ groupName }}</el-tag>
          <el-tag size="small" effect="plain" type="info">
            {{ definition.scheme === 'dark' ? '深色基调' : '浅色基调' }}
          </el-tag>
        </div>
      </header>

      <div
        class="style-preview-stage"
        :data-preview="definition.thumbnail.previewToken"
        :data-material="definition.form.material"
        :style="previewStyle"
      >
        <div class="preview-stage-card">
          <span class="preview-stage-title">{{ definition.name }}</span>
          <span class="preview-stage-text">{{ definition.description }}</span>
          <span class="preview-stage-buttons">
            <em class="preview-stage-primary">主按钮</em>
            <em class="preview-stage-plain">次按钮</em>
          </span>
        </div>
      </div>

      <section class="detail-section">
        <h4 class="section-title">四维度视觉差异</h4>
        <div class="dimension-grid">
          <div class="dimension-card">
            <div class="dimension-title">配色</div>
            <ul class="palette-list">
              <li v-for="item in paletteItems" :key="item.label">
                <i :style="{ background: item.color }"></i>
                <span>{{ item.label }}</span>
                <em>{{ item.color }}</em>
              </li>
            </ul>
          </div>
          <div class="dimension-card">
            <div class="dimension-title">图案与纹理</div>
            <p class="dimension-value">{{ textureLabel }}</p>
            <p class="dimension-note">{{ textureNote }}</p>
          </div>
          <div class="dimension-card">
            <div class="dimension-title">图像与插画</div>
            <p class="dimension-value">{{ imageLabel }}</p>
            <p class="dimension-note">图标：{{ iconLabel }}</p>
            <p class="dimension-note">{{ definition.image.decorationRule }}</p>
          </div>
          <div class="dimension-card">
            <div class="dimension-title">形态与质感</div>
            <p class="dimension-value">{{ formLabel }}</p>
            <p class="dimension-note">{{ materialLabel }}</p>
          </div>
        </div>
      </section>

      <section class="detail-section">
        <h4 class="section-title">适用场景</h4>
        <div class="chip-list">
          <span v-for="scene in definition.applicableScenes" :key="scene" class="chip">{{ scene }}</span>
          <span v-if="!definition.applicableScenes.length" class="chip">该风格说明完善中</span>
        </div>
      </section>

      <section class="detail-section two-columns">
        <div>
          <h4 class="section-title">优点</h4>
          <ul class="bullet-list pros">
            <li v-for="item in definition.pros" :key="item">{{ item }}</li>
            <li v-if="!definition.pros.length">该风格说明完善中</li>
          </ul>
        </div>
        <div>
          <h4 class="section-title">缺点 / 局限</h4>
          <ul class="bullet-list cons">
            <li v-for="item in definition.cons" :key="item">{{ item }}</li>
            <li v-if="!definition.cons.length">该风格说明完善中</li>
          </ul>
        </div>
      </section>

      <section class="detail-section">
        <h4 class="section-title">纯颜色变化方案 vs 全维度视觉风格方案</h4>
        <el-table :data="comparisonRows" size="small" border class="comparison-table">
          <el-table-column prop="aspect" label="对比项" width="120" />
          <el-table-column prop="colorOnly" label="纯颜色变化方案（现状基线）" />
          <el-table-column prop="fullVisual" label="全维度视觉风格方案（目标）" />
        </el-table>
      </section>
    </div>
    <el-empty v-else description="该风格说明完善中" />
  </el-dialog>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { STYLE_SCHEME_COMPARISON } from '@/theme'
import { useThemeStore } from '@/stores/theme'
import type {
  BorderStyle,
  FontFamilyStyle,
  IconStyle,
  ImageRenderMode,
  MaterialFeel,
  RadiusLevel,
  ShadowStyle,
  TextureType
} from '@/types/style'

const props = defineProps<{ modelValue: boolean; styleId: string }>()
const emit = defineEmits<{ (event: 'update:modelValue', value: boolean): void }>()

const themeStore = useThemeStore()
const definition = computed(() => (props.styleId ? themeStore.getDefinition(props.styleId) : undefined))
const groupName = computed(() => {
  const groupId = definition.value?.groupId
  if (!groupId) return ''
  return themeStore.styleGroups.find((group) => group.groupId === groupId)?.name || ''
})

const paletteItems = computed(() => {
  const palette = definition.value?.palette
  if (!palette) return []
  return [
    { label: '主色', color: palette.primary },
    { label: '强调色', color: palette.accent },
    { label: '页面底色', color: palette.pageBg },
    { label: '卡片底色', color: palette.cardBg },
    { label: '文字色', color: palette.text },
    { label: '边框色', color: palette.border }
  ]
})

const TEXTURE_LABELS: Record<TextureType, string> = {
  solid: '纯色',
  dots: '点阵 / 圆点纹理',
  grid: '网格',
  glow: '光晕',
  noise: '噪点',
  'metal-brush': '金属拉丝',
  'armor-split': '装甲分割',
  'pixel-block': '像素块',
  'gradient-band': '渐变光带',
  paper: '纸纹'
}
const IMAGE_LABELS: Record<ImageRenderMode, string> = {
  photo: '实景照片',
  'photo-filter': '照片滤镜',
  'flat-illustration': '扁平插画',
  'cartoon-outline': '卡通描边插画',
  wireframe: '线框 / 硬边插画',
  'pixel-8bit': '8bit 像素',
  'neon-glow': '霓虹光效'
}
const ICON_LABELS: Record<IconStyle, string> = {
  natural: '自然写实',
  rounded: '圆润',
  geometric: '几何',
  line: '线条',
  glow: '发光',
  pixel: '像素',
  classic: '古典'
}
const RADIUS_LABELS: Record<RadiusLevel, string> = { none: '直角', sm: '小圆角', md: '中圆角', lg: '大圆角' }
const BORDER_LABELS: Record<BorderStyle, string> = {
  none: '无边框',
  thin: '细边框',
  solid: '实线边框',
  thick: '粗描边',
  outline: '外描边',
  'inner-glow': '内发光边框',
  metal: '金属边框'
}
const SHADOW_LABELS: Record<ShadowStyle, string> = {
  none: '无阴影',
  soft: '柔和阴影',
  hard: '硬投影',
  glow: '发光阴影',
  pixel: '像素块阴影',
  deep: '深色投影'
}
const FONT_LABELS: Record<FontFamilyStyle, string> = {
  sans: '无衬线',
  rounded: '圆体',
  industrial: '工业硬朗',
  tech: '科技',
  monospace: '等宽像素',
  serif: '衬线'
}
const MATERIAL_LABELS: Record<MaterialFeel, string> = {
  smooth: '平滑',
  glass: '毛玻璃',
  metal: '金属',
  paper: '纸纹',
  pixel: '像素块'
}

const textureLabel = computed(() => {
  const texture = definition.value?.texture
  return texture ? TEXTURE_LABELS[texture.type] || texture.type : ''
})
const textureNote = computed(() => {
  const params = definition.value?.texture?.params || {}
  const entries = Object.entries(params)
  if (!entries.length) return '无附加纹理参数'
  return `参数：${entries.map(([key, value]) => `${key}=${value}`).join('，')}`
})
const imageLabel = computed(() => {
  const mode = definition.value?.image?.renderMode
  return mode ? IMAGE_LABELS[mode] || mode : ''
})
const iconLabel = computed(() => {
  const style = definition.value?.image?.iconStyle
  return style ? ICON_LABELS[style] || style : ''
})
const formLabel = computed(() => {
  const form = definition.value?.form
  if (!form) return ''
  return [
    RADIUS_LABELS[form.radiusLevel],
    BORDER_LABELS[form.borderStyle],
    SHADOW_LABELS[form.shadowStyle],
    FONT_LABELS[form.fontFamily]
  ]
    .filter(Boolean)
    .join(' · ')
})
const materialLabel = computed(() => {
  const material = definition.value?.form?.material
  return material ? `材质感：${MATERIAL_LABELS[material] || material}` : ''
})
const comparisonRows = computed(() => [...STYLE_SCHEME_COMPARISON])

const previewStyle = computed<Record<string, string>>(() => {
  const vars: Record<string, string> = {}
  const item = definition.value
  if (!item) return vars
  const radiusMap: Record<string, string> = { none: '0px', sm: '6px', md: '10px', lg: '16px' }
  const shadowMap: Record<string, string> = {
    none: 'none',
    soft: '0 8px 25px rgba(0, 0, 0, 0.12)',
    hard: '4px 4px 0 rgba(0, 0, 0, 0.35)',
    glow: `0 0 22px ${item.palette.primary}66`,
    pixel: '5px 5px 0 rgba(0, 0, 0, 0.5)',
    deep: '0 14px 36px rgba(0, 0, 0, 0.45)'
  }
  vars['--preview-primary'] = item.palette.primary
  vars['--preview-accent'] = item.palette.accent
  vars['--preview-bg'] = item.palette.pageBg
  vars['--preview-card'] = item.palette.cardBg
  vars['--preview-text'] = item.palette.text
  vars['--preview-border'] = item.palette.border
  vars['--preview-radius'] = radiusMap[item.form.radiusLevel] || '10px'
  vars['--preview-shadow'] = shadowMap[item.form.shadowStyle] || 'none'
  return vars
})
</script>

<style scoped>
.detail-body {
  max-height: 68vh;
  overflow-y: auto;
  padding-right: 4px;
}

.detail-header {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 12px;
  margin-bottom: 18px;
}

.detail-name {
  margin: 0;
  font-size: 18px;
  color: var(--wenlv-text);
}

.detail-desc {
  margin: 4px 0 0;
  font-size: 12px;
  color: var(--wenlv-muted);
}

.detail-tags {
  display: flex;
  gap: 6px;
  flex-shrink: 0;
}

.style-preview-stage {
  position: relative;
  overflow: hidden;
  margin-bottom: 18px;
  padding: 20px;
  border: 1px solid var(--preview-border, var(--wenlv-border));
  border-radius: 12px;
  background: var(--preview-bg, var(--wenlv-bg));
}

.style-preview-stage::before {
  content: '';
  position: absolute;
  inset: 0;
  pointer-events: none;
  opacity: 0.55;
}

.style-preview-stage[data-preview='cartoon']::before {
  background-image: radial-gradient(circle, var(--preview-primary) 2px, transparent 2.4px);
  background-size: 20px 20px;
}

.style-preview-stage[data-preview='mecha']::before {
  background-image: repeating-linear-gradient(45deg, var(--preview-primary) 0 2px, transparent 2px 12px);
  opacity: 0.22;
}

.style-preview-stage[data-preview='neon']::before {
  background-image:
    linear-gradient(var(--preview-primary) 1px, transparent 1px),
    linear-gradient(90deg, var(--preview-primary) 1px, transparent 1px);
  background-size: 24px 24px;
  opacity: 0.25;
}

.style-preview-stage[data-preview='pixel']::before {
  background-image:
    linear-gradient(var(--preview-primary) 2px, transparent 2px),
    linear-gradient(90deg, var(--preview-primary) 2px, transparent 2px);
  background-size: 16px 16px;
  opacity: 0.2;
}

.style-preview-stage[data-preview='ink']::before {
  background-image: repeating-linear-gradient(0deg, var(--preview-primary) 0 1px, transparent 1px 5px);
  opacity: 0.12;
}

.preview-stage-card {
  position: relative;
  z-index: 1;
  display: flex;
  flex-direction: column;
  gap: 8px;
  width: 66%;
  min-width: 240px;
  margin: 0 auto;
  padding: 16px;
  color: var(--preview-text);
  background: var(--preview-card);
  border: 2px solid var(--preview-border);
  border-radius: var(--preview-radius);
  box-shadow: var(--preview-shadow);
}

.style-preview-stage[data-material='glass'] .preview-stage-card {
  background: color-mix(in srgb, var(--preview-card) 78%, transparent);
  backdrop-filter: blur(12px);
  -webkit-backdrop-filter: blur(12px);
}

.style-preview-stage[data-material='metal'] .preview-stage-card {
  background-image: repeating-linear-gradient(135deg, rgba(255, 255, 255, 0.06) 0 2px, transparent 2px 6px);
}

.style-preview-stage[data-material='paper'] .preview-stage-card {
  background-image: repeating-linear-gradient(0deg, rgba(120, 110, 90, 0.05) 0 1px, transparent 1px 4px);
}

.style-preview-stage[data-material='pixel'] .preview-stage-card {
  background-image: conic-gradient(
    from 0deg at 0 0,
    rgba(255, 255, 255, 0.05) 0 25%,
    transparent 0 50%,
    rgba(255, 255, 255, 0.05) 0 75%,
    transparent 0
  );
  background-size: 12px 12px;
}

.preview-stage-title {
  font-size: 16px;
  font-weight: 700;
}

.preview-stage-text {
  font-size: 11px;
  opacity: 0.75;
}

.preview-stage-buttons {
  display: flex;
  gap: 8px;
  margin-top: 2px;
}

.preview-stage-primary,
.preview-stage-plain {
  font-style: normal;
  padding: 4px 12px;
  border-radius: var(--preview-radius);
  font-size: 11px;
}

.preview-stage-primary {
  background: var(--preview-primary);
  color: #ffffff;
}

.preview-stage-plain {
  border: 1px solid var(--preview-primary);
  color: var(--preview-primary);
}

.detail-section {
  margin-bottom: 18px;
}

.section-title {
  margin: 0 0 8px;
  font-size: 13px;
  font-weight: 600;
  color: var(--wenlv-text);
}

.dimension-grid {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 10px;
}

.dimension-card {
  border: 1px solid var(--wenlv-border);
  border-radius: 10px;
  padding: 12px;
  background: var(--wenlv-card-bg);
}

.dimension-title {
  font-size: 12px;
  font-weight: 600;
  color: var(--wenlv-primary);
  margin-bottom: 6px;
}

.dimension-value {
  margin: 0 0 4px;
  font-size: 13px;
  color: var(--wenlv-text);
}

.dimension-note {
  margin: 2px 0;
  font-size: 11px;
  color: var(--wenlv-muted);
  line-height: 1.5;
}

.palette-list {
  list-style: none;
  margin: 0;
  padding: 0;
  display: flex;
  flex-direction: column;
  gap: 5px;
}

.palette-list li {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 11px;
  color: var(--wenlv-muted);
}

.palette-list i {
  width: 14px;
  height: 14px;
  border-radius: 4px;
  border: 1px solid var(--wenlv-border);
  flex-shrink: 0;
}

.palette-list em {
  margin-left: auto;
  font-style: normal;
  color: var(--wenlv-muted);
  font-family: monospace;
}

.chip-list {
  display: flex;
  flex-wrap: wrap;
  gap: 6px;
}

.chip {
  padding: 3px 10px;
  border-radius: 999px;
  background: var(--wenlv-primary-soft);
  color: var(--wenlv-primary-dark);
  font-size: 11px;
}

.two-columns {
  display: grid;
  grid-template-columns: repeat(2, minmax(0, 1fr));
  gap: 16px;
}

.bullet-list {
  margin: 0;
  padding-left: 18px;
  font-size: 12px;
  color: var(--wenlv-text);
  line-height: 1.7;
}

.bullet-list.pros li::marker {
  color: #16a34a;
}

.bullet-list.cons li::marker {
  color: #dc2626;
}

.comparison-table {
  width: 100%;
}
</style>