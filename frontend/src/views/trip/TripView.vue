<template>
  <div class="trip-page" :class="phase">
    <!-- ========== 配置态：左表单 + 右地图 ========== -->
    <template v-if="phase === 'config'">
      <div class="config-left">
        <h1 class="ai-title">✦ 云小游 · AI行程助手</h1>
        <div class="config-card">
          <div class="form-row">
            <span class="form-label">出发地</span>
            <div class="tag-list">
              <span class="tag" v-for="(c, i) in fromCities" :key="i">
                {{ c }}<span class="tag-x" @click="fromCities.splice(i, 1)">×</span>
              </span>
              <div class="tag-input-wrap">
                <input
                  v-model="fromInput"
                  class="tag-input"
                  placeholder="+"
                  @keydown.enter="addFrom"
                  @focus="fromSuggOpen = true; refreshSuggs('from')"
                  @blur="blurSugg('from')"
                />
                <div v-if="fromSuggOpen && fromSuggs.length" class="sugg-pop">
                  <div v-for="(s, i) in fromSuggs" :key="'f' + s.type + s.label + i" class="sugg-item" @mousedown.prevent="pickSugg(s, 'from')">
                    <span class="sugg-name">{{ s.label }}</span>
                    <span class="sugg-type">{{ s.type }}</span>
                    <span v-if="s.sub" class="sugg-sub">{{ s.sub }}</span>
                  </div>
                </div>
              </div>
            </div>
          </div>
          <div class="form-row-double">
            <div class="form-cell">
              <span class="form-label">📍 目的地</span>
              <div class="tag-list">
                <span class="tag" v-for="(d, i) in toPlaces" :key="i">
                  {{ d }}<span class="tag-x" @click="toPlaces.splice(i, 1)">×</span>
                </span>
                <div class="tag-input-wrap">
                  <input
                    v-model="toInput"
                    class="tag-input"
                    placeholder="输入目的地 / 景点"
                    @keydown.enter="addPlace"
                    @focus="toSuggOpen = true; refreshSuggs('to')"
                    @blur="blurSugg('to')"
                  />
                  <div v-if="toSuggOpen && toSuggs.length" class="sugg-pop">
                    <div v-for="(s, i) in toSuggs" :key="'t' + s.type + s.label + i" class="sugg-item" @mousedown.prevent="pickSugg(s, 'to')">
                      <span class="sugg-name">{{ s.label }}</span>
                      <span class="sugg-type">{{ s.type }}</span>
                      <span v-if="s.sub" class="sugg-sub">{{ s.sub }}</span>
                    </div>
                  </div>
                </div>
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
          <div class="form-row">
            <span class="form-label">🛫 出发日期（可选）</span>
            <div class="days-box">
              <input v-model="startDate" type="date" class="days-input" style="width: 150px; text-align: left;" />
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
        <BaiduMap :markers="configMarkers" :photo-markers="photoMarkers" :pick-cities="pickCityList" :show-polyline="true" :zoom="5" @photo-click="handlePhotoClick" @city-pick="onCityPick" />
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
      <div class="panel-toggles">
        <button :class="{ off: !leftOpen }" @click="togglePanel('left')">💬 对话</button>
        <button :class="{ off: !midOpen }" @click="togglePanel('mid')">📋 行程</button>
        <button :class="{ off: !rightOpen }" @click="togglePanel('right')">🗺️ 地图</button>
      </div>
      <div v-if="leftOpen" class="gen-left" :class="{ collapsed: aiCollapsed }" :style="{ width: leftW + 'px' }">
        <div class="ai-panel-head">
          <div class="ai-head-left">
            <img class="ai-avatar ai-avatar-bot" src="/images/icon-app.png" alt="云小游" />
            <div class="ai-head-text">
              <div class="ai-head-title">云小游</div>
              <div class="ai-head-sub"><span class="dot" :class="{ on: !planning }"></span>{{ planning ? '思考中…' : '在线' }}</div>
            </div>
          </div>
          <div class="panel-head-actions">
            <button class="ai-toggle" @click="aiCollapsed = !aiCollapsed">{{ aiCollapsed ? '展开' : '收起' }}</button>
            <button class="panel-close" title="关闭面板" @click="togglePanel('left')">×</button>
          </div>
        </div>

        <div v-show="!aiCollapsed" class="ai-body">
          <div class="ai-messages" ref="msgBox">
            <div v-for="(msg, i) in aiMessages" :key="i" class="ai-msg" :class="msg.role">
              <img
                v-if="msg.role === 'assistant'"
                class="ai-avatar ai-avatar-bot"
                src="/images/icon-app.png"
                alt="云小游"
              />
              <div v-else class="ai-avatar ai-avatar-me">{{ userInitial }}</div>
              <div class="ai-msg-body">
                <div class="ai-msg-name">{{ msg.role === 'assistant' ? '云小游' : userName }}</div>
                <div class="ai-bubble">
                  <MarkdownView v-if="msg.role === 'assistant'" :text="msg.content" />
                  <template v-else>{{ msg.content }}</template>
                </div>
              </div>
            </div>
            <div v-if="planning" class="ai-msg assistant">
              <img class="ai-avatar ai-avatar-bot" src="/images/icon-app.png" alt="云小游" />
              <div class="ai-msg-body">
                <div class="ai-msg-name">云小游</div>
                <div class="ai-bubble loading"><span></span><span></span><span></span></div>
              </div>
            </div>
          </div>
          <div class="ai-quick">
            <span class="ai-quick-chip" @click="quickAsk('帮我优化第2天的安排')">优化第2天</span>
            <span class="ai-quick-chip" @click="quickAsk('推荐当地必吃美食')">推荐美食</span>
            <span class="ai-quick-chip" @click="quickAsk('这几天大概需要多少预算')">估算预算</span>
          </div>
          <div class="ai-input-bar">
            <input v-model="aiInput" placeholder="任何旅游相关的问题都可以问我哦" @keydown.enter="aiAsk" />
            <VoiceInputButton :disabled="planning" @interim="onVoiceInterim" @result="onVoiceResult" />
            <button class="ai-send" @click="planning ? stopAi() : aiAsk()">{{ planning ? '⏸' : '发送' }}</button>
          </div>
        </div>

        <button v-if="aiCollapsed" class="ai-open-hint" @click="aiCollapsed = false">点击展开云小游</button>
      </div>
      <div v-if="leftOpen && midOpen" class="v-resizer" @mousedown="startResize('left', $event)"></div>

      <div v-if="midOpen" class="gen-mid" :style="{ width: midW + 'px' }">
        <div class="trip-tabs">
          <span class="tab active">行程详情</span>
          <button class="panel-close" title="关闭面板" @click="togglePanel('mid')">×</button>
        </div>
        <div class="day-pills">
          <span class="pill" :class="{ active: activeDay === 0 }" @click="activeDay = 0">总览</span>
          <span class="pill" v-for="d in dayCards.length" :key="d" :class="{ active: activeDay === d }" @click="activeDay = d">{{ dayLabel(d) }}</span>
          <span class="pill muted">待安排</span>
        </div>

        <!-- 目的地天气提醒（高德天气 API） -->
        <div v-if="weather && weather.forecasts?.length" class="weather-bar">
          <span class="w-city">{{ weatherIcon(weather.forecasts[0].dayWeather) }} {{ weather.city }}</span>
          <span v-for="(f, i) in weather.forecasts.slice(0, 3)" :key="i" class="w-item">
            <b>{{ i === 0 ? '今天' : i === 1 ? '明天' : '后天' }}</b>
            {{ weatherIcon(f.dayWeather) }} {{ f.dayWeather }} {{ f.nightTemp }}~{{ f.dayTemp }}℃
          </span>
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
                <span v-if="sectionTitle(i + 1) || card.title" class="day-card-sub">{{ sectionTitle(i + 1) || card.title }}</span>
              </div>
              <div class="day-card-body">{{ sectionSummary(i + 1) || card.summary || '暂无内容' }}</div>
              <div v-if="(mapPoints[i + 1] || []).length" class="day-card-tags">
                <span v-for="(name, j) in mapPoints[i + 1]" :key="j" class="day-tag">{{ name }}</span>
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
            <div class="day-detail-head">
              {{ dayLabel(activeDay) }}
              <span v-if="currentDaySection?.title" class="day-detail-sub">{{ currentDaySection.title }}</span>
            </div>
            <MarkdownView v-if="currentDaySection?.body" :text="currentDaySection.body" compact />
            <DayDetail v-else :day="currentDay" />
          </div>
        </div>
        <!-- 目的地酒店推荐（AI 已将住宿写入行程） -->
        <div v-if="hotels.length" class="hotel-block">
          <div class="hotel-head">🏨 目的地酒店推荐 <span class="hotel-sub">AI 已将住宿安排写入行程</span></div>
          <div v-for="h in hotels" :key="h.id" class="hotel-row">
            <div class="hotel-info">
              <span class="hotel-name">{{ h.name }}</span>
              <span class="hotel-meta">{{ h.city }} · 评分 {{ h.rating ?? '-' }} · ￥{{ h.price }}/晚</span>
            </div>
            <span class="hotel-score">性价比 {{ h.score ?? '-' }}</span>
          </div>
        </div>
        <div class="gen-actions">
          <button class="btn-secondary" @click="phase = 'config'">← 返回配置</button>
          <button class="btn-primary" @click="saveTrip" :disabled="saving">{{ saving ? '保存中...' : '保存为我的线路' }}</button>
        </div>
      </div>

      <div v-if="midOpen && rightOpen" class="v-resizer" @mousedown="startResize('mid', $event)"></div>

      <div v-if="rightOpen" class="gen-right">
        <button class="panel-close floating" title="关闭面板" @click="togglePanel('right')">×</button>
        <BaiduMap
          :markers="activeDay === 0 ? genMarkers : []"
          :show-polyline="activeDay === 0"
          :zoom="6"
          :route-places="routePlaces"
          :route-city="toPlaces[0] || ''"
          :connect="activeDay >= 1"
        />
      </div>
    </template>
    <!-- ========== 协作编辑态 ========== -->
    <TripCollab
      v-else-if="phase === 'collab' && activeTrip"
      :trip="activeTrip!"
      :user-name="userName"
      :is-admin="isAdmin"
      @back="backToConfig"
      @share="openShare(activeTrip)"
    />

    <el-dialog v-model="detailVisible" :title="`第${detailDay}天 · 行程介绍`" width="640px" class="day-dialog" append-to-body>
      <DayDetail :day="detailDayData" />
    </el-dialog>

    <ShareDialog v-model:visible="shareVisible" :trip="shareTrip" />
  </div>
</template>

<script setup lang="ts">
defineOptions({ name: 'TripView' })
import { ref, computed, onMounted, nextTick, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createTrip, myTrips, deleteTrip, joinTrip, addItem, type Trip } from '@/api/trip'
import { chatStream, abortChat } from '@/api/ai'
import { recommend as hotelRecommend, type Hotel } from '@/api/hotel'
import { getWeather, weatherIcon, type WeatherForecast } from '@/api/weather'
import BaiduMap, { type MapMarker, type PhotoMarker, type RoutePlace } from '@/components/trip/BaiduMap.vue'
import CulturePopup from '@/components/trip/CulturePopup.vue'
import ShareDialog from '@/components/trip/ShareDialog.vue'
import TripCollab from '@/components/trip/TripCollab.vue'
import MarkdownView from '@/components/common/MarkdownView.vue'
import VoiceInputButton from '@/components/common/VoiceInputButton.vue'
import DayDetail from '@/components/trip/DayDetail.vue'
import { parseItinerary, type Itinerary, type ItineraryDay } from '@/utils/markdown'
import { pageAttractions, type Attraction } from '@/api/attraction'
import { FULL_REGIONS } from '@/utils/regions-full'

const auth = useAuthStore()
/** 协作身份（响应式）：昵称为空回退账号名；切换账号/角色后自动更新，避免 keep-alive 缓存旧身份 */
const userName = computed(() => (auth.user ? auth.user.nickname || auth.user.username || '匿名用户' : '匿名用户'))
const isAdmin = computed(() => (auth.user?.roles || []).includes('ADMIN'))
const statusLabels: Record<string, string> = { planning: '规划中', ongoing: '进行中', finished: '已结束', cancelled: '已取消' }
function statusLabel(s: string) { return statusLabels[s] || s }

const phase = ref<'config' | 'result' | 'collab'>('config')
const route = useRoute()
const router = useRouter()

// ---- 三栏拖动宽度 / 面板开关（持久化） ----
const leftW = ref(Number(localStorage.getItem('trip2_leftW')) || 420)
const midW = ref(Number(localStorage.getItem('trip2_midW')) || 440)
const leftOpen = ref(localStorage.getItem('trip2_leftOpen') !== '0')
const midOpen = ref(localStorage.getItem('trip2_midOpen') !== '0')
const rightOpen = ref(localStorage.getItem('trip2_rightOpen') !== '0')

function startResize(which: 'left' | 'mid', e: MouseEvent) {
  e.preventDefault()
  const startX = e.clientX
  const base = which === 'left' ? leftW.value : midW.value
  const onMove = (ev: MouseEvent) => {
    const w = Math.min(760, Math.max(260, base + (ev.clientX - startX)))
    if (which === 'left') { leftW.value = w; localStorage.setItem('trip2_leftW', String(w)) }
    else { midW.value = w; localStorage.setItem('trip2_midW', String(w)) }
  }
  const onUp = () => {
    window.removeEventListener('mousemove', onMove)
    window.removeEventListener('mouseup', onUp)
    document.body.style.userSelect = ''
  }
  document.body.style.userSelect = 'none'
  window.addEventListener('mousemove', onMove)
  window.addEventListener('mouseup', onUp)
}

function togglePanel(p: 'left' | 'mid' | 'right') {
  if (p === 'left') { leftOpen.value = !leftOpen.value; localStorage.setItem('trip2_leftOpen', leftOpen.value ? '1' : '0') }
  else if (p === 'mid') { midOpen.value = !midOpen.value; localStorage.setItem('trip2_midOpen', midOpen.value ? '1' : '0') }
  else { rightOpen.value = !rightOpen.value; localStorage.setItem('trip2_rightOpen', rightOpen.value ? '1' : '0') }
}

// ---- 配置态 ----
const fromCities = ref<string[]>(['广州'])
const fromInput = ref('')
const toPlaces = ref<string[]>([])
const toInput = ref('')
const days = ref(3)
const startDate = ref('')
const preference = ref('')

/** 归一化行政区名：广州/广西/甘肃（去掉 省/市/自治区 等后缀） */
function normRegion(r: string): string {
  return String(r || '')
    .replace(/维吾尔|壮族|回族/g, '')
    .replace(/(特别行政区|自治区|省|市)$/, '')
    .trim()
}
/** 去重添加（自动归一化后缀），返回是否真的新增 */
function pushUnique(list: string[], raw: string): boolean {
  const v = normRegion(raw)
  if (!v) return false
  if (list.includes(v)) return false
  list.push(v)
  return true
}

function addFrom() {
  if (pickBest('from')) return
  if (pushUnique(fromCities.value, fromInput.value)) fromInput.value = ''
}
function addPlace() {
  if (pickBest('to')) return
  if (pushUnique(toPlaces.value, toInput.value)) toInput.value = ''
}
/** 把还没按回车确认的出发地/目的地并入列表，保证手动输入也能参与规划 */
function commitInputs() {
  if (fromInput.value.trim()) addFrom()
  if (toInput.value.trim()) addPlace()
}

// ---- 目的地/出发地 关键字下拉补齐（省份-市区 + 景点搜索） ----
interface Sugg { label: string; type: '省' | '市' | '景点'; sub?: string }
/** 省份-城市数据：全国静态数据集（覆盖全部省市，不依赖接口） */
const regionList = FULL_REGIONS
const fromSuggOpen = ref(false)
const toSuggOpen = ref(false)
const fromSuggs = ref<Sugg[]>([])
const toSuggs = ref<Sugg[]>([])

function regionSuggs(kw: string): Sugg[] {
  const k = kw.trim()
  if (!k) return []
  const out: Sugg[] = []
  for (const r of regionList) {
    const p = normRegion(r.province)
    if (p.includes(k)) out.push({ label: p, type: '省', sub: `${r.cities.length} 个城市` })
    for (const c of r.cities) {
      const cc = normRegion(c)
      if (cc.includes(k)) out.push({ label: cc, type: '市', sub: p })
    }
  }
  return out.slice(0, 6)
}

/** 省份/城市本地匹配 + 景点关键字搜索（后端 LIKE），合并为下拉候选 */
async function buildSuggs(kw: string): Promise<Sugg[]> {
  const base = regionSuggs(kw)
  if (!kw.trim() || base.length >= 8) return base
  try {
    const res = await pageAttractions({ page: 1, size: 8, keyword: kw.trim() })
    const ats: Sugg[] = (res.data?.records || []).map((a) => ({ label: a.name, type: '景点' as const, sub: normRegion(a.city) }))
    return [...base, ...ats].slice(0, 9)
  } catch {
    return base
  }
}

let suggTimer: ReturnType<typeof setTimeout> | undefined
watch([fromInput, toInput], () => {
  if (suggTimer) clearTimeout(suggTimer)
  suggTimer = setTimeout(async () => {
    fromSuggs.value = await buildSuggs(fromInput.value)
    toSuggs.value = await buildSuggs(toInput.value)
  }, 250)
})

async function refreshSuggs(which: 'from' | 'to') {
  const kw = which === 'from' ? fromInput.value : toInput.value
  const arr = await buildSuggs(kw)
  if (which === 'from') fromSuggs.value = arr
  else toSuggs.value = arr
}

/** 回车时优先选中“以关键字开头的省/市”候选，避免把半个词当目的地 */
function pickBest(which: 'from' | 'to'): boolean {
  const kw = (which === 'from' ? fromInput.value : toInput.value).trim()
  if (!kw) return false
  const arr = which === 'from' ? fromSuggs.value : toSuggs.value
  const hit = arr.find((s) => s.type !== '景点' && (s.label === kw || s.label.startsWith(kw)))
  if (!hit) return false
  pickSugg(hit, which)
  return true
}

function pickSugg(s: Sugg, which: 'from' | 'to') {
  // 景点 → 添加其所在城市；省/市 → 直接添加
  const target = s.type === '景点' ? (s.sub || s.label) : s.label
  if (which === 'from') {
    if (pushUnique(fromCities.value, target)) fromInput.value = ''
    fromSuggOpen.value = false
  } else {
    if (pushUnique(toPlaces.value, target)) {
      toInput.value = ''
      if (s.type === '景点' && s.sub) ElMessage.success(`已添加景点所在城市：${s.sub}`)
      else ElMessage.success(`已添加 ${target}`)
    }
    toSuggOpen.value = false
  }
}

function blurSugg(which: 'from' | 'to') {
  setTimeout(() => {
    if (which === 'from') fromSuggOpen.value = false
    else toSuggOpen.value = false
  }, 150)
}

const configMarkers = computed<MapMarker[]>(() => [
  ...fromCities.value.map((c, i) => ({ name: c, city: c, color: i === 0 ? '#f04134' : '#287DFA' })),
  ...toPlaces.value.map((c) => ({ name: c, city: c, color: '#287DFA' })),
])

/** 配置态地图上可点选的城市名单（来自景区库省-市数据，排除已选出发地/目的地） */
const pickCityList = computed<string[]>(() => {
  const used = new Set([...fromCities.value, ...toPlaces.value])
  const out: string[] = []
  for (const r of regionList) {
    for (const c of r.cities) {
      const cc = normRegion(c)
      if (cc && !used.has(cc) && !out.includes(cc)) out.push(cc)
    }
  }
  return out
})
function onCityPick(name: string) {
  if (pushUnique(toPlaces.value, name)) ElMessage.success(`已添加 ${name} 到目的地`)
  else ElMessage.info(`${name} 已在目的地列表中`)
}

// ---- 生成态 ----
interface AiMsg { role: 'user' | 'assistant'; content: string }
const aiMessages = ref<AiMsg[]>([])
const rawPlan = ref('')
const aiInput = ref('')
const planning = ref(false)
const aiCollapsed = ref(false)
const userInitial = computed(() => (userName.value || '我').slice(0, 1))
const activeDay = ref(0)
/** AI 原文解析后的结构化行程：开头叙述 + 按天条目 + 收尾汇总 */
const itinerary = ref<Itinerary>({ lead: [], days: [], tail: [] })
/** 展示用天数卡片（受用户填写的天数上限约束） */
const dayCards = computed(() => itinerary.value.days.slice(0, days.value))
/** 当前查看的那一天 */
const currentDay = computed(() => (activeDay.value > 0 ? dayCards.value[activeDay.value - 1] || null : null))
const msgBox = ref<HTMLElement>()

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

/** 天数字转中文标签：1→第一天 */
const CN_DAY = ['一', '二', '三', '四', '五', '六', '七', '八', '九', '十']
function dayLabel(d: number) {
  return d >= 1 && d <= 10 ? `第${CN_DAY[d - 1]}天` : `第${d}天`
}

async function aiPlan() {
  commitInputs()
  if (!toPlaces.value.length) { ElMessage.warning('请输入目的地'); return }
  phase.value = 'result'
  loadWeather()
  const prompt = `请为「${fromCities.value.join('、')} → ${toPlaces.value.join('、')}」设计一份 ${days.value} 天行程（偏好：${preference.value || '综合'}），严格只规划 ${days.value} 天，不要超过 ${days.value} 天。

【表达风格】轻松接地气、有画面感，像朋友当面分享；适度使用 emoji；不要干巴巴堆砌；关键处给「拍照机位」和「避坑」。

【输出结构（必须用 Markdown）】

## 一、整体行程总览
用短横线列表，每天一行（**不要树状符号 ├─ └─**）：
- 第1天｜主题（≤12字）
- 第2天｜主题（≤12字）
- ……

## 二、分日时间轴（每天用「第X天：主题」开头）
每一天都必须用 **Markdown 表格** 呈现时间轴，表头固定：
| 时间 | 安排 | 亮点 / 拍照 | 避坑 / 贴士 |
按时间顺序逐行填写（如 08:30–10:00）。每天表格下方再补一行：「🍜 必吃：具体菜品/小吃（店名、人均）」；最后再补一行「🏨 住宿：酒店名（参考价 xx 元/晚）」，住宿选在当天游玩的城市。

## 三、美食清单
按城市列出 3–6 道具体菜品 / 小吃，注明招牌与人均。

## 四、拍照 & 避坑合集
分条列出可执行的拍照机位与避坑技巧。

## 五、预算与出行贴士
用表格列出：门票 / 餐饮 / 交通 / 住宿 / 合计（元/人，给区间，注明"参考"）；再列出行贴士（预约、天气、穿衣、购票等）。

## 地图点
按天列出当天要去的地点（只写具体景点/街区/车站名，用中文逗号分隔，每天 3–5 个）：
第1天：地点A，地点B，地点C
第2天：…

【地理路线约束（最重要）】
- 行程按地理顺路编排：第1天安排抵达/近郊；中间各天在同一城市或地理顺路的城市游玩，同一天内的地点必须彼此相近，不要跨城折返；已经去过的地点不要在后续天重复出现；最后一天以返程城市（车站/机场附近）收尾，只安排返程前的轻松活动，不要把前面玩过的城市再排回来。
- 每天表格里的安排必须都在当天可达的同一区域内；跨城移动安排在当天上午并注明交通方式。

【务必精简】总篇幅尽量短：每天时间轴表格最多 4 行、每格不超过 20 字；美食 4–6 道；拍照与避坑各 3 条短句；预算用 5 行小表 + 2 条贴士；不要长篇大论。严格只规划 ${days.value} 天；每天以「第X天」开头；价格注明"参考"，不确定写"以官方为准"。`
  aiMessages.value = [{ role: 'user', content: `我想去${toPlaces.value.join('、')}旅行，从${fromCities.value.join('、')}出发。玩${days.value}天。请帮我设计出行的详细行程。` }]
  planning.value = true
  let fullText = ''
  await chatStream({ message: prompt }, {
    onChunk: (chunk) => {
      fullText += chunk
      rawPlan.value = fullText
      const last = aiMessages.value[aiMessages.value.length - 1]
      if (last && last.role === 'assistant') last.content = fullText
      else aiMessages.value.push({ role: 'assistant', content: fullText })
      itinerary.value = parseItinerary(fullText)
      nextTick(() => { if (msgBox.value) msgBox.value.scrollTop = msgBox.value.scrollHeight })
    },
    onDone: () => { planning.value = false; rawPlan.value = fullText; itinerary.value = parseItinerary(fullText); loadHotels() },
    onError: () => { planning.value = false; ElMessage.error('AI规划失败，请重试') }
  })
}

// ---- 目的地天气（高德天气 API） ----
const weather = ref<WeatherForecast | null>(null)
async function loadWeather() {
  if (!toPlaces.value.length) return
  try {
    const res = await getWeather(toPlaces.value[0])
    weather.value = res.data
  } catch { /* 高德未配置或城市未找到时静默降级 */ }
}

// ---- 目的地酒店推荐（AI 规划完成后展示，住宿已由 AI 写进行程） ----
const hotels = ref<Hotel[]>([])
async function loadHotels() {
  try {
    const res = await hotelRecommend({ city: toPlaces.value[0], limit: 4 })
    hotels.value = res.data || []
  } catch { hotels.value = [] }
}

/** 停止当前 AI 生成并复位状态 */
function stopAi() {
  abortChat()
  planning.value = false
}

/** 快捷提问：填入并直接发送 */
function quickAsk(q: string) {
  if (planning.value) return
  aiInput.value = q
  aiAsk()
}

/** 语音识别中间结果：实时回显到输入框 */
function onVoiceInterim(text: string) {
  aiInput.value = text
}

/** 语音识别最终结果：自动发送（与 AI 伴游语音提问一致） */
function onVoiceResult(text: string) {
  if (planning.value) return
  aiInput.value = text
  aiAsk()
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

// ---- 我的线路 / 协作 ----
const myTripList = ref<Trip[]>([])
const saving = ref(false)
const activeTrip = ref<Trip | null>(null)
const shareVisible = ref(false)
const shareTrip = ref<Trip | null>(null)

async function loadMyTrips() { const res = await myTrips(); myTripList.value = res.data || [] }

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
    const res = await joinTrip(trimmed)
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
  commitInputs()
  if (!toPlaces.value.length) { ElMessage.warning('请输入目的地'); return }
  try {
    await createTrip({ title: `${toPlaces.value.join('+')}${days.value}日线路`, city: toPlaces.value[0], startDate: startDate.value || undefined, planMarkdown: rawPlan.value || undefined })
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
      startDate: startDate.value || undefined,
      planMarkdown: rawPlan.value || undefined,
      description: dayCards.value.map((c, i) => `第${i + 1}天: ${c.summary}`).join('\n')
    })).data
    // 用「分日时间轴切片」的干净标题作为条目名（旧解析器的摘要会混入表格竖线/章节标题等脏数据）
    const sections = daySections.value
    const GARBAGE = /时间轴|美食清单|避坑|拍照|预算|地图点|整体行程/
    for (let i = 0; i < dayCards.value.length; i++) {
      const n = i + 1
      const sec = sections[n]
      let name = (sec?.title || dayCards.value[i]?.title || '')
        .replace(/^[|｜\s]+/, '')
        .replace(/^[一二三四五六七八九十]+、/, '')
        .trim()
      if (!name || name.length > 30 || GARBAGE.test(name)) name = `第${n}天安排`
      await addItem(trip.id, {
        name,
        city: toPlaces.value[0],
        day: n,
        orderSeq: i,
        category: 'attraction',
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
  planning.value = false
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

const CN_NUM: Record<string, number> = { 一: 1, 二: 2, 三: 3, 四: 4, 五: 5, 六: 6, 七: 7, 八: 8, 九: 9, 十: 10 }
function toDayNum(t: string): number {
  if (/^\d+$/.test(t)) return Number(t)
  return CN_NUM[t] || 0
}

/** 解析 AI 输出的「## 地图点」清单 → { 天序号: [地点...] } */
function parseMapPoints(text: string): Record<number, string[]> {
  const out: Record<number, string[]> = {}
  if (!text) return out
  const i = text.indexOf('地图点')
  const seg = i >= 0 ? text.slice(i) : text
  const re = /第\s*([0-9一二三四五六七八九十]+)\s*天\s*[：:]\s*([^\n]+)/g
  let m: RegExpExecArray | null
  while ((m = re.exec(seg)) !== null) {
    const n = toDayNum(m[1])
    if (!n) continue
    const names = m[2]
      .split(/[，,、→>|/·+]/)
      .map((s) => s.replace(/^[\s\-*•·|]+/, '').replace(/[\s。.!！]+$/, '').trim())
      .filter((s) => s.length >= 2 && s.length <= 20 && !/(上午|下午|中午|傍晚|晚上|高铁|入住|午餐|晚餐|景点|交通|费用|提示|巴士|地铁|参考|人均|预算|拍照|避坑)/.test(s))
    const uniq = Array.from(new Set(names)).slice(0, 6)
    if (uniq.length) out[n] = uniq
  }
  return out
}

const mapPoints = computed(() => parseMapPoints(rawPlan.value))

/** 从某天解析出的地点名（剔除时间/费用等噪声） */
function extractPlaces(day: ItineraryDay | null): string[] {
  if (!day) return []
  const names: string[] = []
  const push = (s: string) => {
    const t = s
      .replace(/[（(].*?[)）]/g, '')
      .replace(/^[\s\-*•·|]+/, '')
      .replace(/^[0-9０-９]{1,2}\s*[:：]\s*[0-9０-９]{0,2}(\s*[–—~-]\s*[0-9０-９]{1,2}\s*[:：]?[0-9０-９]{0,2})?\s*/, '')
      .replace(/^[\s：:、·|]+/, '')
      .trim()
    if (t.length < 2 || t.length > 14) return
    if (/[0-9０-９]|元|小时|分钟|建议|门票|免费|参考|约|入住|午餐|晚餐|早餐|住宿|交通|打车|地铁|高铁|公交|索道|返程|出发|步行|游玩|上午|下午|中午|傍晚|晚上|景点|当日|合计|预算|人均|拍照|避坑|亮点|贴士/.test(t)) return
    if (!names.includes(t)) names.push(t)
  }
  const re = /[—→⇒~～、，,；;|/·+│├└┌┐┘┬┴┼─]/
  for (const it of day.items) (it.text || '').split(re).forEach(push)
  for (const n of day.notes) n.split(re).forEach(push)
  return names.slice(0, 6)
}

/** 当前选中“第N天”时，地图要聚焦并连线的地方 */
const routePlaces = computed<RoutePlace[]>(() => {
  if (activeDay.value <= 0) return []
  const planned = mapPoints.value[activeDay.value]
  const origin = fromCities.value[0]
  const names = planned && planned.length
    ? [...planned]
    : extractPlaces(dayCards.value[activeDay.value - 1] || null)
  // 第一天：从「现在位置（出发城市）」出发连到长沙；其余天不连线
  if (activeDay.value === 1 && origin && !names.some((n) => n.includes(origin) || origin.includes(n))) {
    names.unshift(origin)
  }
  return names.map((n) => {
    const city = /广州/.test(n) ? '广州' : (toPlaces.value[0] || '')
    const hit = Object.values(attractionMap.value).find(
      (a) => a.name && (a.name.includes(n) || n.includes(a.name.replace(/(风景名胜区|旅游景区|旅游区|景区)$/, '')))
    )
    if (hit && hit.longitude != null && hit.latitude != null) {
      return { name: n, lng: hit.longitude, lat: hit.latitude, city }
    }
    return { name: n, city }
  })
})

// ---- 分日时间轴切片（让“第一天/第二天”页签直接展示当天的表格 + 必吃） ----
interface DaySection { title: string; body: string }

/** 从 AI 原文的「分日时间轴」中切出每一天的 Markdown 片段（标题 + 表格 + 必吃） */
function parseDaySections(text: string): Record<number, DaySection> {
  const out: Record<number, DaySection> = {}
  if (!text) return out
  let start = text.search(/分日时间轴|每日行程|行程时间轴/)
  if (start < 0) start = 0
  let region = text.slice(start)
  // 到「三、美食 / 拍照 / 预算 / 地图点」之前截止，避免把后面小节里的“第X天”行算进来
  const endM = region.search(/\n\s*#{0,6}\s*(三|3)\s*[、.]|美食清单|拍照\s*&?\s*避坑|预算与|地图点/)
  if (endM > 0) region = region.slice(0, endM)

  const re = /第\s*([0-9一二三四五六七八九十]{1,3})\s*[天日]/g
  const marks: { idx: number; num: number }[] = []
  let m: RegExpExecArray | null
  while ((m = re.exec(region)) !== null) {
    marks.push({ idx: m.index, num: toDayNum(m[1]) })
  }
  for (let i = 0; i < marks.length; i++) {
    const num = marks[i].num || i + 1
    const seg = region.slice(marks[i].idx, i + 1 < marks.length ? marks[i + 1].idx : region.length).trim()
    const lines = seg.split(/\r?\n/)
    const firstPlain = (lines[0] || '').replace(/^#{1,6}\s*/, '').replace(/\*\*/g, '').trim()
    const tm = firstPlain.match(/^第\s*[0-9一二三四五六七八九十]{1,3}\s*[天日]\s*[：:、.·\-—|｜]?\s*(.*)$/)
    const title = (tm ? tm[1] : '').replace(/^[|｜\s]+/, '').trim()
    const body = lines.slice(1).join('\n').trim()
    if (body) out[num] = { title, body }
  }
  return out
}

const daySections = computed<Record<number, DaySection>>(() => parseDaySections(rawPlan.value))
const currentDaySection = computed<DaySection | null>(() => daySections.value[activeDay.value] || null)
function sectionTitle(n: number): string { return daySections.value[n]?.title || '' }
/** 取该天表格第一行“安排”列作为卡片摘要 */
function sectionSummary(n: number): string {
  const body = daySections.value[n]?.body || ''
  for (const ln of body.split(/\r?\n/)) {
    const t = ln.trim()
    if (!t.startsWith('|')) continue
    const cells = t.split('|').map((s) => s.trim()).filter(Boolean)
    if (cells.length < 2 || cells.every((c) => /^[-: ]*$/.test(c))) continue
    if (/^时间$/.test(cells[0])) continue
    if (cells[1]) return cells[1]
  }
  const eat = body.match(/必吃[：:]\s*([^\n]+)/)
  return eat ? eat[1] : ''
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
  // 优先取景点所属城市/省份（归一化为 广州/广西/甘肃 这类短名），其次景点名
  const a = attractionMap.value[p.name]
  const place = normRegion(p.city || a?.city || '') || normRegion(p.name)
  if (!place) {
    ElMessage.warning('未能识别该地点所属城市')
    return
  }
  if (toPlaces.value.includes(place)) {
    ElMessage.info(`${place} 已在目的地列表中`)
    cultureVisible.value = false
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
.config-left { width: 50%; background: linear-gradient(180deg, var(--wenlv-soft-bg), var(--wenlv-bg)); padding: 30px; overflow-y: auto; }
.config-right { width: 50%; position: relative; }
.ai-title { font-size: 24px; font-weight: 700; color: var(--wenlv-text); margin: 0 0 24px; }
.config-card { background: var(--wenlv-card-bg); border-radius: 16px; padding: 24px; box-shadow: 0 2px 12px rgba(0,0,0,0.08); }
.form-row { margin-bottom: 16px; }
.form-label { display: block; font-size: 13px; color: var(--wenlv-muted); margin-bottom: 8px; }
.form-row-double { display: flex; gap: 16px; margin-bottom: 16px; }
.form-cell { flex: 1; }
.tag-list { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; min-height: 40px; background: var(--wenlv-soft-bg); border-radius: 8px; padding: 6px 10px; }
.tag { background: var(--wenlv-primary-soft); color: var(--wenlv-primary); border-radius: 4px; padding: 3px 8px; font-size: 13px; display: inline-flex; align-items: center; gap: 4px; }
.tag-x { cursor: pointer; color: var(--wenlv-muted); font-size: 14px; }
.tag-x:hover { color: #f56c6c; }
.tag-input { border: none; background: transparent; outline: none; font-size: 13px; min-width: 80px; flex: 1; }

/* 关键字下拉补齐 */
.tag-input-wrap { position: relative; flex: 1; min-width: 90px; display: flex; align-items: center; }
.sugg-pop {
  position: absolute; top: calc(100% + 6px); left: 0; z-index: 40;
  min-width: 230px; max-height: 264px; overflow-y: auto;
  background: var(--wenlv-card-bg); border: 1px solid var(--wenlv-border); border-radius: 10px;
  box-shadow: 0 8px 24px rgba(31, 35, 41, 0.14); padding: 6px;
}
.sugg-item { display: flex; align-items: center; gap: 8px; padding: 7px 9px; border-radius: 7px; cursor: pointer; font-size: 13px; color: var(--wenlv-text); }
.sugg-item:hover { background: var(--wenlv-primary-soft); }
.sugg-name { flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.sugg-type { flex-shrink: 0; font-size: 11px; color: var(--wenlv-primary); background: var(--wenlv-primary-soft); border-radius: 4px; padding: 1px 6px; }
.sugg-sub { flex-shrink: 0; font-size: 11px; color: var(--wenlv-muted); max-width: 130px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.days-box { display: flex; align-items: center; background: var(--wenlv-soft-bg); border-radius: 8px; padding: 6px 10px; min-height: 40px; }
.days-input { border: none; background: transparent; outline: none; width: 50px; font-size: 15px; text-align: center; }
.days-unit { color: var(--wenlv-muted); }
.form-actions { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; }
.pref-select { height: 40px; border: 1px solid var(--wenlv-border); border-radius: 8px; padding: 0 12px; background: var(--wenlv-card-bg); color: var(--wenlv-muted); outline: none; }
.btn-secondary { height: 40px; border: 1px solid var(--wenlv-primary); border-radius: 8px; padding: 0 18px; background: var(--wenlv-card-bg); color: var(--wenlv-primary); cursor: pointer; font-size: 14px; }
.btn-secondary:hover { background: var(--wenlv-primary-soft); }
.btn-primary { height: 40px; border: none; border-radius: 8px; padding: 0 20px; background: linear-gradient(135deg, #7b5cf6, #5240e8); color: #fff; cursor: pointer; font-size: 14px; }
.btn-primary:hover { opacity: 0.92; }
.btn-primary:disabled { opacity: 0.6; cursor: not-allowed; }
.my-routes-head { display: flex; align-items: center; justify-content: space-between; margin: 40px 0 16px; }
.my-routes-title { font-size: 18px; font-weight: 600; color: var(--wenlv-text); margin: 0; }
.join-btn { height: 32px; border: 1px solid var(--wenlv-primary); background: var(--wenlv-card-bg); color: var(--wenlv-primary); border-radius: 8px; padding: 0 12px; font-size: 13px; cursor: pointer; }
.join-btn:hover { background: var(--wenlv-primary-soft); }
.my-routes { display: flex; flex-direction: column; gap: 8px; }
.route-item { display: flex; align-items: center; justify-content: space-between; background: var(--wenlv-card-bg); border-radius: 8px; padding: 12px 16px; cursor: pointer; box-shadow: 0 1px 4px rgba(0,0,0,0.04); }
.route-item:hover { background: var(--wenlv-primary-soft); }
.route-info { flex: 1; }
.route-name { font-weight: 500; color: var(--wenlv-text); }
.route-meta { font-size: 12px; color: var(--wenlv-muted); margin-top: 2px; }
.route-actions { display: flex; align-items: center; gap: 10px; }
.route-share { border: none; background: transparent; color: var(--wenlv-primary); cursor: pointer; font-size: 12px; }
.route-share:hover { text-decoration: underline; }
.route-del { border: none; background: transparent; color: #f56c6c; cursor: pointer; font-size: 12px; }
.empty-routes { text-align: center; padding: 40px 0; color: var(--wenlv-muted); }
.empty-illu { font-size: 48px; margin-bottom: 12px; }
.empty-title { font-weight: 600; color: var(--wenlv-text); }
.empty-sub { font-size: 13px; margin-top: 4px; }

/* ---- 生成态 ---- */
.trip-page.result { display: flex; height: calc(100vh - 112px); position: relative; }
.gen-left { width: 445px; border-right: 1px solid var(--wenlv-border); display: flex; flex-direction: column; background: var(--wenlv-card-bg); }
.gen-mid { width: 440px; border-right: 1px solid var(--wenlv-border); display: flex; flex-direction: column; background: var(--wenlv-card-bg); }
.gen-right { flex: 1; position: relative; }
.gen-left, .gen-mid { flex: 0 0 auto; }
.v-resizer { flex: 0 0 6px; width: 6px; cursor: col-resize; position: relative; background: var(--wenlv-soft-bg); }
.v-resizer::before { content: ''; position: absolute; top: 0; bottom: 0; left: 2px; width: 2px; background: var(--wenlv-border); transition: background 0.15s; }
.v-resizer:hover::before { background: var(--wenlv-primary); }
.panel-close { border: none; background: transparent; color: var(--wenlv-muted); font-size: 18px; cursor: pointer; line-height: 1; padding: 2px 6px; }
.panel-close:hover { color: #f56c6c; }
.panel-head-actions { display: flex; align-items: center; gap: 6px; }
.panel-close.floating { position: absolute; top: 6px; right: 8px; z-index: 10; background: var(--wenlv-card-bg); border-radius: 6px; }
.panel-toggles { position: absolute; top: 8px; right: 8px; z-index: 30; display: flex; gap: 6px; }
.panel-toggles button { border: 1px solid var(--wenlv-border); background: var(--wenlv-card-bg); border-radius: 6px; font-size: 12px; color: var(--wenlv-muted); padding: 4px 10px; cursor: pointer; box-shadow: 0 1px 4px rgba(0, 0, 0, 0.08); }
.panel-toggles button.off { color: #c0c4cc; text-decoration: line-through; }
.ai-panel-head { display: flex; align-items: center; justify-content: space-between; padding: 12px 16px; border-bottom: 1px solid #f0f0f0; }
.ai-head-left { display: flex; align-items: center; gap: 10px; }
.ai-head-title { font-weight: 600; color: var(--wenlv-text); font-size: 14px; }
.ai-head-sub { display: flex; align-items: center; gap: 6px; font-size: 12px; color: var(--wenlv-muted); margin-top: 2px; }
.ai-head-sub .dot { width: 6px; height: 6px; border-radius: 50%; background: #c9cdd4; }
.ai-head-sub .dot.on { background: #52c41a; }
.ai-toggle { border: 1px solid var(--wenlv-border); background: var(--wenlv-card-bg); border-radius: 6px; color: var(--wenlv-muted); font-size: 12px; padding: 4px 10px; cursor: pointer; }
.ai-toggle:hover { border-color: var(--wenlv-primary); color: var(--wenlv-primary); }
.ai-body { flex: 1; display: flex; flex-direction: column; min-height: 0; }
.ai-messages { flex: 1; overflow-y: auto; padding: 16px; background: var(--wenlv-soft-bg); display: flex; flex-direction: column; gap: 14px; }
.ai-msg { display: flex; gap: 10px; align-items: flex-start; }
.ai-msg.user { flex-direction: row-reverse; }
.ai-avatar { width: 30px; height: 30px; border-radius: 8px; font-size: 12px; font-weight: 600; display: flex; align-items: center; justify-content: center; flex-shrink: 0; object-fit: cover; overflow: hidden; }
.ai-avatar-bot { background: linear-gradient(135deg, #7b5cf6, var(--wenlv-primary-dark)); color: #fff; }
.ai-avatar-me { background: var(--wenlv-primary-soft); color: var(--wenlv-primary); }
.ai-msg-body { display: flex; flex-direction: column; max-width: 78%; min-width: 0; }
.ai-msg.user .ai-msg-body { align-items: flex-end; }
.ai-msg-name { font-size: 11px; color: var(--wenlv-muted); margin-bottom: 4px; }
.ai-bubble { border-radius: 12px; padding: 10px 14px; font-size: 13px; line-height: 1.65; word-break: break-word; border: 1px solid transparent; }
.ai-msg.assistant .ai-bubble { background: var(--wenlv-card-bg); color: var(--wenlv-text); border-color: var(--wenlv-border-weak); border-top-left-radius: 4px; }
.ai-msg.user .ai-bubble { background: var(--wenlv-primary); color: #fff; white-space: pre-wrap; border-top-right-radius: 4px; }
.ai-bubble.loading { display: flex; align-items: center; gap: 5px; }
.ai-bubble.loading span { width: 7px; height: 7px; border-radius: 50%; background: #7b5cf6; animation: blink 1.2s infinite both; }
.ai-bubble.loading span:nth-child(2) { animation-delay: 0.2s; }
.ai-bubble.loading span:nth-child(3) { animation-delay: 0.4s; }
@keyframes blink { 0%, 80%, 100% { opacity: 0.2; transform: scale(0.8); } 40% { opacity: 1; transform: scale(1); } }
.ai-quick { display: flex; gap: 8px; padding: 8px 12px 0; flex-wrap: wrap; }
.ai-quick-chip { font-size: 12px; color: var(--wenlv-primary); background: var(--wenlv-primary-soft); border: 1px solid var(--wenlv-border); border-radius: 12px; padding: 4px 10px; cursor: pointer; }
.ai-quick-chip:hover { background: var(--wenlv-primary-soft); }
.ai-input-bar { display: flex; gap: 8px; padding: 12px; border-top: 1px solid var(--wenlv-border-weak); background: var(--wenlv-card-bg); }
.ai-input-bar input { flex: 1; height: 38px; border: 1px solid var(--wenlv-border); border-radius: 8px; padding: 0 12px; outline: none; }
.ai-send { width: 56px; height: 38px; border: none; border-radius: 8px; background: var(--wenlv-primary); color: #fff; cursor: pointer; }
.ai-send:disabled { opacity: 0.5; }
.ai-open-hint { margin: 12px; height: 40px; border: 1px dashed var(--wenlv-primary); background: var(--wenlv-primary-soft); color: var(--wenlv-primary); border-radius: 8px; cursor: pointer; font-size: 13px; }
.trip-tabs { display: flex; gap: 24px; padding: 12px 16px; border-bottom: 1px solid #f0f0f0; justify-content: space-between; align-items: center; }
.tab { color: var(--wenlv-muted); cursor: pointer; font-size: 14px; }
.tab.active { color: var(--wenlv-text); font-weight: 600; border-bottom: 2px solid var(--wenlv-primary); padding-bottom: 8px; }
.day-pills { display: flex; gap: 8px; padding: 12px 16px; overflow-x: auto; }

/* ---- 天气提醒条 ---- */
.weather-bar { display: flex; align-items: center; gap: 14px; margin: 0 16px 4px; padding: 8px 14px; background: var(--wenlv-primary-soft); border: 1px solid var(--wenlv-border); border-radius: 10px; font-size: 12.5px; color: var(--wenlv-muted); flex-wrap: wrap; }
.weather-bar .w-city { font-weight: 600; color: var(--wenlv-text); }
.weather-bar .w-item b { color: var(--wenlv-primary); margin-right: 4px; }

/* ---- 酒店推荐 ---- */
.hotel-block { margin: 4px 16px 8px; background: var(--wenlv-card-bg); border: 1px solid var(--wenlv-border-weak); border-radius: 10px; padding: 12px 14px; }
.hotel-head { font-size: 13px; font-weight: 600; color: var(--wenlv-text); margin-bottom: 8px; }
.hotel-sub { font-size: 11px; font-weight: 400; color: var(--wenlv-muted); margin-left: 6px; }
.hotel-row { display: flex; align-items: center; justify-content: space-between; padding: 7px 0; border-top: 1px dashed #f0f2f6; }
.hotel-row:first-of-type { border-top: none; }
.hotel-info { display: flex; flex-direction: column; min-width: 0; }
.hotel-name { font-size: 13px; color: var(--wenlv-text); font-weight: 500; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.hotel-meta { font-size: 11.5px; color: var(--wenlv-muted); margin-top: 2px; }
.hotel-score { font-size: 12px; color: #fa8c16; font-weight: 600; flex-shrink: 0; margin-left: 10px; }
.pill { background: var(--wenlv-soft-bg); color: var(--wenlv-muted); border-radius: 16px; padding: 6px 14px; font-size: 13px; cursor: pointer; white-space: nowrap; }
.pill.active { background: var(--wenlv-primary); color: #fff; }
.pill.muted { color: #c0c4cc; }
.day-cards { flex: 1; overflow-y: auto; padding: 16px; }
.day-card { border-left: 4px solid var(--wenlv-primary); background: var(--wenlv-card-bg); border-radius: 8px; padding: 14px 16px; margin-bottom: 16px; box-shadow: 0 1px 4px rgba(0,0,0,0.04); }
.day-card-head { display: flex; align-items: baseline; gap: 8px; flex-wrap: wrap; margin-bottom: 6px; }
.day-card-title { font-weight: 600; color: var(--wenlv-text); flex-shrink: 0; }
.day-card-sub { font-size: 12.5px; color: var(--wenlv-primary); font-weight: 500; }
.day-card-body { font-size: 13px; color: var(--wenlv-muted); line-height: 1.6; }
.day-card-tags { display: flex; flex-wrap: wrap; gap: 6px; margin-top: 8px; }
.day-tag { font-size: 11px; color: var(--wenlv-muted); background: var(--wenlv-soft-bg); border-radius: 4px; padding: 2px 7px; }
.day-detail { border-left: 4px solid var(--wenlv-primary); background: var(--wenlv-card-bg); border-radius: 8px; padding: 16px; }
.day-detail-head { font-weight: 600; color: var(--wenlv-text); margin-bottom: 10px; }
.day-detail-sub { margin-left: 8px; font-size: 12.5px; font-weight: 500; color: var(--wenlv-primary); }

/* ---- 总览简介 / 费用汇总 ---- */
.trip-overview { background: var(--wenlv-soft-bg); border-radius: 8px; padding: 12px 16px; margin-bottom: 16px; }
.trip-overview.tail { background: var(--wenlv-soft-bg); margin-top: 4px; margin-bottom: 0; }
.ov-head { font-size: 12px; font-weight: 600; color: var(--wenlv-muted); letter-spacing: 0.5px; margin-bottom: 6px; }
.ov-text { margin: 0 0 6px; font-size: 13px; line-height: 1.65; color: var(--wenlv-muted); }
.ov-text:last-child { margin-bottom: 0; }
.cards-skeleton { display: flex; flex-direction: column; gap: 16px; }
.skeleton-card { height: 80px; background: var(--wenlv-soft-bg); border-radius: 8px; animation: sk 1.4s infinite; }
@keyframes sk { 0% { background-position: 0 0; } 100% { background-position: 200px 0; } }
.gen-actions { display: flex; gap: 12px; padding: 12px 16px; border-top: 1px solid var(--wenlv-border-weak); }
.gen-actions .btn-secondary, .gen-actions .btn-primary { flex: 1; }

/* ---- 天数介绍弹窗 ---- */
.day-card { cursor: pointer; transition: transform 0.15s, box-shadow 0.15s; }
.day-card:hover { transform: translateY(-2px); box-shadow: 0 4px 12px rgba(0,0,0,0.1); }
.day-dialog :deep(.el-dialog__body) { padding: 16px 24px; max-height: 66vh; overflow-y: auto; }
</style>
