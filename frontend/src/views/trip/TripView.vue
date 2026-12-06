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
              <span class="form-label">📅 日期/时间</span>
              <div class="days-box">
                <input v-model.number="days" class="days-input" type="number" min="1" max="30" />
                <span class="days-unit">天</span>
              </div>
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

        <div class="my-routes-head">
          <h2 class="my-routes-title">我的线路</h2>
          <button class="join-btn" @click="joinByCodePrompt">＋ 加入好友行程</button>
        </div>
        <div class="my-routes">
          <div v-for="t in myTripList" :key="t.id" class="route-item" @click="loadTrip(t)">
            <div class="route-info">
              <div class="route-name">{{ t.title }}</div>
              <div class="route-meta">{{ t.city || '未定' }} · {{ statusLabel(t.status) }}</div>
            </div>
            <div class="route-actions">
              <button class="route-share" @click.stop="openShare(t)">🔗 分享</button>
              <button class="route-del" @click.stop="doDeleteTrip(t.id)">删除</button>
            </div>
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
    <template v-else-if="phase === 'result'">
      <div class="gen-left">
        <div class="ai-panel-head">
          <span class="ai-orb">AI</span>
          <div class="ai-head-text">
            <div class="ai-head-title">AI 行程助手</div>
            <div class="ai-head-sub">{{ planning ? '正在为你规划行程…' : '随时可以问我任何旅行问题' }}</div>
          </div>
          <span class="ai-head-state" :class="{ busy: planning }">{{ planning ? '思考中' : '在线' }}</span>
        </div>
        <div class="ai-messages" ref="msgBox">
          <div v-for="(msg, i) in aiMessages" :key="i" class="ai-msg" :class="msg.role">
            <div class="ai-avatar" :class="msg.role">{{ msg.role === 'user' ? '我' : 'AI' }}</div>
            <div class="ai-msg-main">
              <div class="ai-msg-meta">{{ msg.role === 'user' ? '我' : 'AI 助手' }}</div>
              <div class="ai-bubble">
                <MarkdownView v-if="msg.role === 'assistant'" :text="msg.content" />
                <template v-else>{{ msg.content }}</template>
              </div>
            </div>
          </div>
          <div v-if="planning" class="ai-msg assistant">
            <div class="ai-avatar assistant">AI</div>
            <div class="ai-msg-main">
              <div class="ai-msg-meta">AI 助手</div>
              <div class="ai-bubble loading"><i /><i /><i /></div>
            </div>
          </div>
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
          <span
            v-for="d in dayCards.length"
            :key="d"
            class="pill"
            :class="{ active: activeDay === d }"
            @click="activeDay = d"
          >{{ dayLabel(d) }}</span>
          <span class="pill muted">待安排</span>
        </div>
        <div class="day-cards">
          <template v-if="activeDay === 0">
            <div v-if="itinerary.lead.length" class="trip-overview">
              <div class="ov-head">行程概览</div>
              <p v-for="(p, i) in itinerary.lead" :key="i" class="ov-text">{{ p }}</p>
            </div>

            <div
              v-for="(card, i) in dayCards"
              :key="i"
              class="day-card"
              :style="{ borderLeftColor: cardColor(i) }"
              @click="openDayDetail(i)"
            >
              <div class="day-card-head">
                <span class="day-card-title">{{ dayLabel(i + 1) }}</span>
                <span v-if="card.title" class="day-card-sub">{{ card.title }}</span>
              </div>
              <div class="day-card-body">{{ card.summary || '暂无内容' }}</div>
              <div v-if="card.items.length" class="day-card-tags">
                <span v-for="(it, j) in card.items" :key="j" class="day-tag">{{ it.label }}</span>
              </div>
            </div>

            <div v-if="!dayCards.length" class="cards-skeleton">
              <div v-for="i in 3" :key="i" class="skeleton-card" />
            </div>

            <div v-if="itinerary.tail.length" class="trip-overview tail">
              <div class="ov-head">费用与提示</div>
              <p v-for="(p, i) in itinerary.tail" :key="i" class="ov-text">{{ p }}</p>
            </div>
          </template>

          <div v-else class="day-detail" :style="{ borderLeftColor: cardColor(activeDay - 1) }">
            <div class="day-detail-head">{{ dayLabel(activeDay) }}</div>
            <DayDetail :day="currentDay" />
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
    <!-- ========== 协作编辑态 ========== -->
    <TripCollab
      v-else-if="phase === 'collab' && activeTrip"
      :trip="activeTrip!"
      :user-name="userName"
      @back="backToConfig"
      @share="openShare(activeTrip)"
    />

    <el-dialog v-model="detailVisible" :title="`${dayLabel(detailDay)} · 行程介绍`" width="640px" class="day-dialog" append-to-body>
      <DayDetail :day="detailDayData" />
    </el-dialog>

    <ShareDialog v-model:visible="shareVisible" :trip="shareTrip" />
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, nextTick } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createTrip, myTrips, deleteTrip, joinTrip, addItem, type Trip } from '@/api/trip'
import { chatStream } from '@/api/ai'
import BaiduMap, { type MapMarker, type PhotoMarker } from '@/components/trip/BaiduMap.vue'
import CulturePopup from '@/components/trip/CulturePopup.vue'
import ShareDialog from '@/components/trip/ShareDialog.vue'
import TripCollab from '@/components/trip/TripCollab.vue'
import MarkdownView from '@/components/common/MarkdownView.vue'
import DayDetail from '@/components/trip/DayDetail.vue'
import { parseItinerary, type Itinerary } from '@/utils/markdown'
import { pageAttractions, type Attraction } from '@/api/attraction'

const userName = ref(localStorage.getItem('wenlv_user') ? JSON.parse(localStorage.getItem('wenlv_user')!).nickname || '匿名用户' : '匿名用户')
const statusLabels: Record<string, string> = { planning: '规划中', ongoing: '进行中', finished: '已结束', cancelled: '已取消' }
function statusLabel(s: string) { return statusLabels[s] || s }

const phase = ref<'config' | 'result' | 'collab'>('config')
const route = useRoute()
const router = useRouter()

// ---- 配置态 ----
const fromCities = ref<string[]>(['广州'])
const fromInput = ref('')
const toPlaces = ref<string[]>([])
const toInput = ref('')
const days = ref(3)
const preference = ref('')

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
/** AI 原文解析后的结构化行程：开头叙述 + 按天条目 + 收尾汇总 */
const itinerary = ref<Itinerary>({ lead: [], days: [], tail: [] })
/** 展示用天数卡片（受用户填写的天数上限约束） */
const dayCards = computed(() => itinerary.value.days.slice(0, days.value))
/** 当前查看的那一天 */
const currentDay = computed(() => (activeDay.value > 0 ? dayCards.value[activeDay.value - 1] || null : null))
const msgBox = ref<HTMLElement>()

/** 解析容错：解析器异常时不能把右侧面板变成空白 */
function safeParse(text: string): Itinerary {
  try {
    return parseItinerary(text)
  } catch {
    return { lead: [text], days: [], tail: [] }
  }
}

/** 写入解析结果，并保证当前选中的天不越界（避免重解析后右侧空白） */
function applyItinerary(text: string) {
  itinerary.value = safeParse(text)
  const max = Math.min(days.value, itinerary.value.days.length)
  if (activeDay.value > max) activeDay.value = 0
}

// ---- 天数介绍弹窗 ----
const detailDay = ref(0)
const detailVisible = ref(false)
const detailDayData = computed<Itinerary['days'][number] | null>(
  () => dayCards.value[detailDay.value - 1] || null,
)
function openDayDetail(i: number) {
  detailDay.value = i + 1
  detailVisible.value = true
}

const genMarkers = computed<MapMarker[]>(() => {
  const arr: MapMarker[] = []
  if (fromCities.value[0]) arr.push({ name: fromCities.value[0], city: fromCities.value[0], color: '#f04134' })
  toPlaces.value.forEach((c) => arr.push({ name: c, city: c, color: '#287DFA' }))
  return arr
})

function cardColor(i: number) { return ['#287DFA', '#52C41A', '#FF7A45', '#7B5CF6'][i % 4] }

/** 天数中文标签：第一天 / 第二天 …（超过十天退回数字） */
const CN_DAY = ['一', '二', '三', '四', '五', '六', '七', '八', '九', '十']
function dayLabel(n: number) { return n >= 1 && n <= 10 ? `第${CN_DAY[n - 1]}天` : `第${n}天` }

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
      applyItinerary(fullText)
      nextTick(() => { if (msgBox.value) msgBox.value.scrollTop = msgBox.value.scrollHeight })
    },
    onDone: () => { planning.value = false; applyItinerary(fullText) },
    onError: () => { planning.value = false; ElMessage.error('AI规划失败，请重试') }
  })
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
    onDone: () => {
      planning.value = false
      // 追问里如果重新给了按天安排，右侧行程详情同步刷新
      if (/第\s*(?:\d{1,2}|[一二三四五六七八九十]{1,3})\s*[天日]/.test(fullText)) {
        applyItinerary(fullText)
        activeDay.value = 0
      }
    },
    onError: () => { planning.value = false; ElMessage.error('请求失败') }
  })
}

// ---- 我的线路 / 协作 ----
const myTripList = ref<Trip[]>([])
const saving = ref(false)
const activeTrip = ref<Trip | null>(null)
const shareVisible = ref(false)
const shareTrip = ref<Trip | null>(null)

async function loadMyTrips() { const res = await myTrips(userName.value); myTripList.value = res.data || [] }

/** 点击我的线路 → 进入协作编辑视图 */
async function loadTrip(t: Trip) {
  activeTrip.value = t
  phase.value = 'collab'
}

/** 打开分享弹窗 */
function openShare(t: Trip | null) {
  if (!t) return
  shareTrip.value = t
  shareVisible.value = true
}

/** 从协作视图返回配置态并刷新我的线路 */
function backToConfig() {
  phase.value = 'config'
  loadMyTrips()
}

/** 通过分享码加入好友行程，并进入协作视图 */
async function joinByShareCode(code: string) {
  const trimmed = code.trim().toUpperCase()
  if (!trimmed) { ElMessage.warning('请输入分享码'); return }
  try {
    const res = await joinTrip(trimmed, userName.value)
    ElMessage.success(`已加入「${res.data.title}」，可以一起编辑啦~`)
    await loadMyTrips()
    activeTrip.value = res.data
    phase.value = 'collab'
  } catch { /* 拦截器已提示（分享码无效等） */ }
}

/** 手动输入分享码加入 */
async function joinByCodePrompt() {
  try {
    const { value } = await ElMessageBox.prompt('请输入好友分享的行程分享码', '加入好友行程', {
      confirmButtonText: '加入',
      cancelButtonText: '取消',
      inputPlaceholder: '例如：A1B2C3D4'
    })
    if (value) await joinByShareCode(value as string)
  } catch { /* 用户取消 */ }
}

async function manualCreate() {
  if (!toPlaces.value.length) { ElMessage.warning('请输入目的地'); return }
  try {
    await createTrip({ title: `${toPlaces.value.join('+')}${days.value}日线路`, city: toPlaces.value[0], creatorName: userName.value, creatorId: 0 })
    ElMessage.success('已创建空行程')
    await loadMyTrips()
  } catch { ElMessage.error('创建失败') }
}

async function saveTrip() {
  if (!dayCards.value.length) { ElMessage.warning('暂无行程内容可保存'); return }
  saving.value = true
  try {
    const trip = (await createTrip({
      title: `${toPlaces.value.join('+')}${days.value}日AI线路`,
      city: toPlaces.value[0],
      creatorName: userName.value,
      creatorId: 0,
      description: dayCards.value.map((c, i) => `第${i + 1}天: ${c.summary}`).join('\n')
    })).data
    // 将每天的安排写入协作项目，供成员后续增删候选景点
    for (let i = 0; i < dayCards.value.length; i++) {
      const card = dayCards.value[i]
      const name = (card.summary || `第${i + 1}天安排`).trim().slice(0, 40) || `第${i + 1}天安排`
      await addItem(trip.id, {
        name,
        city: toPlaces.value[0],
        day: i + 1,
        orderSeq: i,
        category: 'day',
        proposedBy: userName.value
      })
    }
    ElMessage.success('已保存，邀请好友一起编辑吧~')
    activeTrip.value = trip
    shareTrip.value = trip
    shareVisible.value = true
    await loadMyTrips()
  } catch { ElMessage.error('保存失败') } finally { saving.value = false }
}

async function doDeleteTrip(id: number) {
  try { await ElMessageBox.confirm('确定删除该行程？此操作不可恢复。', '删除行程', { type: 'warning' }) } catch { return }
  await deleteTrip(id)
  ElMessage.success('已删除')
  await loadMyTrips()
}

onMounted(async () => {
  loadMyTrips()
  loadAttractions()
  // 通过分享链接进入：/trips?join=分享码
  const joinCode = route.query.join
  if (typeof joinCode === 'string' && joinCode.trim()) {
    await joinByShareCode(joinCode)
    // 清理地址栏上的 join 参数，避免刷新重复加入
    router.replace({ path: '/trips' })
  }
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
.form-actions { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; }
.pref-select { height: 40px; border: 1px solid #e5e7eb; border-radius: 8px; padding: 0 12px; background: #fff; color: #86909c; outline: none; }
.btn-secondary { height: 40px; border: 1px solid #287dfa; border-radius: 8px; padding: 0 18px; background: #fff; color: #287dfa; cursor: pointer; font-size: 14px; }
.btn-secondary:hover { background: #f0f6ff; }
.btn-primary { height: 40px; border: none; border-radius: 8px; padding: 0 20px; background: linear-gradient(135deg, #7b5cf6, #5240e8); color: #fff; cursor: pointer; font-size: 14px; }
.btn-primary:hover { opacity: 0.92; }
.btn-primary:disabled { opacity: 0.6; cursor: not-allowed; }
.my-routes-head { display: flex; align-items: center; justify-content: space-between; margin: 40px 0 16px; }
.my-routes-title { font-size: 18px; font-weight: 600; color: #1f2329; margin: 0; }
.join-btn { height: 32px; border: 1px solid #287dfa; background: #fff; color: #287dfa; border-radius: 8px; padding: 0 12px; font-size: 13px; cursor: pointer; }
.join-btn:hover { background: #f0f6ff; }
.my-routes { display: flex; flex-direction: column; gap: 8px; }
.route-item { display: flex; align-items: center; justify-content: space-between; background: #fff; border-radius: 8px; padding: 12px 16px; cursor: pointer; box-shadow: 0 1px 4px rgba(0,0,0,0.04); }
.route-item:hover { background: #f0f6ff; }
.route-info { flex: 1; }
.route-name { font-weight: 500; color: #1f2329; }
.route-meta { font-size: 12px; color: #86909c; margin-top: 2px; }
.route-actions { display: flex; align-items: center; gap: 10px; }
.route-share { border: none; background: transparent; color: #287dfa; cursor: pointer; font-size: 12px; }
.route-share:hover { text-decoration: underline; }
.route-del { border: none; background: transparent; color: #f56c6c; cursor: pointer; font-size: 12px; }
.empty-routes { text-align: center; padding: 40px 0; color: #86909c; }
.empty-illu { font-size: 48px; margin-bottom: 12px; }
.empty-title { font-weight: 600; color: #1f2329; }
.empty-sub { font-size: 13px; margin-top: 4px; }

/* ---- 生成态 ---- */
.trip-page.result { display: flex; height: calc(100vh - 112px); }
.gen-left { width: 445px; border-right: 1px solid #e8e8e8; display: flex; flex-direction: column; background: #fff; }
.gen-mid { width: 440px; border-right: 1px solid #e8e8e8; display: flex; flex-direction: column; background: #fff; }
.gen-right { flex: 1; }
/* ---- 聊天区：头像 + 标签 + 气泡分层，用户/AI 左右分明 ---- */
.ai-panel-head { display: flex; align-items: center; gap: 10px; padding: 14px 16px; border-bottom: 1px solid #eef1f6; background: #fff; }
.ai-orb { width: 32px; height: 32px; border-radius: 10px; display: flex; align-items: center; justify-content: center; font-size: 12px; font-weight: 700; color: #fff; background: linear-gradient(135deg, #7b5cf6, #287dfa); box-shadow: 0 3px 8px rgba(80, 100, 240, 0.28); flex-shrink: 0; }
.ai-head-text { flex: 1; min-width: 0; }
.ai-head-title { font-size: 14px; font-weight: 600; color: #1f2329; line-height: 1.3; }
.ai-head-sub { font-size: 11px; color: #9aa5b4; margin-top: 2px; }
.ai-head-state { font-size: 11px; color: #52c41a; background: #f0fbf2; border-radius: 10px; padding: 3px 9px; }
.ai-head-state.busy { color: #287dfa; background: #eef5ff; }
.ai-messages { flex: 1; overflow-y: auto; padding: 18px 14px 24px; background: #f5f7fb; }
.ai-msg { display: flex; align-items: flex-start; gap: 9px; margin-bottom: 18px; }
.ai-msg.user { flex-direction: row-reverse; }
.ai-avatar { width: 30px; height: 30px; border-radius: 10px; display: flex; align-items: center; justify-content: center; font-size: 11px; font-weight: 600; flex-shrink: 0; }
.ai-avatar.assistant { color: #fff; background: linear-gradient(135deg, #7b5cf6, #287dfa); box-shadow: 0 2px 6px rgba(40, 125, 250, 0.3); }
.ai-avatar.user { color: #2b6bff; background: #e4eeff; }
.ai-msg-main { display: flex; flex-direction: column; min-width: 0; max-width: calc(100% - 42px); }
.ai-msg.user .ai-msg-main { align-items: flex-end; }
.ai-msg-meta { font-size: 11px; color: #9aa5b4; margin: 0 4px 5px; }
.ai-bubble { border-radius: 14px; padding: 12px 14px; max-width: 100%; word-break: break-word; font-size: 13px; line-height: 1.7; }
.ai-msg.assistant .ai-bubble { background: #fff; color: #1f2329; border: 1px solid #e9eef6; border-top-left-radius: 4px; box-shadow: 0 2px 10px rgba(31, 45, 70, 0.06); }
.ai-msg.user .ai-bubble { background: linear-gradient(135deg, #4b8dff, #287dfa); color: #fff; white-space: pre-wrap; border-top-right-radius: 4px; box-shadow: 0 4px 12px rgba(40, 125, 250, 0.24); }
.ai-bubble.loading { display: flex; align-items: center; gap: 5px; padding: 14px 16px; }
.ai-bubble.loading i { width: 6px; height: 6px; border-radius: 50%; background: #a8b6c9; animation: blink 1.2s infinite ease-in-out; }
.ai-bubble.loading i:nth-child(2) { animation-delay: 0.18s; }
.ai-bubble.loading i:nth-child(3) { animation-delay: 0.36s; }
@keyframes blink { 0%, 80%, 100% { opacity: 0.35; transform: translateY(0); } 40% { opacity: 1; transform: translateY(-3px); } }
.ai-input-bar { display: flex; gap: 8px; padding: 12px; border-top: 1px solid #f0f0f0; }
.ai-input-bar input { flex: 1; height: 38px; border: 1px solid #e5e7eb; border-radius: 8px; padding: 0 12px; outline: none; }
.ai-send { width: 44px; height: 38px; border: none; border-radius: 8px; background: #287dfa; color: #fff; cursor: pointer; }
.ai-send:disabled { opacity: 0.5; }
.trip-tabs { display: flex; gap: 24px; padding: 14px 16px 0; border-bottom: 1px solid #eef1f6; background: #fff; }
.tab { color: #86909c; cursor: pointer; font-size: 14px; padding-bottom: 10px; border-bottom: 2px solid transparent; }
.tab.active { color: #1f2329; font-weight: 600; border-bottom-color: #287dfa; }
.day-pills { display: flex; gap: 8px; padding: 12px 16px; overflow-x: auto; background: #fff; border-bottom: 1px solid #f0f2f6; scrollbar-width: none; }
.day-pills::-webkit-scrollbar { display: none; }
.pill { background: #f5f7fb; color: #5c6779; border-radius: 16px; padding: 6px 14px; font-size: 13px; cursor: pointer; white-space: nowrap; transition: all 0.15s; }
.pill:hover { background: #e9f1ff; color: #287dfa; }
.pill.active { background: linear-gradient(135deg, #4b8dff, #287dfa); color: #fff; font-weight: 600; box-shadow: 0 3px 8px rgba(40, 125, 250, 0.3); }
.pill.muted { color: #c0c4cc; background: #fafbfc; border: 1px dashed #e5e8ee; cursor: default; }
.pill.muted:hover { background: #fafbfc; color: #c0c4cc; }
.day-cards { flex: 1; overflow-y: auto; padding: 16px; }
.day-card { border-left: 4px solid #287dfa; background: #fff; border-radius: 8px; padding: 14px 16px; margin-bottom: 16px; box-shadow: 0 1px 4px rgba(0,0,0,0.04); }
.day-card-head { display: flex; align-items: baseline; gap: 8px; flex-wrap: wrap; margin-bottom: 6px; }
.day-card-title { font-weight: 600; color: #1f2329; flex-shrink: 0; }
.day-card-sub { font-size: 12.5px; color: #287dfa; font-weight: 500; }
.day-card-body { font-size: 13px; color: #4e5969; line-height: 1.6; }
.day-card-tags { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 8px; }
.day-tag { font-size: 11px; color: #6b7785; background: #f3f5f9; border-radius: 4px; padding: 2px 7px; }
.day-detail { border-left: 4px solid #287dfa; background: #fff; border-radius: 8px; padding: 16px; }
.day-detail-head { font-weight: 600; color: #1f2329; margin-bottom: 10px; }

/* ---- 总览简介 / 费用汇总 ---- */
.trip-overview { background: #f6f8fc; border-radius: 8px; padding: 12px 16px; margin-bottom: 16px; }
.trip-overview.tail { background: #fffbf0; margin-top: 4px; margin-bottom: 0; }
.ov-head { font-size: 12px; font-weight: 600; color: #86909c; letter-spacing: 0.5px; margin-bottom: 6px; }
.ov-text { margin: 0 0 6px; font-size: 13px; line-height: 1.65; color: #4e5969; }
.ov-text:last-child { margin-bottom: 0; }
.cards-skeleton { display: flex; flex-direction: column; gap: 16px; }
.skeleton-card { height: 80px; background: linear-gradient(90deg, #f0f0f0, #e8e8e8, #f0f0f0); border-radius: 8px; animation: sk 1.4s infinite; }
@keyframes sk { 0% { background-position: 0 0; } 100% { background-position: 200px 0; } }
.gen-actions { display: flex; gap: 12px; padding: 12px 16px; border-top: 1px solid #f0f0f0; }
.gen-actions .btn-secondary, .gen-actions .btn-primary { flex: 1; }

/* ---- 天数介绍弹窗 ---- */
.day-card { cursor: pointer; transition: transform 0.15s, box-shadow 0.15s; }
.day-card:hover { transform: translateY(-2px); box-shadow: 0 4px 12px rgba(0,0,0,0.1); }
.day-dialog :deep(.el-dialog__body) { padding: 16px 24px; max-height: 66vh; overflow-y: auto; }
</style>
