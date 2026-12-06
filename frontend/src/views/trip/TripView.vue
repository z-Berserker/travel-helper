<template>
  <div class="trip-page" :class="phase">
    <!-- ========== 配置态：左表单 + 右地图 ========== -->
    <template v-if="phase === 'config'">
      <div class="config-left">
        <h1 class="ai-title">✦ AI行程助手</h1>
        <div class="config-card">
          <div class="form-row">
            <span class="form-label">出发地</span>
            <div class="tag-list">
              <span class="tag" v-for="(c, i) in fromCities" :key="i">
                {{ c }}<span class="tag-x" @click="fromCities.splice(i, 1)">×</span>
              </span>
              <input v-model="fromInput" class="tag-input" placeholder="+" @keydown.enter="addFrom" />
            </div>
          </div>
          <div class="form-row-double">
            <div class="form-cell">
              <span class="form-label">📍 目的地</span>
              <div class="tag-list">
                <span class="tag" v-for="(d, i) in toPlaces" :key="i">
                  {{ d }}<span class="tag-x" @click="toPlaces.splice(i, 1)">×</span>
                </span>
                <input v-model="toInput" class="tag-input" placeholder="输入目的地" @keydown.enter="addPlace" />
              </div>
            </div>
            <div class="form-cell">
              <span class="form-label">🗓 游玩天数</span>
              <div class="days-box">
                <input v-model.number="days" class="days-input" type="number" min="1" max="30" />
                <span class="days-unit">天</span>
              </div>
            </div>
          </div>
          <div class="form-row-double">
            <div class="form-cell">
              <span class="form-label">📅 出发日期</span>
              <input v-model="startDate" type="date" class="date-input" />
            </div>
            <div class="form-cell">
              <span class="form-label">🏁 返回日期</span>
              <input :value="endDate" type="date" class="date-input" readonly />
            </div>
          </div>
          <div class="form-actions">
            <select v-model="preference" class="pref-select">
              <option value="">♡ 旅行偏好</option>
              <option value="自然风光">自然风光</option>
              <option value="人文古迹">人文古迹</option>
              <option value="美食">美食</option>
              <option value="亲子">亲子</option>
              <option value="休闲">休闲</option>
            </select>
            <button class="btn-secondary" @click="manualCreate">手动创建线路</button>
            <button class="btn-primary" @click="aiPlan" :disabled="planning">
              {{ planning ? '✦ 规划中...' : '✦ AI规划旅程' }}
            </button>
          </div>
        </div>

        <h2 class="my-routes-title">我的线路</h2>
        <div class="my-routes">
          <div v-for="t in myTripList" :key="t.id" class="route-item" @click="loadTrip(t)">
            <div class="route-info">
              <div class="route-name">{{ t.title }}</div>
              <div class="route-meta">{{ t.city || '未定' }} · {{ t.startDate || '未定日期' }} · {{ statusLabel(t.status) }}</div>
            </div>
            <button class="route-remind" @click.stop="openReminder(t)">设提醒</button>
            <button class="route-del" @click.stop="doDeleteTrip(t.id)">删除</button>
          </div>
          <div v-if="!myTripList.length" class="empty-routes">
            <div class="empty-illu">🗺️</div>
            <div class="empty-title">还没有自己的线路</div>
            <div class="empty-sub">试试新建线路吧~</div>
          </div>
        </div>
      </div>
      <div class="config-right">
        <BaiduMap :markers="configMarkers" :photo-markers="photoMarkers" :show-polyline="true" :zoom="5" @photo-click="handlePhotoClick" />
        <CulturePopup
          v-model:visible="cultureVisible"
          :photo="culturePhoto"
          :attraction="cultureAttraction"
          @add-to-dest="addPhotoToDest"
        />
      </div>
    </template>

    <!-- ========== 生成态：三栏 ========== -->
    <template v-else>
      <div class="gen-left">
        <div class="ai-panel-head">✨ AI助手</div>
        <div class="ai-messages" ref="msgBox">
          <div v-for="(msg, i) in aiMessages" :key="i" class="ai-msg" :class="msg.role">
            <div class="ai-bubble">{{ msg.content }}</div>
          </div>
          <div v-if="planning" class="ai-msg assistant"><div class="ai-bubble loading">●●●</div></div>
        </div>
        <div class="ai-input-bar">
          <input v-model="aiInput" placeholder="任何旅游相关的问题都可以问我哦" @keydown.enter="aiAsk" :disabled="planning" />
          <button class="ai-send" @click="aiAsk" :disabled="planning">{{ planning ? '⏸' : '发送' }}</button>
        </div>
      </div>

      <div class="gen-mid">
        <div class="trip-tabs">
          <span class="tab active">行程详情</span>
        </div>
        <div class="day-pills">
          <span class="pill" :class="{ active: activeDay === 0 }" @click="activeDay = 0">总览</span>
          <span class="pill" v-for="d in dayCards.length" :key="d" :class="{ active: activeDay === d }" @click="activeDay = d">第{{ d }}天</span>
          <span class="pill muted">待安排</span>
        </div>
        <div class="day-cards">
          <template v-if="activeDay === 0">
            <div v-for="(card, i) in dayCards" :key="i" class="day-card" :style="{ borderLeftColor: cardColor(i) }" @click="openDayDetail(i)">
              <div class="day-card-title">第{{ i + 1 }}天</div>
              <div class="day-card-body">{{ card.summary }}</div>
            </div>
            <div v-if="!dayCards.length" class="cards-skeleton">
              <div v-for="i in 3" :key="i" class="skeleton-card" />
            </div>
          </template>
          <div v-else class="day-detail" :style="{ borderLeftColor: cardColor(activeDay - 1) }">
            <div class="day-card-title">第{{ activeDay }}天</div>
            <pre class="day-card-pre">{{ dayCards[activeDay - 1]?.detail || dayCards[activeDay - 1]?.summary || '暂无内容' }}</pre>
          </div>
        </div>
        <div class="gen-actions">
          <button class="btn-secondary" @click="phase = 'config'">← 返回配置</button>
          <button class="btn-primary" @click="saveTrip" :disabled="saving">{{ saving ? '保存中...' : '保存为我的线路' }}</button>
        </div>
      </div>

      <div class="gen-right">
        <BaiduMap :markers="genMarkers" :show-polyline="true" :zoom="6" />
      </div>
    </template>

    <el-dialog v-model="detailVisible" :title="`第${detailDay}天 · 行程介绍`" width="640px" class="day-dialog" append-to-body>
      <div class="day-dialog-body">
        <div v-for="(seg, i) in detailSegments" :key="i" class="seg-block" :class="{ intro: seg.label === '概览' }">
          <div v-if="seg.label && seg.label !== '概览'" class="seg-label">{{ seg.label }}</div>
          <div class="seg-text">{{ seg.text }}</div>
        </div>
      </div>
    </el-dialog>

    <ReminderDialog v-model="reminderVisible" :trip="reminderTrip" />
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, nextTick } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createTrip, myTrips, deleteTrip, type Trip } from '@/api/trip'
import { chatStream } from '@/api/ai'
import BaiduMap, { type MapMarker, type PhotoMarker } from '@/components/trip/BaiduMap.vue'
import CulturePopup from '@/components/trip/CulturePopup.vue'
import ReminderDialog from '@/components/trip/ReminderDialog.vue'
import { pageAttractions, type Attraction } from '@/api/attraction'

const userName = ref(localStorage.getItem('wenlv_user') ? JSON.parse(localStorage.getItem('wenlv_user')!).nickname || '匿名用户' : '匿名用户')
const statusLabels: Record<string, string> = { planning: '规划中', ongoing: '进行中', finished: '已结束', cancelled: '已取消' }
function statusLabel(s: string) { return statusLabels[s] || s }

const phase = ref<'config' | 'result'>('config')

// ---- 配置态 ----
const fromCities = ref<string[]>(['广州'])
const fromInput = ref('')
const toPlaces = ref<string[]>([])
const toInput = ref('')
const days = ref(3)
const preference = ref('')

function fmtDate(d: Date) {
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}

// 出发日期默认 7 天后，返回日期按游玩天数自动推算
const startDate = ref(fmtDate(new Date(Date.now() + 7 * 86400000)))
const endDate = computed(() => {
  if (!startDate.value) return ''
  const d = new Date(`${startDate.value}T00:00:00`)
  d.setDate(d.getDate() + days.value - 1)
  return fmtDate(d)
})

function addFrom() { if (fromInput.value.trim()) { fromCities.value.push(fromInput.value.trim()); fromInput.value = '' } }
function addPlace() { if (toInput.value.trim()) { toPlaces.value.push(toInput.value.trim()); toInput.value = '' } }

const configMarkers = computed<MapMarker[]>(() => [
  ...fromCities.value.map((c, i) => ({ name: c, city: c, color: i === 0 ? '#f04134' : '#287DFA' })),
  ...toPlaces.value.map((c) => ({ name: c, city: c, color: '#287DFA' })),
])

// ---- 生成态 ----
interface AiMsg { role: 'user' | 'assistant'; content: string }
const aiMessages = ref<AiMsg[]>([])
const aiInput = ref('')
const planning = ref(false)
const activeDay = ref(0)
interface DayCard { summary: string; detail: string }
const dayCards = ref<DayCard[]>([])
const msgBox = ref<HTMLElement>()

// ---- 天数介绍弹窗（点击卡片展示分段详情） ----
const detailDay = ref(0)
const detailVisible = ref(false)
function openDayDetail(i: number) { detailDay.value = i + 1; detailVisible.value = true }
const detailSegments = computed(() => {
  const detail = dayCards.value[detailDay.value - 1]?.detail || ''
  if (!detail) return []
  const segs: { label: string; text: string }[] = []
  const titleMatch = detail.match(/^第\s*\d+\s*天[：:]\s*(.+)$/m)
  if (titleMatch) segs.push({ label: '概览', text: titleMatch[1].trim() })
  const kw = '景点|餐饮|交通|费用|提示|住宿|游玩|行程|上午|下午|傍晚|晚上|午餐|晚餐'
  const parts = detail.split(new RegExp('[-•]\\s*(' + kw + ')[：:]'))
  for (let i = 1; i < parts.length; i += 2) {
    const label = parts[i] || ''
    const rest = parts[i + 1] || ''
    const text = rest.split(new RegExp('[-•]\\s*(' + kw + ')[：:]'))[0].trim()
    if (text) segs.push({ label, text })
  }
  if (!segs.length) segs.push({ label: '详情', text: detail })
  return segs
})

const genMarkers = computed<MapMarker[]>(() => {
  const arr: MapMarker[] = []
  if (fromCities.value[0]) arr.push({ name: fromCities.value[0], city: fromCities.value[0], color: '#f04134' })
  toPlaces.value.forEach((c) => arr.push({ name: c, city: c, color: '#287DFA' }))
  return arr
})

function cardColor(i: number) { return ['#287DFA', '#52C41A', '#FF7A45', '#7B5CF6'][i % 4] }

async function aiPlan() {
  if (!toPlaces.value.length) { ElMessage.warning('请输入目的地'); return }
  phase.value = 'result'
  const prompt = `帮我规划从${fromCities.value.join('、')}到${toPlaces.value.join('、')}的${days.value}天行程，偏好${preference.value || '综合'}。严格只规划${days.value}天，不要超过${days.value}天。按天给出详细安排，每天用"第X天"开头，包含景点、餐饮、交通、费用、提示。`
  aiMessages.value = [{ role: 'user', content: `我想去${toPlaces.value.join('、')}旅行，从${fromCities.value.join('、')}出发。玩${days.value}天。请帮我设计出行的详细行程。` }]
  planning.value = true
  let fullText = ''
  await chatStream({ message: prompt }, {
    onChunk: (chunk) => {
      fullText += chunk
      const last = aiMessages.value[aiMessages.value.length - 1]
      if (last && last.role === 'assistant') last.content = fullText
      else aiMessages.value.push({ role: 'assistant', content: fullText })
      dayCards.value = parseDays(fullText).slice(0, days.value)
      nextTick(() => { if (msgBox.value) msgBox.value.scrollTop = msgBox.value.scrollHeight })
    },
    onDone: () => { planning.value = false; dayCards.value = parseDays(fullText).slice(0, days.value) },
    onError: () => { planning.value = false; ElMessage.error('AI规划失败，请重试') }
  })
}

/** 按"第X天"分割AI返回文本为天数卡片 */
function parseDays(text: string): DayCard[] {
  const parts = text.split(/第\s*[一二三四五六七八九十\d]+\s*天/).filter((s) => s.trim())
  if (parts.length <= 1) return [{ summary: text.slice(0, 80), detail: text }]
  return parts.map((p, i) => ({ summary: p.trim().slice(0, 60), detail: `第${i + 1}天` + p.trim() }))
}

async function aiAsk() {
  if (!aiInput.value.trim() || planning.value) return
  const q = aiInput.value.trim()
  aiMessages.value.push({ role: 'user', content: q })
  aiInput.value = ''
  planning.value = true
  let fullText = ''
  await chatStream({ message: q }, {
    onChunk: (c) => {
      fullText += c
      const last = aiMessages.value[aiMessages.value.length - 1]
      if (last && last.role === 'assistant') last.content = fullText
      else aiMessages.value.push({ role: 'assistant', content: fullText })
      nextTick(() => { if (msgBox.value) msgBox.value.scrollTop = msgBox.value.scrollHeight })
    },
    onDone: () => { planning.value = false },
    onError: () => { planning.value = false; ElMessage.error('请求失败') }
  })
}

// ---- 我的线路 ----
const myTripList = ref<Trip[]>([])
const saving = ref(false)

async function loadMyTrips() { const res = await myTrips(userName.value); myTripList.value = res.data || [] }

async function loadTrip(t: Trip) {
  ElMessage.info(`加载「${t.title}」（已有行程详情展示待扩展）`)
}

async function manualCreate() {
  if (!toPlaces.value.length) { ElMessage.warning('请输入目的地'); return }
  try {
    await createTrip({
      title: `${toPlaces.value.join('+')}${days.value}日线路`,
      city: toPlaces.value[0],
      creatorName: userName.value,
      creatorId: 0,
      startDate: startDate.value || undefined,
      endDate: endDate.value || undefined
    })
    ElMessage.success('已创建空行程')
    await loadMyTrips()
  } catch { ElMessage.error('创建失败') }
}

async function saveTrip() {
  if (!dayCards.value.length) { ElMessage.warning('暂无行程内容可保存'); return }
  saving.value = true
  try {
    await createTrip({
      title: `${toPlaces.value.join('+')}${days.value}日AI线路`,
      city: toPlaces.value[0],
      creatorName: userName.value,
      creatorId: 0,
      startDate: startDate.value || undefined,
      endDate: endDate.value || undefined,
      description: dayCards.value.map((c, i) => `第${i + 1}天: ${c.summary}`).join('\n')
    })
    ElMessage.success('已保存到我的线路')
    await loadMyTrips()
  } catch { ElMessage.error('保存失败') } finally { saving.value = false }
}

// ---- 行程提醒快捷设置 ----
const reminderVisible = ref(false)
const reminderTrip = ref<Trip | null>(null)

function openReminder(trip: Trip) {
  reminderTrip.value = trip
  reminderVisible.value = true
}

async function doDeleteTrip(id: number) {
  try { await ElMessageBox.confirm('确定删除该行程？此操作不可恢复。', '删除行程', { type: 'warning' }) } catch { return }
  await deleteTrip(id)
  ElMessage.success('已删除')
  await loadMyTrips()
}

onMounted(() => {
  loadMyTrips()
  loadAttractions()
})

// ---- 景点图片标记（地图上知名景点照片，点击展示文化背景） ----
const photoMarkers = ref<PhotoMarker[]>([])
/** 景点名称 → 完整景点数据映射，供文化背景弹窗使用 */
const attractionMap = ref<Record<string, Attraction>>({})
async function loadAttractions() {
  try {
    const res = await pageAttractions({ page: 1, size: 30 })
    const records = res.data?.records || []
    const map: Record<string, Attraction> = {}
    records.forEach((a) => { if (a.name) map[a.name] = a })
    attractionMap.value = map
    photoMarkers.value = records
      .filter((a) => a.latitude && a.longitude && (a.coverImageSigned || a.coverImage))
      .map((a) => ({
        name: a.name,
        img: a.coverImageSigned || a.coverImage || '',
        lng: a.longitude!,
        lat: a.latitude!,
        city: a.city,
      }))
  } catch { /* 景点加载失败不影响主流程 */ }
}

// ---- 景点文化背景弹窗 ----
const cultureVisible = ref(false)
const culturePhoto = ref<PhotoMarker | null>(null)
const cultureAttraction = ref<Attraction | null>(null)

function handlePhotoClick(p: PhotoMarker) {
  culturePhoto.value = p
  cultureAttraction.value = attractionMap.value[p.name] || null
  cultureVisible.value = true
}

function addPhotoToDest(p: PhotoMarker) {
  const place = p.city || p.name
  if (toPlaces.value.includes(place)) {
    ElMessage.info(`${place} 已在目的地列表中`)
    return
  }
  toPlaces.value.push(place)
  ElMessage.success(`已添加 ${place} 到目的地`)
  cultureVisible.value = false
}
</script>

<style scoped>
.trip-page { width: 100%; }
.trip-page.config { display: flex; height: calc(100vh - 112px); }

/* ---- 配置态 ---- */
.config-left { width: 50%; background: linear-gradient(180deg, #f5f8fc, #eef2f8); padding: 30px; overflow-y: auto; }
.config-right { width: 50%; position: relative; }
.ai-title { font-size: 24px; font-weight: 700; color: #1f2329; margin: 0 0 24px; }
.config-card { background: #fff; border-radius: 16px; padding: 24px; box-shadow: 0 2px 12px rgba(0,0,0,0.08); }
.form-row { margin-bottom: 16px; }
.form-label { display: block; font-size: 13px; color: #86909c; margin-bottom: 8px; }
.form-row-double { display: flex; gap: 16px; margin-bottom: 16px; }
.form-cell { flex: 1; }
.tag-list { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; min-height: 40px; background: #f7f8fa; border-radius: 8px; padding: 6px 10px; }
.tag { background: #e8f1ff; color: #2b6bff; border-radius: 4px; padding: 3px 8px; font-size: 13px; display: inline-flex; align-items: center; gap: 4px; }
.tag-x { cursor: pointer; color: #86909c; font-size: 14px; }
.tag-x:hover { color: #f56c6c; }
.tag-input { border: none; background: transparent; outline: none; font-size: 13px; min-width: 80px; }
.days-box { display: flex; align-items: center; background: #f7f8fa; border-radius: 8px; padding: 6px 10px; min-height: 40px; }
.days-input { border: none; background: transparent; outline: none; width: 50px; font-size: 15px; text-align: center; }
.days-unit { color: #86909c; }
.date-input { width: 100%; height: 40px; border: 1px solid #e5e7eb; border-radius: 8px; padding: 0 10px; background: #fff; color: #1f2329; outline: none; font-size: 13px; box-sizing: border-box; }
.form-actions { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; }
.pref-select { height: 40px; border: 1px solid #e5e7eb; border-radius: 8px; padding: 0 12px; background: #fff; color: #86909c; outline: none; }
.btn-secondary { height: 40px; border: 1px solid #287dfa; border-radius: 8px; padding: 0 18px; background: #fff; color: #287dfa; cursor: pointer; font-size: 14px; }
.btn-secondary:hover { background: #f0f6ff; }
.btn-primary { height: 40px; border: none; border-radius: 8px; padding: 0 20px; background: linear-gradient(135deg, #7b5cf6, #5240e8); color: #fff; cursor: pointer; font-size: 14px; }
.btn-primary:hover { opacity: 0.92; }
.btn-primary:disabled { opacity: 0.6; cursor: not-allowed; }
.my-routes-title { font-size: 18px; font-weight: 600; margin: 40px 0 16px; color: #1f2329; }
.my-routes { display: flex; flex-direction: column; gap: 8px; }
.route-item { display: flex; align-items: center; justify-content: space-between; background: #fff; border-radius: 8px; padding: 12px 16px; cursor: pointer; box-shadow: 0 1px 4px rgba(0,0,0,0.04); }
.route-item:hover { background: #f0f6ff; }
.route-info { flex: 1; }
.route-name { font-weight: 500; color: #1f2329; }
.route-meta { font-size: 12px; color: #86909c; margin-top: 2px; }
.route-del { border: none; background: transparent; color: #f56c6c; cursor: pointer; font-size: 12px; }
.route-remind { border: none; background: transparent; color: #287dfa; cursor: pointer; font-size: 12px; margin-right: 10px; }
.empty-routes { text-align: center; padding: 40px 0; color: #86909c; }
.empty-illu { font-size: 48px; margin-bottom: 12px; }
.empty-title { font-weight: 600; color: #1f2329; }
.empty-sub { font-size: 13px; margin-top: 4px; }

/* ---- 生成态 ---- */
.trip-page.result { display: flex; height: calc(100vh - 112px); }
.gen-left { width: 445px; border-right: 1px solid #e8e8e8; display: flex; flex-direction: column; background: #fff; }
.gen-mid { width: 440px; border-right: 1px solid #e8e8e8; display: flex; flex-direction: column; background: #fff; }
.gen-right { flex: 1; }
.ai-panel-head { padding: 16px; font-weight: 600; border-bottom: 1px solid #f0f0f0; }
.ai-messages { flex: 1; overflow-y: auto; padding: 16px; }
.ai-msg { margin-bottom: 12px; }
.ai-msg.user .ai-bubble { background: #edf2fa; color: #1f2329; }
.ai-msg.assistant .ai-bubble { background: #f7f8fa; color: #1f2329; white-space: pre-wrap; }
.ai-bubble { border-radius: 12px; padding: 12px 16px; max-width: 100%; word-break: break-word; }
.ai-bubble.loading { color: #287dfa; letter-spacing: 4px; }
.ai-input-bar { display: flex; gap: 8px; padding: 12px; border-top: 1px solid #f0f0f0; }
.ai-input-bar input { flex: 1; height: 38px; border: 1px solid #e5e7eb; border-radius: 8px; padding: 0 12px; outline: none; }
.ai-send { width: 44px; height: 38px; border: none; border-radius: 8px; background: #287dfa; color: #fff; cursor: pointer; }
.ai-send:disabled { opacity: 0.5; }
.trip-tabs { display: flex; gap: 24px; padding: 12px 16px; border-bottom: 1px solid #f0f0f0; }
.tab { color: #86909c; cursor: pointer; font-size: 14px; }
.tab.active { color: #1f2329; font-weight: 600; border-bottom: 2px solid #287dfa; padding-bottom: 8px; }
.day-pills { display: flex; gap: 8px; padding: 12px 16px; overflow-x: auto; }
.pill { background: #f7f8fa; color: #86909c; border-radius: 16px; padding: 6px 14px; font-size: 13px; cursor: pointer; white-space: nowrap; }
.pill.active { background: #1a1a1a; color: #fff; }
.pill.muted { color: #c0c4cc; }
.day-cards { flex: 1; overflow-y: auto; padding: 16px; }
.day-card { border-left: 4px solid #287dfa; background: #fff; border-radius: 8px; padding: 14px 16px; margin-bottom: 16px; box-shadow: 0 1px 4px rgba(0,0,0,0.04); }
.day-card-title { font-weight: 600; color: #1f2329; margin-bottom: 8px; }
.day-card-body { font-size: 13px; color: #4e5969; line-height: 1.6; }
.day-detail { border-left: 4px solid #287dfa; background: #fff; border-radius: 8px; padding: 16px; }
.day-card-pre { font-size: 13px; color: #4e5969; line-height: 1.7; white-space: pre-wrap; font-family: inherit; margin: 0; }
.cards-skeleton { display: flex; flex-direction: column; gap: 16px; }
.skeleton-card { height: 80px; background: linear-gradient(90deg, #f0f0f0, #e8e8e8, #f0f0f0); border-radius: 8px; animation: sk 1.4s infinite; }
@keyframes sk { 0% { background-position: 0 0; } 100% { background-position: 200px 0; } }
.gen-actions { display: flex; gap: 12px; padding: 12px 16px; border-top: 1px solid #f0f0f0; }
.gen-actions .btn-secondary, .gen-actions .btn-primary { flex: 1; }

/* ---- 天数介绍弹窗 ---- */
.day-card { cursor: pointer; transition: transform 0.15s, box-shadow 0.15s; }
.day-card:hover { transform: translateY(-2px); box-shadow: 0 4px 12px rgba(0,0,0,0.1); }
.day-dialog :deep(.el-dialog__body) { padding: 16px 24px; }
.day-dialog-body { max-height: 60vh; overflow-y: auto; }
.seg-block { background: #f7f8fa; border-radius: 8px; padding: 12px 16px; margin-bottom: 12px; }
.seg-block.intro { background: linear-gradient(135deg, #e8f1ff, #f0f6ff); }
.seg-label { font-weight: 600; color: #287dfa; font-size: 13px; margin-bottom: 6px; }
.seg-text { font-size: 13px; color: #4e5969; line-height: 1.7; white-space: pre-wrap; }
</style>
