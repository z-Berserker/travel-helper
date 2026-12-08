<template>
  <el-dialog
    :model-value="visible"
    title="分享行程"
    width="480px"
    append-to-body
    @update:model-value="(v: boolean) => emit('update:visible', v)"
  >
    <div v-if="trip" class="share-body">
      <p class="share-tip">把下面的分享码或链接发给好友，好友登录后即可加入并一起修改行程。</p>

      <!-- 当前是 localhost：好友无法访问，需填写可访问地址 -->
      <div v-if="isLocal && showBaseForm" class="share-warn">
        <div class="warn-title">⚠️ 当前地址是 localhost，好友无法打开</div>
        <div class="warn-text">
          请填写你电脑在局域网中的地址（Vite 启动日志里的 <b>Network: http://192.168.x.x:5173</b>），
          或部署到公网 / 使用内网穿透后的地址。
        </div>
        <div class="base-row">
          <input
            v-model="baseInput"
            class="base-input"
            placeholder="例如：http://192.168.1.100:5173"
            @keydown.enter="applyBase"
          />
          <button class="base-apply" :disabled="!baseValid" @click="applyBase">生成链接</button>
        </div>
      </div>
      <div v-else-if="isLocal && baseValid" class="share-warn ok">
        <span>✅ 好友访问地址：{{ normalizedBase }}</span>
        <button class="link-edit" @click="showBaseForm = true">修改</button>
      </div>

      <!-- 分享码 -->
      <div class="share-block">
        <div class="share-label">分享码</div>
        <div class="share-code-row">
          <span class="share-code">{{ trip.shareCode }}</span>
          <el-button size="small" type="primary" plain @click="copyCode">复制</el-button>
        </div>
      </div>

      <!-- 分享链接 -->
      <div class="share-block">
        <div class="share-label">分享链接</div>
        <div class="share-link-row">
          <input
            class="share-link-input"
            :value="linkReady ? shareLink : '（请先填写好友可访问的地址）'"
            readonly
            @focus="selectAll"
          />
          <el-button size="small" type="primary" plain :disabled="!linkReady" @click="copyLink">复制</el-button>
        </div>
      </div>

      <!-- 海报 / PDF 导出 -->
      <div class="share-block">
        <div class="share-label">行程海报 / 导出</div>
        <div class="export-row">
          <el-button size="small" type="primary" :loading="posterBuilding" @click="downloadPoster">
            🖼️ 生成海报
          </el-button>
          <el-button size="small" plain :loading="pdfBuilding" @click="exportPdf">📄 导出 PDF</el-button>
        </div>
        <p class="export-tip">海报为图片可直接发微信；PDF 通过浏览器打印生成。</p>
      </div>

      <div class="share-members">
        <span class="muted">行程《{{ trip.title }}》</span>
      </div>
    </div>
  </el-dialog>
</template>

<script setup lang="ts">
import { ref, computed } from 'vue'
import { ElMessage } from 'element-plus'
import { getTripDetail, type Trip, type TripItem } from '@/api/trip'

const props = defineProps<{
  visible: boolean
  trip: Trip | null
}>()

const emit = defineEmits<{ (e: 'update:visible', v: boolean): void }>()

const BASE_KEY = 'wenlv_share_base'
const detectedOrigin = window.location.origin
const isLocal =
  ['localhost', '127.0.0.1', '0.0.0.0'].includes(window.location.hostname) ||
  window.location.hostname === ''

const storedBase = localStorage.getItem(BASE_KEY) || ''
const baseInput = ref(storedBase || (isLocal ? '' : detectedOrigin))
/** 是否展示地址填写表单：localhost 且没存过地址时默认展开 */
const showBaseForm = ref(isLocal && !storedBase)

/** 规范化地址：自动补 http://，去掉末尾斜杠 */
function normalizeBase(v: string): string {
  let s = v.trim()
  if (!s) return ''
  if (!/^https?:\/\//i.test(s)) s = 'http://' + s
  return s.replace(/\/+$/, '')
}

const normalizedBase = computed(() => normalizeBase(baseInput.value))
const baseValid = computed(() => /^https?:\/\/[^\s/]+/i.test(normalizedBase.value))
const linkReady = computed(() => (isLocal ? baseValid.value : true))

const shareLink = computed(() => {
  if (!props.trip) return ''
  const base = normalizedBase.value
  if (!base) return ''
  return `${base}/trips?join=${props.trip.shareCode}`
})

function applyBase() {
  if (!baseValid.value) {
    ElMessage.warning('请输入有效地址，例如 http://192.168.1.100:5173')
    return
  }
  localStorage.setItem(BASE_KEY, normalizedBase.value)
  baseInput.value = normalizedBase.value
  showBaseForm.value = false
  ElMessage.success('已生成可分享链接')
}

async function copyText(text: string) {
  if (!text) return
  try {
    await navigator.clipboard.writeText(text)
    ElMessage.success('已复制到剪贴板')
  } catch {
    const ta = document.createElement('textarea')
    ta.value = text
    document.body.appendChild(ta)
    ta.select()
    document.execCommand('copy')
    document.body.removeChild(ta)
    ElMessage.success('已复制到剪贴板')
  }
}

function copyCode() {
  if (props.trip) copyText(props.trip.shareCode)
}

function copyLink() {
  if (!linkReady.value) {
    ElMessage.warning('请先填写好友可访问的地址')
    return
  }
  copyText(shareLink.value)
}

function selectAll(e: FocusEvent) {
  (e.target as HTMLInputElement).select()
}

/* ============================================================
 * 行程海报（Canvas 手绘，无第三方依赖）
 * ========================================================== */
const posterBuilding = ref(false)
const pdfBuilding = ref(false)

interface DayPlan { day: number; names: string[] }

/** 拉取行程候选安排，按天分组（失败时用 description 兜底） */
async function fetchDayPlans(trip: Trip): Promise<{ plans: DayPlan[]; fallbackLines: string[] }> {
  try {
    const res = await getTripDetail(trip.id)
    const items = (res.data.items || []) as TripItem[]
    const map = new Map<number, string[]>()
    for (const it of items) {
      const d = it.day || 1
      if (!map.has(d)) map.set(d, [])
      map.get(d)!.push(it.name)
    }
    const plans = Array.from(map.entries())
      .sort((a, b) => a[0] - b[0])
      .map(([day, names]) => ({ day, names: names.slice(0, 5) }))
    if (plans.length) return { plans, fallbackLines: [] }
  } catch { /* 降级用 description */ }
  const fallbackLines = (trip.description || '').split('\n').map((s) => s.trim()).filter(Boolean)
  return { plans: [], fallbackLines }
}

/** 绘制 750×1100 海报并返回 canvas */
async function buildPosterCanvas(trip: Trip): Promise<HTMLCanvasElement> {
  const W = 750, H = 1100
  const canvas = document.createElement('canvas')
  canvas.width = W
  canvas.height = H
  const ctx = canvas.getContext('2d')!

  // 背景
  ctx.fillStyle = '#f5f8fc'
  ctx.fillRect(0, 0, W, H)

  // 顶部渐变头
  const grad = ctx.createLinearGradient(0, 0, W, 260)
  grad.addColorStop(0, '#7b5cf6')
  grad.addColorStop(1, '#287dfa')
  ctx.fillStyle = grad
  ctx.beginPath()
  ctx.moveTo(0, 0)
  ctx.lineTo(W, 0)
  ctx.lineTo(W, 220)
  ctx.quadraticCurveTo(W / 2, 290, 0, 220)
  ctx.closePath()
  ctx.fill()

  ctx.fillStyle = '#ffffff'
  ctx.font = 'bold 44px "PingFang SC", "Microsoft YaHei", sans-serif'
  ctx.fillText('觅行云小游 · AI 伴游', 48, 86)
  ctx.font = '22px "PingFang SC", "Microsoft YaHei", sans-serif'
  ctx.fillText('一起出发，说走就走 ✈️', 48, 130)

  // 行程标题卡
  ctx.fillStyle = '#ffffff'
  roundRect(ctx, 32, 170, W - 64, 150, 16)
  ctx.fill()
  ctx.fillStyle = '#1f2329'
  ctx.font = 'bold 30px "PingFang SC", "Microsoft YaHei", sans-serif'
  wrapText(ctx, trip.title, 56, 220, W - 120, 40)
  ctx.fillStyle = '#4e5969'
  ctx.font = '20px "PingFang SC", "Microsoft YaHei", sans-serif'
  ctx.fillText(`${trip.city || '目的地未定'} · 创建人 ${trip.creatorName || '旅行者'}${trip.startDate ? ' · ' + trip.startDate : ''}`, 56, 292)

  // 每日安排
  const { plans, fallbackLines } = await fetchDayPlans(trip)
  let y = 360
  ctx.fillStyle = '#1f2329'
  ctx.font = 'bold 24px "PingFang SC", "Microsoft YaHei", sans-serif'
  ctx.fillText('📋 行程安排', 48, y)
  y += 34

  if (plans.length) {
    ctx.font = '19px "PingFang SC", "Microsoft YaHei", sans-serif'
    for (const p of plans) {
      ctx.fillStyle = '#287dfa'
      ctx.font = 'bold 20px "PingFang SC", "Microsoft YaHei", sans-serif'
      ctx.fillText(`第${p.day}天`, 56, y)
      y += 30
      ctx.fillStyle = '#37474f'
      ctx.font = '18px "PingFang SC", "Microsoft YaHei", sans-serif'
      for (const name of p.names) {
        for (const line of wrapLines(ctx, `· ${name}`, W - 140)) {
          ctx.fillText(line, 76, y)
          y += 26
        }
      }
      y += 10
      if (y > H - 240) break
    }
  } else if (fallbackLines.length) {
    ctx.fillStyle = '#37474f'
    ctx.font = '18px "PingFang SC", "Microsoft YaHei", sans-serif'
    for (const line of fallbackLines) {
      for (const l of wrapLines(ctx, line, W - 140)) {
        ctx.fillText(l, 56, y)
        y += 26
      }
      if (y > H - 240) break
    }
  } else {
    ctx.fillStyle = '#86909c'
    ctx.font = '18px "PingFang SC", "Microsoft YaHei", sans-serif'
    ctx.fillText('行程内容待成员一起完善…', 56, y)
    y += 30
  }

  // 分享码卡片
  ctx.fillStyle = '#ffffff'
  roundRect(ctx, 32, H - 210, W - 64, 150, 16)
  ctx.fill()
  ctx.fillStyle = '#86909c'
  ctx.font = '18px "PingFang SC", "Microsoft YaHei", sans-serif'
  ctx.fillText('输入分享码加入行程，一起协作编辑', 56, H - 170)
  ctx.fillStyle = '#287dfa'
  ctx.font = 'bold 46px "PingFang SC", "Microsoft YaHei", sans-serif'
  ctx.fillText(trip.shareCode, 56, H - 118)
  ctx.fillStyle = '#a0a8b3'
  ctx.font = '15px "PingFang SC", "Microsoft YaHei", sans-serif'
  ctx.fillText(shareLink.value.slice(0, 44), 56, H - 82)

  return canvas
}

const posterBuildingGuard = () => posterBuilding.value

async function downloadPoster() {
  if (!props.trip || posterBuildingGuard()) return
  posterBuilding.value = true
  try {
    const canvas = await buildPosterCanvas(props.trip)
    const link = document.createElement('a')
    link.download = `${props.trip.title || '行程海报'}.png`
    link.href = canvas.toDataURL('image/png')
    link.click()
    ElMessage.success('海报已生成并开始下载')
  } catch {
    ElMessage.error('海报生成失败，请重试')
  } finally {
    posterBuilding.value = false
  }
}

/* ============================================================
 * PDF 导出（浏览器打印）
 * ========================================================== */
async function exportPdf() {
  if (!props.trip || pdfBuilding.value) return
  pdfBuilding.value = true
  try {
    const trip = props.trip
    const { plans, fallbackLines } = await fetchDayPlans(trip)
    const win = window.open('', '_blank')
    if (!win) {
      ElMessage.warning('浏览器拦截了新窗口，请允许弹窗后重试')
      return
    }
    const dayHtml = plans.length
      ? plans.map((p) => `
          <h3>第${p.day}天</h3>
          <ul>${p.names.map((n) => `<li>${escapeHtml(n)}</li>`).join('')}</ul>`).join('')
      : fallbackLines.map((l) => `<p>${escapeHtml(l)}</p>`).join('') || '<p>行程内容待完善…</p>'
    win.document.write(`<!DOCTYPE html>
<html lang="zh-CN"><head><meta charset="utf-8"><title>${escapeHtml(trip.title)}</title>
<style>
  body { font-family: "PingFang SC", "Microsoft YaHei", sans-serif; color: var(--wenlv-text); margin: 40px; }
  h1 { font-size: 26px; border-bottom: 3px solid var(--wenlv-primary); padding-bottom: 8px; }
  .meta { color: #6b7280; font-size: 14px; margin-bottom: 24px; }
  h3 { color: var(--wenlv-primary); margin: 18px 0 8px; }
  li { line-height: 1.9; }
  .share-box { margin-top: 40px; padding: 18px 24px; background: var(--wenlv-soft-bg); border: 1px solid var(--wenlv-border); border-radius: 10px; }
  .share-box b { color: var(--wenlv-primary); font-size: 24px; letter-spacing: 4px; }
  @media print { .no-print { display: none; } }
</style></head><body>
<h1>${escapeHtml(trip.title)}</h1>
<div class="meta">${escapeHtml(trip.city || '目的地未定')} · 创建人 ${escapeHtml(trip.creatorName || '旅行者')}${trip.startDate ? ' · ' + trip.startDate : ''}</div>
${dayHtml}
<div class="share-box">分享码：<b>${trip.shareCode}</b><br/>${escapeHtml(shareLink.value)}</div>
</body></html>`)
    win.document.close()
    win.focus()
    win.print()
  } finally {
    pdfBuilding.value = false
  }
}

function escapeHtml(s: string): string {
  return String(s || '').replace(/[&<>"']/g, (c) =>
    ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c] || c))
}

/* ---- canvas 工具 ---- */
function roundRect(ctx: CanvasRenderingContext2D, x: number, y: number, w: number, h: number, r: number) {
  ctx.beginPath()
  ctx.moveTo(x + r, y)
  ctx.arcTo(x + w, y, x + w, y + h, r)
  ctx.arcTo(x + w, y + h, x, y + h, r)
  ctx.arcTo(x, y + h, x, y, r)
  ctx.arcTo(x, y, x + w, y, r)
  ctx.closePath()
}

function wrapLines(ctx: CanvasRenderingContext2D, text: string, maxWidth: number): string[] {
  const lines: string[] = []
  let cur = ''
  for (const ch of text) {
    if (ctx.measureText(cur + ch).width > maxWidth) {
      lines.push(cur)
      cur = ch
    } else {
      cur += ch
    }
  }
  if (cur) lines.push(cur)
  return lines.length ? lines : ['']
}

function wrapText(ctx: CanvasRenderingContext2D, text: string, x: number, y: number, maxWidth: number, lineHeight: number) {
  const lines = wrapLines(ctx, text, maxWidth)
  lines.forEach((l, i) => ctx.fillText(l, x, y + i * lineHeight))
}
</script>

<style scoped>
.share-body { padding: 4px 2px; }
.share-tip { font-size: 13px; color: var(--wenlv-muted); line-height: 1.6; margin: 0 0 16px; }

.share-warn {
  background: #fff7e6;
  border: 1px solid #ffd591;
  border-radius: 8px;
  padding: 12px;
  margin-bottom: 16px;
}
.share-warn.ok {
  background: #f6ffed;
  border-color: #b7eb8f;
  display: flex;
  align-items: center;
  justify-content: space-between;
  font-size: 12px;
  color: #389e0d;
}
.warn-title { font-size: 13px; font-weight: 600; color: #d46b08; margin-bottom: 6px; }
.warn-text { font-size: 12px; color: #a06a20; line-height: 1.6; margin-bottom: 10px; }
.warn-text b { color: #d46b08; }
.base-row { display: flex; gap: 8px; }
.base-input {
  flex: 1;
  height: 34px;
  border: 1px solid #ffd591;
  border-radius: 6px;
  padding: 0 10px;
  font-size: 12px;
  outline: none;
}
.base-input:focus { border-color: #fa8c16; }
.base-apply {
  height: 34px;
  border: none;
  border-radius: 6px;
  background: #fa8c16;
  color: #fff;
  font-size: 12px;
  padding: 0 12px;
  cursor: pointer;
}
.base-apply:disabled { opacity: 0.5; cursor: not-allowed; }
.link-edit {
  border: none;
  background: transparent;
  color: var(--wenlv-primary);
  font-size: 12px;
  cursor: pointer;
}

.share-block { margin-bottom: 16px; }
.share-label { font-size: 13px; color: var(--wenlv-muted); font-weight: 600; margin-bottom: 8px; }
.share-code-row { display: flex; align-items: center; gap: 12px; }
.share-code {
  flex: 1;
  font-size: 22px;
  font-weight: 700;
  letter-spacing: 4px;
  color: var(--wenlv-primary);
  background: var(--wenlv-primary-soft);
  border-radius: 8px;
  text-align: center;
  padding: 10px 0;
}
.share-link-row { display: flex; align-items: center; gap: 8px; }
.share-link-input {
  flex: 1;
  height: 34px;
  border: 1px solid var(--wenlv-border);
  border-radius: 6px;
  padding: 0 10px;
  font-size: 12px;
  color: var(--wenlv-muted);
  outline: none;
  background: var(--wenlv-soft-bg);
}
.share-members { font-size: 12px; color: var(--wenlv-muted); }
.muted { color: var(--wenlv-muted); }

.export-row { display: flex; gap: 10px; }
.export-tip { font-size: 11.5px; color: var(--wenlv-muted); margin: 8px 0 0; }
</style>
