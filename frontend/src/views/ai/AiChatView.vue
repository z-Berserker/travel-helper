<template>
  <div class="chat-page">
    <aside class="session-panel">
      <el-button type="primary" class="new-btn" @click="newSession">新对话</el-button>
      <el-button type="danger" plain class="clear-btn" @click="clearAllSessions">🗑 一键清空全部会话</el-button>
      <div class="session-list">
        <div
          v-for="item in sessions"
          :key="item.id"
          class="session-item"
          :class="{ active: item.id === sessionId }"
          @click="selectSession(item.id)"
        >
          <div class="session-info">
            <div class="session-title">{{ item.title }}</div>
            <div class="session-meta">{{ item.messageCount }} 条消息</div>
          </div>
          <el-button
            type="text"
            class="delete-btn"
            title="删除会话"
            @click.stop="removeSession(item.id)"
          >
            删除
          </el-button>
        </div>
        <el-empty v-if="sessions.length === 0" description="暂无会话" :image-size="60" />
      </div>
    </aside>

    <section class="chat-panel">
      <div class="chat-header">
        <div>
          <h3 class="page-title"><img src="/images/icon-app.png" alt="云小游" style="width:28px;height:28px;border-radius:8px;object-fit:cover;vertical-align:middle;margin-right:8px;" />云小游 · AI 伴游</h3>
          <p class="page-subtitle">景区路线问答 + 酒店性价比推荐 + 语音导览</p>
        </div>
        <div class="header-actions">
          <el-button :type="voiceMode ? 'primary' : 'default'" :plain="!voiceMode" @click="toggleVoiceMode">
            🎧 语音导览{{ voiceMode ? ' · 已开启' : '' }}
          </el-button>
          <el-button @click="newSession">清空当前会话</el-button>
        </div>
      </div>

      <!-- 语音导览工具条（在 AI 伴游对话基础上叠加） -->
      <div v-if="voiceMode" class="voice-bar">
        <div class="voice-row">
          <el-tag size="small" :type="locationStateType">{{ locationStateText }}</el-tag>
          <span class="voice-coord">{{ position ? `${position.latitude.toFixed(4)}, ${position.longitude.toFixed(4)}` : '未获取位置' }}</span>
          <el-button size="small" :loading="locating" class="loc-btn" @click="requestLocation">📍 自动定位</el-button>
          <span v-if="currentAttraction" class="voice-nearest">
            🎯 {{ currentAttraction.name }} · {{ formatDistance(currentAttraction.distanceKm) }}
          </span>
          <span v-else class="voice-nearest muted">附近暂无景区</span>
          <div class="voice-spacer"></div>
          <el-select
            v-model="demoSpot"
            placeholder="选取著名景点（长隆 / 故宫…）"
            size="small"
            clearable
            filterable
            class="demo-select"
            @change="applyDemoSpot"
          >
            <el-option v-for="spot in FAMOUS_SPOTS" :key="spot.name" :label="spot.name" :value="spot.name" />
          </el-select>
          <el-switch v-model="autoGuide" size="small" active-text="自动讲解" />
        </div>
        <div class="voice-row secondary">
          <span class="fence-label">讲解围栏</span>
          <el-slider v-model="fenceRadius" :min="200" :max="2000" :step="100" size="small" class="fence-slider" />
          <span class="fence-value">{{ fenceRadius }} 米</span>
          <div class="nearby-chips">
            <button
              v-for="item in nearby.slice(0, 4)"
              :key="item.id"
              type="button"
              class="nearby-chip"
              :class="{ active: currentAttraction?.id === item.id }"
              @click="selectNearby(item)"
            >
              {{ item.name }} · {{ formatDistance(item.distanceKm) }}
            </button>
          </div>
        </div>
      </div>

      <div ref="listRef" class="message-list">
        <div v-for="(item, index) in messages" :key="index" class="message" :class="item.role">
          <div class="bubble" v-if="item.content">
            <MarkdownView v-if="item.role === 'assistant'" :text="item.content" />
            <template v-else>{{ item.content }}</template>
          </div>
          <div v-if="item.role === 'assistant' && item.content" class="msg-tools">
            <button v-if="ttsSupported" type="button" class="msg-audio-btn" @click="speakMessage(item.content)">
              🔊 语音播报
            </button>
          </div>
          <!-- 酒店推荐卡片（持久化，刷新不丢失） -->
          <div class="hotel-cards" v-if="item.hotels && item.hotels.length">
            <div class="cards-title">🏨 为你推荐 {{ item.hotels.length }} 家性价比酒店（点击可跳携程预订）</div>
            <div v-for="(h, hi) in item.hotels" :key="h.id" class="hotel-mini-card" @click="router.push(`/hotels/${h.id}`)">
              <div class="hc-rank">{{ hi + 1 }}</div>
              <div class="hc-info">
                <div class="hc-name">{{ h.name }}</div>
                <div class="hc-meta">
                  <el-rate :model-value="h.rating || 0" disabled size="small" />
                  <span class="hc-sales">月销 {{ h.sales || 0 }}</span>
                  <span class="hc-dist" v-if="h.distance != null">距景区 {{ h.distance }}km</span>
                </div>
                <div class="hc-tags" v-if="h.tags">
                  <span v-for="t in h.tags.split(',').slice(0, 3)" :key="t" class="hc-tag">{{ t }}</span>
                </div>
              </div>
              <div class="hc-right">
                <div class="hc-price">¥{{ h.price }}</div>
                <el-button size="small" type="warning" @click.stop="goCtrip(h)">携程预订</el-button>
              </div>
            </div>
            <el-button text type="primary" class="more-hotels" @click="router.push('/hotels')">查看完整排行 →</el-button>
          </div>
        </div>
        <div v-if="sending && !streamingText" class="message assistant">
          <div class="bubble typing">正在思考...</div>
        </div>
        <div v-if="listening || interimText" class="message user listening-row">
          <div class="bubble listening-bubble">
            <span class="listening-dot"></span>
            {{ interimText || '正在聆听…请说出您的问题' }}
          </div>
        </div>
        <el-empty
          v-if="messages.length === 0 && !sending"
          description="试试问我：推荐广州长隆一日游路线，或问「广州住哪里性价比高」"
        />
      </div>

      <!-- 快捷指令栏 -->
      <div class="quick-bar">
        <el-button size="small" round @click="quickRecommendHotels('')">🏨 推荐附近酒店</el-button>
        <el-button size="small" round @click="quickRecommendHotels('广州')">🏨 广州长隆周边</el-button>
        <el-button size="small" round @click="quickRecommendHotels('三亚')">🏨 三亚海景酒店</el-button>
        <el-button size="small" round @click="quickRecommendHotels('丽江')">🏨 丽江古城客栈</el-button>
      </div>

      <div class="composer">
        <el-input
          v-model="input"
          class="composer-input"
          type="textarea"
          :rows="2"
          resize="none"
          placeholder="例如：推荐广州长隆一日游路线，或问「广州住哪里性价比高」"
          @keyup.enter.exact="send"
        />
        <el-tooltip :content="sttSupported ? '语音提问' : '当前浏览器不支持语音识别'" placement="top">
          <el-button
            class="mic-button"
            :class="{ listening }"
            :disabled="!sttSupported || sending"
            @click="toggleListen"
          >
            {{ listening ? '⏹' : '🎤' }}
          </el-button>
        </el-tooltip>
        <el-button type="primary" :loading="sending" @click="send">发送</el-button>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { chatStream, clearSessions, deleteSession, listMessages, listSessions, type AiSession } from '@/api/ai'
import { recommend, type Hotel } from '@/api/hotel'
import { ipLocate, nearbyAttractions, type NearbyAttraction } from '@/api/attraction'
import { buildCtripUrl } from '@/utils/ctrip'
import { createRecognizer, getSpeechSupport, speak, stopSpeaking } from '@/utils/speech'
import MarkdownView from '@/components/common/MarkdownView.vue'

const router = useRouter()

interface ViewMessage {
  role: 'user' | 'assistant'
  content: string
  hotels?: Hotel[]
}

interface PositionState {
  latitude: number
  longitude: number
  accuracy: number
}

/** 著名景点快捷定位：选中即把当前位置设为景点坐标，并自动开始讲解 */
const FAMOUS_SPOTS = [
  { name: '广州长隆旅游度假区', keyword: '长隆', latitude: 23.0065, longitude: 113.3285 },
  { name: '北京故宫博物院', keyword: '故宫', latitude: 39.9163, longitude: 116.3972 },
  { name: '杭州西湖', keyword: '西湖', latitude: 30.2461, longitude: 120.149 },
  { name: '上海外滩', keyword: '外滩', latitude: 31.2397, longitude: 121.489 },
  { name: '成都宽窄巷子', keyword: '宽窄巷子', latitude: 30.6697, longitude: 104.0554 },
  { name: '西安秦始皇兵马俑', keyword: '兵马俑', latitude: 34.3841, longitude: 109.2785 },
{ name: '岳麓山—橘子洲旅游区', keyword: '岳麓山', latitude: 28.194667, longitude: 112.943373 }
]

const sessions = ref<AiSession[]>([])
const sessionId = ref<number | null>(null)
const messages = ref<ViewMessage[]>([])
const input = ref('')
const sending = ref(false)
const streamingText = ref('')
const listRef = ref<HTMLDivElement>()

const support = getSpeechSupport()
const ttsSupported = support.tts
const sttSupported = support.stt

const voiceMode = ref(false)
const locating = ref(false)
const position = ref<PositionState | null>(null)
const nearby = ref<NearbyAttraction[]>([])
const currentAttraction = ref<NearbyAttraction | null>(null)
const fenceRadius = ref(500)
const autoGuide = ref(true)
const demoSpot = ref('')
const listening = ref(false)
const interimText = ref('')

let watchId: number | null = null
let recognizer: ReturnType<typeof createRecognizer> | null = null
let lastQueryAt = 0
let lastQueryLat = 0
let lastQueryLng = 0
const triggeredAt = new Map<number, number>()

const locationStateText = computed(() => {
  if (locating.value) {
    return position.value ? '已定位' : '定位中…'
  }
  return position.value ? '已停止' : '未开启'
})

const locationStateType = computed(() => {
  if (locating.value && position.value) {
    return 'success'
  }
  if (locating.value) {
    return 'info'
  }
  return position.value ? 'warning' : 'info'
})

/** 解析 assistant content：若为酒店推荐 JSON 则提取 text + hotels */
function parseContent(content: string): { text: string; hotels?: Hotel[] } {
  if (!content) return { text: '' }
  const trimmed = content.trim()
  if (trimmed.startsWith('{') && trimmed.includes('"hotels"')) {
    try {
      const obj = JSON.parse(trimmed)
      if (obj.hotels && Array.isArray(obj.hotels)) {
        return { text: obj.text || '', hotels: obj.hotels as Hotel[] }
      }
    } catch { /* 非 JSON，按纯文本处理 */ }
  }
  return { text: content }
}

async function refreshSessions() {
  sessions.value = (await listSessions()).data
}

async function loadMessages(id: number) {
  const result = await listMessages(id)
  messages.value = result.data
    .filter((item) => item.role === 'user' || item.role === 'assistant')
    .map((item) => {
      if (item.role === 'assistant') {
        const parsed = parseContent(item.content)
        return { role: 'assistant' as const, content: parsed.text, hotels: parsed.hotels }
      }
      return { role: 'user' as const, content: item.content }
    })
  await scrollToBottom()
}

async function selectSession(id: number) {
  sessionId.value = id
  await loadMessages(id)
}

async function newSession() {
  sessionId.value = null
  messages.value = []
  input.value = ''
  streamingText.value = ''
  await refreshSessions()
}

/** 一键清空当前用户的全部历史会话（含消息），删除前二次确认 */
async function clearAllSessions() {
  if (!sessions.value.length) {
    ElMessage.info('暂无历史会话')
    return
  }
  const count = sessions.value.length
  try {
    await ElMessageBox.confirm(`确定删除全部 ${count} 个历史会话吗？删除后不可恢复。`, '一键清空', {
      type: 'warning',
      confirmButtonText: '全部删除',
      cancelButtonText: '取消'
    })
  } catch {
    return
  }
  try {
    const res = await clearSessions()
    sessionId.value = null
    messages.value = []
    input.value = ''
    streamingText.value = ''
    await refreshSessions()
    ElMessage.success(`已清空 ${res.data ?? count} 个历史会话`)
  } catch {
    ElMessage.error('清空失败，请稍后重试')
  }
}

async function removeSession(id: number) {
  try {
    await deleteSession(id)
    await refreshSessions()
    if (sessionId.value === id) {
      sessionId.value = null
      messages.value = []
      input.value = ''
      streamingText.value = ''
    }
  } catch (error) {
    ElMessage.error('删除失败，请稍后重试')
  }
}

async function scrollToBottom() {
  await nextTick()
  if (listRef.value) listRef.value.scrollTop = listRef.value.scrollHeight
}

/* ==================== 语音导览（基于 AI 伴游） ==================== */

function formatDistance(km: number): string {
  return km < 1 ? `${Math.round(km * 1000)} 米` : `${km.toFixed(1)} 公里`
}

/** 去掉 Markdown 标记，得到适合语音朗读的纯文本 */
function toPlainText(markdown: string): string {
  return markdown
    .replace(/```[\s\S]*?```/g, '')
    .replace(/\[(.*?)\]\(.*?\)/g, '$1')
    .replace(/[*#`>|]/g, '')
    .replace(/-{3,}/g, '')
    .replace(/\s+/g, ' ')
    .trim()
}

/** 基于景区资料生成讲解词（本地模板，不消耗 AI Token） */
function buildGuideText(item: NearbyAttraction): string {
  const parts: string[] = [`欢迎来到${item.name}。`]
  const desc = (item.description || '').replace(/<[^>]+>/g, '').trim()
  if (desc) {
    parts.push(desc.length > 160 ? `${desc.slice(0, 160)}……` : desc)
  } else {
    parts.push(`${item.name}位于${item.province || ''}${item.city || ''}，是${item.level || ''}${item.category || ''}景区。`)
  }
  if (item.openTime) {
    parts.push(`开放时间：${item.openTime}。`)
  }
  if (item.ticketPrice != null) {
    parts.push(Number(item.ticketPrice) > 0 ? `参考票价 ${item.ticketPrice} 元。` : '景区免费开放。')
  }
  parts.push('游览中您可以随时问我，前面那个景点是什么。')
  return parts.join('')
}

function haversineKm(lat1: number, lng1: number, lat2: number, lng2: number): number {
  const earthRadius = 6371
  const toRad = (value: number) => (value * Math.PI) / 180
  const dLat = toRad(lat2 - lat1)
  const dLng = toRad(lng2 - lng1)
  const a =
    Math.sin(dLat / 2) * Math.sin(dLat / 2) +
    Math.cos(toRad(lat1)) * Math.cos(toRad(lat2)) * Math.sin(dLng / 2) * Math.sin(dLng / 2)
  return earthRadius * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a))
}

function toggleVoiceMode() {
  if (voiceMode.value) {
    voiceMode.value = false
    stopLocating()
    stopSpeaking()
    return
  }
  voiceMode.value = true
  if (!support.geolocation) {
    ElMessage.warning('当前浏览器不支持定位，尝试 IP 定位兜底')
    void fallbackIpLocation()
    return
  }
  locating.value = true
  demoSpot.value = ''
  watchId = navigator.geolocation.watchPosition(onPosition, onPositionError, {
    enableHighAccuracy: true,
    timeout: 15000,
    maximumAge: 5000
  })
  ElMessage.success('语音导览已开启：靠近景区将自动讲解')
}

function onPosition(pos: GeolocationPosition) {
  const next: PositionState = {
    latitude: pos.coords.latitude,
    longitude: pos.coords.longitude,
    accuracy: pos.coords.accuracy
  }
  position.value = next
  const now = Date.now()
  const moved = haversineKm(lastQueryLat, lastQueryLng, next.latitude, next.longitude)
  if (now - lastQueryAt > 10000 || moved > 0.025) {
    lastQueryAt = now
    lastQueryLat = next.latitude
    lastQueryLng = next.longitude
    loadNearby(next.latitude, next.longitude)
  }
}

function onPositionError(error: GeolocationPositionError) {
  locating.value = false
  // 浏览器原生定位失败（权限拒绝/超时/非安全上下文）→ 高德 IP 定位兜底，城市级精度
  void fallbackIpLocation()
}

/** 高德 IP 定位兜底：桌面浏览器定位服务境内常不可用、非 HTTPS 环境被禁用，降级到城市级坐标 */
async function fallbackIpLocation() {
  try {
    const res = await ipLocate()
    const { latitude, longitude, city } = res.data
    position.value = { latitude, longitude, accuracy: 8000 }
    lastQueryAt = 0
    lastQueryLat = latitude
    lastQueryLng = longitude
    ElMessage.success(`浏览器定位不可用，已通过 IP 定位到「${city || '您所在城市'}」（城市级精度）`)
    await loadNearby(latitude, longitude)
  } catch {
    ElMessage.warning('定位失败，可选取下方著名景点（模拟位置）演示')
  } finally {
    locating.value = false
  }
}

function stopLocating() {
  if (watchId != null) {
    navigator.geolocation.clearWatch(watchId)
    watchId = null
  }
  locating.value = false
}

async function loadNearby(latitude: number, longitude: number) {
  try {
    const result = await nearbyAttractions({ latitude, longitude, radiusKm: 5, limit: 20 })
    nearby.value = result.data || []
    const first = nearby.value[0] || null
    if (first && (!currentAttraction.value || currentAttraction.value.id !== first.id)) {
      currentAttraction.value = first
    }
    maybeAutoGuide()
    return nearby.value
  } catch {
    /* 静默失败，不打断对话 */
    return []
  }
}

/** 进入围栏自动讲解（同一景区 5 分钟内不重复），讲解消息直接进入当前 AI 对话 */
function maybeAutoGuide() {
  if (!autoGuide.value || !currentAttraction.value) {
    return
  }
  const distanceMeters = currentAttraction.value.distanceKm * 1000
  if (distanceMeters > fenceRadius.value) {
    return
  }
  const last = triggeredAt.get(currentAttraction.value.id) || 0
  if (Date.now() - last < 5 * 60 * 1000) {
    return
  }
  triggeredAt.set(currentAttraction.value.id, Date.now())
  const item = currentAttraction.value
  messages.value.push({ role: 'assistant', content: `【语音导览】${buildGuideText(item)}` })
  scrollToBottom()
  speakMessage(buildGuideText(item))
  ElMessage.success(`已进入「${item.name}」围栏，自动开始讲解`)
}

function selectNearby(item: NearbyAttraction) {
  currentAttraction.value = item
  messages.value.push({ role: 'assistant', content: `【语音导览】${buildGuideText(item)}` })
  scrollToBottom()
  speakMessage(buildGuideText(item))
}

function applyDemoSpot(name: string) {
  const spot = FAMOUS_SPOTS.find((item) => item.name === name)
  if (!spot) {
    return
  }
  stopLocating()
  position.value = { latitude: spot.latitude, longitude: spot.longitude, accuracy: 15 }
  lastQueryAt = 0
  lastQueryLat = spot.latitude
  lastQueryLng = spot.longitude
  ElMessage.success(`已定位到著名景点：${spot.name}`)
  void applyFamousSpot(spot)
}

/** 加载著名景点周边景区，命中同名景区则自动开始语音讲解 */
async function applyFamousSpot(spot: { name: string; keyword: string; latitude: number; longitude: number }) {
  const list = await loadNearby(spot.latitude, spot.longitude)
  // 匹配优先级：精确同名 → 名称含关键词（如"长隆"）→ 距离最近的景区
  const match = list.find((item) => item.name === spot.name)
    || list.find((item) => item.name.includes(spot.keyword))
    || list[0]
  if (match) {
    selectNearby(match)
  } else {
    ElMessage.warning(`${spot.name}周边暂无景区数据`)
  }
}

/** 主动重新获取一次定位（watchPosition 之外的一次性兜底） */
function requestLocation() {
  if (!support.geolocation) {
    ElMessage.warning('当前浏览器不支持定位，尝试 IP 定位兜底')
    void fallbackIpLocation()
    return
  }
  locating.value = true
  navigator.geolocation.getCurrentPosition(onPosition, onPositionError, {
    enableHighAccuracy: true,
    timeout: 15000,
    maximumAge: 5000
  })
}

function speakMessage(text: string) {
  if (!ttsSupported) {
    ElMessage.warning('当前浏览器不支持语音播报')
    return
  }
  speak(toPlainText(text), {
    onError: () => ElMessage.warning('语音播报失败')
  })
}

function toggleListen() {
  if (!sttSupported) {
    ElMessage.warning('当前浏览器不支持语音识别，请使用文字输入')
    return
  }
  if (listening.value) {
    recognizer?.stop()
    return
  }
  stopSpeaking()
  listening.value = true
  interimText.value = ''
  recognizer = createRecognizer({
    onStart: () => {
      listening.value = true
    },
    onResult: (text, isFinal) => {
      interimText.value = text
      if (isFinal) {
        interimText.value = ''
        askByVoice(text)
      }
    },
    onEnd: () => {
      listening.value = false
    },
    onError: (error) => {
      listening.value = false
      const message = error === 'not-allowed'
        ? '麦克风权限被拒绝，请在浏览器中允许麦克风'
        : `语音识别失败：${error}`
      ElMessage.warning(message)
    }
  })
  try {
    recognizer.start()
  } catch {
    listening.value = false
    ElMessage.warning('语音识别启动失败，请重试')
  }
}

async function askByVoice(text: string) {
  const question = text.trim()
  if (!question || sending.value) {
    return
  }
  messages.value.push({ role: 'user', content: `🎤 ${question}` })
  await scrollToBottom()
  await sendMessage(question)
}

/* ==================== AI 对话 ==================== */

/** 快捷推荐酒店（前端直接调接口，不入库，仅当前展示） */
async function quickRecommendHotels(city: string) {
  if (sending.value) return
  const label = city ? `帮我推荐${city}性价比高的酒店` : '帮我推荐附近性价比高的酒店'
  messages.value.push({ role: 'user', content: label })
  await scrollToBottom()
  sending.value = true
  try {
    const res = await recommend({ city: city || undefined, limit: 6 })
    const hotels = res.data || []
    const intro = hotels.length ? `精选 ${hotels.length} 家性价比酒店：` : '暂未找到匹配酒店'
    messages.value.push({ role: 'assistant', content: intro, hotels })
    await scrollToBottom()
    if (voiceMode.value && ttsSupported) {
      speakMessage(intro)
    }
  } catch {
    messages.value.push({ role: 'assistant', content: '酒店推荐服务暂时不可用' })
  } finally {
    sending.value = false
  }
}

function goCtrip(hotel: Hotel) {
  const url = buildCtripUrl(hotel)
  if (!window.open(url, '_blank', 'noopener')) ElMessage.warning('弹窗被拦截，请允许本站弹窗后重试')
}

async function send() {
  const text = input.value.trim()
  if (!text || sending.value) return
  input.value = ''
  messages.value.push({ role: 'user', content: text })
  await sendMessage(text)
}

/** 发送消息并接收 AI 回复；语音导览模式下自动播报回复 */
async function sendMessage(text: string) {
  streamingText.value = ''
  const assistant: ViewMessage = { role: 'assistant', content: '' }
  messages.value.push(assistant)
  sending.value = true
  await scrollToBottom()
  try {
    await chatStream(
      { sessionId: sessionId.value, message: text },
      {
        onChunk: (chunk) => {
          assistant.content += chunk
          streamingText.value = assistant.content
          scrollToBottom()
        },
        onDone: async () => {
          sending.value = false
          streamingText.value = ''
          // 后端可能返回酒店推荐 JSON，解析后渲染卡片
          const parsed = parseContent(assistant.content)
          assistant.content = parsed.text
          assistant.hotels = parsed.hotels
          await refreshSessions()
          if (!sessionId.value && sessions.value.length > 0) {
            sessionId.value = sessions.value[0].id
          }
          if (voiceMode.value && ttsSupported && assistant.content) {
            speakMessage(assistant.content)
          }
        },
        onError: (error) => {
          sending.value = false
          streamingText.value = ''
          ElMessage.error(error.message)
        }
      }
    )
  } catch {
    sending.value = false
    streamingText.value = ''
    ElMessage.error('AI 对话失败，请稍后重试')
  }
}

onMounted(async () => {
  await refreshSessions()
  if (sessions.value.length > 0) await selectSession(sessions.value[0].id)
})

onBeforeUnmount(() => {
  stopLocating()
  stopSpeaking()
  recognizer?.stop()
})
</script>

<style scoped>
.chat-page { display: grid; grid-template-columns: 240px minmax(0, 1fr); gap: 16px; height: calc(100vh - 112px); }

/* 手机端：会话栏改顶部堆叠区，聊天面板全宽，杜绝横向溢出 */
@media (max-width: 768px) {
  .chat-page {
    grid-template-columns: 1fr;
    height: auto;
    gap: 12px;
  }
  .session-panel {
    max-height: 220px;
    padding: 12px;
  }
  .session-list {
    max-height: 140px;
    overflow-y: auto;
  }
  .chat-panel {
    padding: 14px 12px;
    min-height: 60vh;
  }
  .hotel-cards { max-width: 100%; }
}
.session-panel { background: var(--wenlv-card-bg); border-radius: var(--wenlv-radius, 8px); padding: 16px; display: flex; flex-direction: column; min-height: 0; }
.new-btn { width: 100%; margin: 0 0 8px; }
.clear-btn { width: 100%; margin: 0 0 12px; }
.session-list { overflow-y: auto; flex: 1; }
.session-item { padding: 10px 12px; border-radius: 6px; cursor: pointer; margin-bottom: 4px; display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.session-item:hover { background: var(--wenlv-hover-bg); }
.session-item.active { background: var(--wenlv-active-bg); }
.session-info { flex: 1; min-width: 0; }
.delete-btn { flex-shrink: 0; font-size: 12px; color: var(--el-color-danger); opacity: 0; transition: opacity 0.15s; }
.session-item:hover .delete-btn { opacity: 1; }
.session-title { font-size: 13px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.session-meta { margin-top: 4px; font-size: 12px; color: var(--wenlv-muted); }
.chat-panel { background: var(--wenlv-card-bg); border-radius: var(--wenlv-radius, 8px); display: flex; flex-direction: column; min-height: 0; padding: 20px 24px; }
.chat-header { display: flex; align-items: center; justify-content: space-between; padding-bottom: 12px; border-bottom: 1px solid var(--wenlv-border); gap: 12px; flex-wrap: wrap; }
.header-actions { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.voice-bar {
  margin-top: 10px;
  padding: 10px 12px;
  border: 1px solid var(--wenlv-border-weak);
  background: var(--wenlv-soft-bg);
  border-radius: 10px;
  display: flex;
  flex-direction: column;
  gap: 6px;
}
.voice-row { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; font-size: 13px; color: var(--wenlv-text); }
.voice-row.secondary { gap: 8px; }
.voice-coord { font-size: 12px; color: var(--wenlv-muted); }
.voice-nearest { font-size: 13px; color: var(--wenlv-primary); font-weight: 600; }
.voice-nearest.muted { color: var(--wenlv-muted); font-weight: 400; }
.voice-spacer { flex: 1; }
.demo-select { width: 210px; }
.fence-label { font-size: 12px; color: var(--wenlv-muted); }
.fence-slider { width: 150px; }
.fence-value { font-size: 12px; color: var(--wenlv-primary); font-weight: 600; min-width: 52px; }
.nearby-chips { display: flex; gap: 6px; flex-wrap: wrap; }
.nearby-chip {
  border: 1px solid var(--wenlv-border);
  background: var(--wenlv-card-bg);
  color: var(--wenlv-muted);
  font-size: 12px;
  border-radius: 12px;
  padding: 3px 10px;
  cursor: pointer;
  transition: all 0.18s ease;
  max-width: 220px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.nearby-chip:hover { border-color: var(--wenlv-primary); color: var(--wenlv-primary); }
.nearby-chip.active { background: var(--wenlv-primary-soft); border-color: var(--wenlv-primary); color: var(--wenlv-primary); font-weight: 600; }
.message-list { flex: 1; overflow-y: auto; padding: 16px 4px; }
.message { display: flex; margin-bottom: 12px; flex-direction: column; }
.message.user { align-items: flex-end; }
.message.assistant { align-items: flex-start; }
.bubble { max-width: 72%; padding: 10px 14px; border-radius: var(--wenlv-radius, 8px); line-height: 1.6; white-space: pre-wrap; word-break: break-word; font-size: 14px; }
.message.user .bubble { background: var(--wenlv-primary); color: #fff; }
.message.assistant .bubble { background: var(--wenlv-soft-bg); color: var(--wenlv-text); white-space: normal; }
.typing { color: var(--wenlv-muted); }
.msg-tools { margin-top: 4px; }
.msg-audio-btn { border: none; background: transparent; color: var(--wenlv-primary); font-size: 12px; cursor: pointer; padding: 0 4px; }
.listening-row { margin-top: -4px; }
.listening-bubble { background: var(--wenlv-primary-soft) !important; color: var(--wenlv-primary) !important; display: flex; align-items: center; gap: 8px; }
.listening-dot { width: 8px; height: 8px; border-radius: 50%; background: var(--wenlv-primary); animation: blink 1s ease-in-out infinite; }
@keyframes blink { 0%, 100% { opacity: 0.3; transform: scale(0.8); } 50% { opacity: 1; transform: scale(1.1); } }
.hotel-cards { max-width: 88%; background: var(--wenlv-soft-bg); border-radius: var(--wenlv-radius, 8px); padding: 12px; display: flex; flex-direction: column; gap: 8px; }
.cards-title { font-size: 13px; font-weight: 600; color: var(--wenlv-text); }
.hotel-mini-card { background: var(--wenlv-card-bg); border-radius: 6px; padding: 10px 12px; display: flex; gap: 10px; align-items: center; border: 1px solid var(--wenlv-border-weak); cursor: pointer; }
.hotel-mini-card:hover { box-shadow: var(--wenlv-shadow); }
.hc-rank { width: 24px; height: 24px; border-radius: 50%; background: var(--wenlv-primary); color: #fff; font-size: 12px; font-weight: 700; display: flex; align-items: center; justify-content: center; flex-shrink: 0; }
.hc-info { flex: 1; min-width: 0; }
.hc-name { font-size: 14px; font-weight: 600; margin-bottom: 2px; }
.hc-meta { display: flex; align-items: center; gap: 8px; font-size: 12px; color: var(--wenlv-muted); }
.hc-tags { margin-top: 4px; display: flex; gap: 4px; flex-wrap: wrap; }
.hc-tag { font-size: 11px; color: var(--wenlv-muted); background: var(--wenlv-tag-bg); padding: 1px 6px; border-radius: 3px; }
.hc-right { display: flex; flex-direction: column; align-items: flex-end; gap: 4px; flex-shrink: 0; }
.hc-price { font-size: 16px; font-weight: 700; color: #ff4d4f; }
.more-hotels { align-self: flex-end; font-size: 12px; }
.quick-bar { display: flex; gap: 8px; padding: 8px 0 4px; flex-wrap: wrap; }
.composer { display: flex; gap: 10px; align-items: flex-end; padding-top: 12px; border-top: 1px solid var(--wenlv-border); }
.composer-input { flex: 1; }
.mic-button { width: 44px; height: 44px; border-radius: 50%; font-size: 18px; padding: 0; flex-shrink: 0; border: 1px solid var(--wenlv-border); background: var(--wenlv-card-bg); color: var(--wenlv-text); }
.mic-button:hover { border-color: var(--wenlv-primary); color: var(--wenlv-primary); }
.mic-button.listening { background: var(--wenlv-primary); border-color: var(--wenlv-primary); color: #fff; animation: mic-pulse 1.5s ease-in-out infinite; }
@keyframes mic-pulse {
  0%, 100% { box-shadow: 0 0 0 0 rgba(239, 68, 68, 0.3); }
  50% { box-shadow: 0 0 0 10px rgba(239, 68, 68, 0); }
}
</style>
