<template>
  <div class="collab-page" v-loading="loading">
    <!-- 顶部栏 -->
    <div class="collab-head">
      <div class="head-left">
        <button class="back-btn" @click="emit('back')">← 返回</button>
        <div class="head-title-wrap">
          <h2 class="head-title">{{ trip.title }}</h2>
          <span class="head-sub">{{ trip.city || '未定目的地' }} · {{ members.length }} 位成员 · <span class="role-badge">{{ isAdmin ? '管理员' : '普通用户' }}</span> · <span class="live" :class="{ off: !wsConnected }"><span class="live-dot"></span>{{ wsConnected ? '实时' : '同步中' }}</span></span>
        </div>
      </div>
      <div class="head-right">
        <el-button @click="reload">刷新</el-button>
        <el-button v-if="activeTab === 'collab'" type="primary" :loading="replanning" @click="replanTrip">✦ AI 重新规划</el-button>
        <el-button v-if="activeTab === 'collab'" type="success" plain @click="activeTab = 'plan'">📋 规划成果</el-button>
        <el-button v-else @click="activeTab = 'collab'">← 返回协作</el-button>
        <el-button @click="emit('share')">🔗 分享邀请好友</el-button>
      </div>
    </div>

    <!-- AI 重规划进行中的全局状态条（覆盖整页可见） -->
    <div v-if="activeTab === 'collab' && replanning" class="replan-status-bar">
      <span class="rs-spinner"></span>
      AI 正在按最新候选安排重新编排行程，完成后「规划成果」会自动更新，无需手动刷新…
    </div>

    <!-- 协作主页：协商内容（行程安排编辑 / 成员 / 共识 / 讨论）+ 底部可折叠的规划成果 -->
    <div v-if="activeTab === 'collab'" class="collab-grid">
      <!-- 左：行程项目 -->
      <div class="col-items">
        <div class="col-card">
          <div class="col-title">🗺️ 行程安排（协作编辑）</div>

          <!-- 出发日期：提醒功能依赖；未设置时提示补填，首次补填自动生成出发提醒 -->
          <div class="date-row">
            <span class="date-label">🛫 出发日期</span>
            <input type="date" class="date-input" :value="trip.startDate || ''" @change="onStartDateChange" />
            <span v-if="!trip.startDate" class="date-hint">未设置 · 补填后自动生成出发提醒</span>
          </div>

          <!-- 添加项目 -->
          <div class="add-item-box">
            <div class="add-item-row">
              <div class="add-input-wrap">
                <input
                  v-model="newItem.name"
                  class="add-input"
                  placeholder="景点 / 安排名称"
                  @keydown.enter="onAddEnter"
                  @focus="nameSuggOpen = true"
                  @blur="blurNameSugg"
                />
                <div v-if="nameSuggOpen && nameSuggs.length" class="sugg-pop">
                  <div v-for="(s, i) in nameSuggs" :key="s.label + i" class="sugg-item" @mousedown.prevent="pickNameSugg(s)">
                    <span class="sugg-name">{{ s.label }}</span>
                    <span v-if="s.sub" class="sugg-sub">{{ s.sub }}</span>
                  </div>
                </div>
              </div>
              <el-cascader
                v-model="newItemCityPath"
                :options="cityCascadeOptions"
                :props="{ checkStrictly: true }"
                placeholder="城市（选填）"
                clearable
                filterable
                style="width: 160px"
                @change="onNewItemCityChange"
              />
            </div>
            <div class="add-actions">
              <button class="add-btn" :disabled="adding || !newItem.name.trim()" @click="doAddItem">
                {{ adding ? '添加中...' : '＋ 添加候选安排' }}
              </button>
              <button class="map-pick-btn" @click="openMapPicker">🗺️ 从地图选景点</button>
            </div>
          </div>

          <!-- 候选安排（扁平清单，不按天分组：天数归属由 AI 重规划时统一排版） -->
          <div v-if="!flatItems.length" class="empty-hint">还没有候选安排，添加第一个吧~ 协商满意后由 AI 统一排版成行程</div>
          <div v-for="(item, idx) in flatItems" :key="item.id" class="item-row">
            <div class="item-main">
              <div class="item-name">{{ idx + 1 }}. {{ item.name }}</div>
              <div class="item-meta">
                <span v-if="item.city">{{ item.city }}</span>
                <span v-if="item.proposedBy" class="proposer">由 {{ item.proposedBy }} 提议</span>
                <span class="cat-tag" v-if="item.category && item.category !== 'attraction'">{{ item.category }}</span>
              </div>
            </div>
            <div class="item-vote">
              <button class="vote-btn up" :class="{ active: votedUp(item.id) }" @click="doVote(item.id, 'up')">
                👍 {{ stat(item.id).up }}
              </button>
              <button class="vote-btn down" :class="{ active: votedDown(item.id) }" @click="doVote(item.id, 'down')">
                👎 {{ stat(item.id).down }}
              </button>
              <button class="del-btn" title="删除" @click="doDeleteItem(item.id)">✕</button>
            </div>
          </div>
        </div>
      </div>

      <!-- 右：成员 + 共识 + 聊天 -->
      <div class="col-side">
        <!-- 成员 -->
        <div class="col-card">
          <div class="col-title">👥 成员</div>
          <div class="member-list">
            <span v-for="m in members" :key="m.userName" class="member-chip" :class="{ me: m.userName === userName, creator: m.role === 'creator' }">
              {{ m.userName }}<span v-if="m.userName === userName" class="role-badge">{{ isAdmin ? '管理员' : '普通用户' }}</span><span v-if="m.role === 'creator'" class="crown">👑</span>
            </span>
          </div>
        </div>

        <!-- 共识推荐 -->
        <div class="col-card">
          <div class="col-title">⭐ 全员共识</div>
          <div v-if="!consensus.length" class="empty-hint small">暂无全员赞同的安排</div>
          <div v-for="c in consensus" :key="c.id" class="consensus-item">
            第{{ c.day }}天 · {{ c.name }}
          </div>
        </div>

        <!-- 聊天：群聊 / 问 AI -->
        <div class="col-card chat-card">
          <div class="chat-head">
            <div class="col-title chat-title">💬 {{ chatMode === 'ai' ? '云小游' : '协作讨论' }}</div>
            <div class="chat-mode">
              <button :class="{ active: chatMode === 'group' }" @click="chatMode = 'group'">群聊</button>
              <button :class="{ active: chatMode === 'ai' }" @click="chatMode = 'ai'">问 AI</button>
            </div>
          </div>

          <!-- 群聊 -->
          <template v-if="chatMode === 'group'">
            <div class="chat-list" ref="chatBox">
              <div v-if="!chatList.length" class="empty-hint small">还没有讨论，说点什么吧~</div>
              <div v-for="c in chatList" :key="c.id" class="chat-msg" :class="{ me: c.userName === userName }">
                <div class="chat-author">{{ c.userName }}<span v-if="c.userName === userName" class="me-tag">（我）</span></div>
                <div class="chat-bubble">{{ c.message }}</div>
              </div>
            </div>
            <div class="chat-input-bar">
              <input v-model="chatInput" class="chat-input" placeholder="输入消息..." @keydown.enter="onChatEnter" />
              <button class="chat-send" :disabled="!chatInput.trim()" @click="doSendChat">发送</button>
            </div>
          </template>

          <!-- 问 AI（同 AI 伴游，可自由对话） -->
          <template v-else>
            <div class="chat-list" ref="aiBox">
              <div v-if="!aiChat.length" class="empty-hint small">问我任何旅行问题，比如“长沙三天怎么玩”</div>
              <div v-for="(m, i) in aiChat" :key="i" class="chat-msg" :class="{ me: m.role === 'user', ai: m.role === 'assistant' }">
                <div class="chat-author">{{ m.role === 'user' ? userName : '云小游' }}</div>
                <div class="chat-bubble">
                  <MarkdownView v-if="m.role === 'assistant' && m.content" :text="m.content" />
                  <span v-else-if="m.role === 'assistant'" class="typing-dots"><span></span><span></span><span></span></span>
                  <template v-else>{{ m.content }}</template>
                </div>
              </div>
            </div>
            <div class="chat-input-bar">
              <input v-model="aiInput" class="chat-input" placeholder="问 AI 任何问题..." @keydown.enter="onAiEnter" :disabled="aiSending" />
              <VoiceInputButton :disabled="aiSending" @interim="onVoiceInterim" @result="onVoiceResult" />
              <button class="chat-send" :disabled="aiSending || !aiInput.trim()" @click="doAiSend">{{ aiSending ? '…' : '发送' }}</button>
            </div>
          </template>
        </div>
      </div>
    </div>

    <!-- 协作主页底部：可折叠的规划成果条（AI 计划 / 行程地图 / 目的地实况 / 酒店推荐 / 天气，随最新候选自动更新） -->
    <div v-if="activeTab === 'collab'" class="plan-collapse">
      <button type="button" class="plan-collapse-head" @click="planExpanded = !planExpanded">
        <span class="pc-title">
          📋 规划成果
          <span class="pc-sub">AI 行程计划 · 行程地图 · 目的地实况 · 酒店推荐 · 天气（随最新候选自动更新）</span>
        </span>
        <span class="pc-right">
          <span class="plan-live-badge" :class="{ busy: replanning }">
            <span class="live-dot"></span>{{ replanning ? 'AI 规划中…' : '实时同步' }}
          </span>
          <span class="pc-chevron" :class="{ open: planExpanded }">▾</span>
        </span>
      </button>
      <div v-show="planExpanded" class="plan-collapse-body">
        <div class="plan-page-tip">协商好了就在这里看成果：AI 行程计划、行程地图、目的地实况会随最新候选安排自动更新；要手动重排请回协作页点「✦ AI 重新规划」。</div>

        <!-- AI 行程计划：黑字下拉条（与规划成果折叠条同风格），下拉展示具体规划 -->
        <div class="plan-collapse plan-sub">
          <button type="button" class="plan-collapse-head" @click="planDetailExpanded = !planDetailExpanded">
            <span class="pc-title">📋 AI 行程计划<span class="pc-sub">下拉查看总览与分日时间轴</span></span>
            <span class="pc-chevron" :class="{ open: planDetailExpanded }">▾</span>
          </button>
          <div v-show="planDetailExpanded" class="plan-collapse-body">
            <template v-if="planSections.length">
              <div v-for="sec in planSections" :key="sec.title" class="plan-section">
                <button type="button" class="plan-section-head" @click="toggleSection(sec.title)">
                  <span>{{ sec.title }}</span>
                  <span class="pc-chevron" :class="{ open: expandedSections[sec.title] }">▾</span>
                </button>
                <div v-show="expandedSections[sec.title]" class="plan-section-body">
                  <template v-if="sec.children.length">
                    <div v-for="child in sec.children" :key="sec.title + child.title" class="plan-subsection">
                      <button type="button" class="plan-subsection-head" @click="toggleChild(sec.title + child.title)">
                        <span>{{ child.title }}</span>
                        <span class="pc-chevron" :class="{ open: expandedChildren[sec.title + child.title] }">▾</span>
                      </button>
                      <div v-show="expandedChildren[sec.title + child.title]" class="plan-subsection-body">
                        <MarkdownView :text="child.body" compact />
                      </div>
                    </div>
                  </template>
                  <MarkdownView v-else :text="sec.body" compact />
                </div>
              </div>
            </template>
            <template v-else>
              <MarkdownView :text="trip.planMarkdown" compact />
            </template>
          </div>
        </div>

        <!-- 保存线路实况：行程地图 + 目的地人流/拥堵 -->
        <div class="collab-live">
        <div class="col-card">
          <div class="col-title map-title">
            🗺️ 行程地图
            <span class="map-pills">
              <span class="pill" :class="{ on: mapDay === 0 }" @click="mapDay = 0">总览</span>
              <span v-for="d in mapDays" :key="d" class="pill" :class="{ on: mapDay === d }" @click="mapDay = d">第{{ d }}天</span>
            </span>
          </div>
          <div class="live-map-wrap">
            <BaiduMap :route-places="tripRoutePlaces" :connect="true" :zoom="6" />
          </div>
        </div>
        <div class="col-card">
          <div class="col-title">
            🚦 目的地实况<span v-if="liveCity" class="live-city">（{{ liveCity }}）</span>
            <select v-if="cityAttractions.length" v-model="crowdId" class="crowd-select">
              <option v-for="a in cityAttractions" :key="a.id" :value="a.id">{{ a.name }}</option>
            </select>
          </div>
          <CrowdPanel v-if="crowdIdNum > 0" :attraction-id="crowdIdNum" />
          <div v-else class="empty-hint small">该城市暂无人流数据（覆盖已录入景区）</div>
        </div>
        <div class="col-card">
          <div class="col-title">🏨 酒店推荐（{{ trip.city || '目的地' }} · 携程可订）</div>
          <div v-loading="hotelLoading">
            <div v-for="h in hotelList" :key="h.id" class="hotel-mini" @click="bookHotel(h)">
              <div class="hm-name">{{ h.name }}</div>
              <div class="hm-meta">⭐{{ h.rating || '-' }} · ¥{{ h.price }}/晚 · {{ h.city }}</div>
              <span class="hm-book">携程预订 ↗</span>
            </div>
            <div v-if="!hotelList.length && !hotelLoading" class="empty-hint small">暂无推荐数据</div>
          </div>
        </div>
        <div class="col-card">
          <div class="col-title">🌤️ 实时天气 & 拥堵<span v-if="liveCity" class="live-city">（{{ liveCity }}）</span>
            <select v-if="cityAttractions.length" v-model="crowdId" class="crowd-select">
              <option v-for="a in cityAttractions" :key="a.id" :value="a.id">{{ a.name }}</option>
            </select>
          </div>
          <div class="weather-box">
            <div class="wx-main" v-if="cityFirst">
              <span class="wx-temp">{{ cityFirst.dayTemp }}/{{ cityFirst.nightTemp }}°C</span>
              <span class="wx-desc">{{ weatherIcon(cityFirst.dayWeather) }} {{ cityFirst.dayWeather }}转{{ cityFirst.nightWeather }}</span>
            </div>
            <div class="wx-main" v-else>
              <span class="wx-temp">--</span>
              <span class="wx-desc">暂无天气数据</span>
            </div>
            <div class="wx-crowd" v-if="weatherInfo?.capacity">
              当前 {{ weatherInfo.count }}/{{ weatherInfo.capacity }} 人 · 容量利用 {{ weatherInfo.utilization }}%
            </div>
            <div class="wx-crowd muted-line">目的地景区暂无人流实况（仅覆盖已录入景区）</div>
            <div class="wx-tip" v-if="cityWeather?.city">天气来源：{{ cityWeather.city }} · 高德天气（{{ cityWeather.reportTime }} 更新）</div>
            <div class="wx-tip" v-else-if="crowdIdNum">数据来源：{{ (cityAttractions.find(a => a.id === crowdIdNum) || {}).name || '目的地景区' }}</div>
          </div>
        </div>
        </div>
      </div>
    </div>

    <!-- 规划成果子页：好友协作协商好后，点「📋 规划成果」进入，查看 AI 行程计划 / 行程地图 / 目的地实况 -->
    <div v-if="activeTab === 'plan'" class="plan-page">
      <div class="plan-page-tip">协商好了就在这里看成果：AI 行程计划、行程地图、目的地实况会随最新候选安排自动更新；要手动重排请回协作页点「✦ AI 重新规划」。</div>

      <!-- AI 行程计划：黑字下拉条分章节展示（与协作页折叠条同款交互） -->
      <div v-if="trip.planMarkdown" class="col-card">
        <div class="col-title">📋 AI 行程计划（下拉展开各章节）</div>
        <template v-if="planSections.length">
          <div v-for="sec in planSections" :key="'page-' + sec.title" class="plan-section">
            <button type="button" class="plan-section-head" @click="toggleSection('page-' + sec.title)">
              <span>{{ sec.title }}</span>
              <span class="pc-chevron" :class="{ open: expandedSections['page-' + sec.title] }">▾</span>
            </button>
            <div v-show="expandedSections['page-' + sec.title]" class="plan-section-body">
              <template v-if="sec.children.length">
                <div v-for="child in sec.children" :key="'page-' + sec.title + child.title" class="plan-subsection">
                  <button type="button" class="plan-subsection-head" @click="toggleChild('page-' + sec.title + child.title)">
                    <span>{{ child.title }}</span>
                    <span class="pc-chevron" :class="{ open: expandedChildren['page-' + sec.title + child.title] }">▾</span>
                  </button>
                  <div v-show="expandedChildren['page-' + sec.title + child.title]" class="plan-subsection-body">
                    <MarkdownView :text="child.body" compact />
                  </div>
                </div>
              </template>
              <MarkdownView v-else :text="sec.body" compact />
            </div>
          </div>
        </template>
        <MarkdownView v-else :text="trip.planMarkdown" compact />
      </div>
      <div v-else class="col-card">
        <div class="col-title">📋 AI 行程计划</div>
        <div class="empty-hint small">还没有 AI 规划原文：回协作页点「✦ AI 重新规划」即可按当前候选安排生成</div>
      </div>

      <!-- 保存线路实况：行程地图 + 目的地人流/拥堵 -->
      <div class="collab-live">
      <div class="col-card">
        <div class="col-title map-title">
          🗺️ 行程地图
          <span class="map-pills">
            <span class="pill" :class="{ on: mapDay === 0 }" @click="mapDay = 0">总览</span>
            <span v-for="d in mapDays" :key="d" class="pill" :class="{ on: mapDay === d }" @click="mapDay = d">第{{ d }}天</span>
          </span>
        </div>
        <div class="live-map-wrap">
          <BaiduMap :route-places="tripRoutePlaces" :connect="true" :zoom="6" />
        </div>
      </div>
      <div class="col-card">
        <div class="col-title">
          🚦 目的地实况<span v-if="liveCity" class="live-city">（{{ liveCity }}）</span>
          <select v-if="cityAttractions.length" v-model="crowdId" class="crowd-select">
            <option v-for="a in cityAttractions" :key="a.id" :value="a.id">{{ a.name }}</option>
          </select>
        </div>
        <CrowdPanel v-if="crowdIdNum > 0" :attraction-id="crowdIdNum" />
        <div v-else class="empty-hint small">该城市暂无人流数据（覆盖已录入景区）</div>
      </div>
      <div class="col-card">
        <div class="col-title">🏨 酒店推荐（{{ trip.city || '目的地' }} · 携程可订）</div>
        <div v-loading="hotelLoading">
          <div v-for="h in hotelList" :key="h.id" class="hotel-mini" @click="bookHotel(h)">
            <div class="hm-name">{{ h.name }}</div>
            <div class="hm-meta">⭐{{ h.rating || '-' }} · ¥{{ h.price }}/晚 · {{ h.city }}</div>
            <span class="hm-book">携程预订 ↗</span>
          </div>
          <div v-if="!hotelList.length && !hotelLoading" class="empty-hint small">暂无推荐数据</div>
        </div>
      </div>
      <div class="col-card">
        <div class="col-title">🌤️ 实时天气 & 拥堵<span v-if="liveCity" class="live-city">（{{ liveCity }}）</span>
          <select v-if="cityAttractions.length" v-model="crowdId" class="crowd-select">
            <option v-for="a in cityAttractions" :key="a.id" :value="a.id">{{ a.name }}</option>
          </select>
        </div>
        <div class="weather-box">
          <div class="wx-main" v-if="cityFirst">
            <span class="wx-temp">{{ cityFirst.dayTemp }}/{{ cityFirst.nightTemp }}°C</span>
            <span class="wx-desc">{{ weatherIcon(cityFirst.dayWeather) }} {{ cityFirst.dayWeather }}转{{ cityFirst.nightWeather }}</span>
          </div>
          <div class="wx-main" v-else>
            <span class="wx-temp">--</span>
            <span class="wx-desc">暂无天气数据</span>
          </div>
          <div class="wx-crowd" v-if="weatherInfo?.capacity">
            当前 {{ weatherInfo.count }}/{{ weatherInfo.capacity }} 人 · 容量利用 {{ weatherInfo.utilization }}%
          </div>
          <div class="wx-crowd muted-line">目的地景区暂无人流实况（仅覆盖已录入景区）</div>
          <div class="wx-tip" v-if="cityWeather?.city">天气来源：{{ cityWeather.city }} · 高德天气（{{ cityWeather.reportTime }} 更新）</div>
          <div class="wx-tip" v-else-if="crowdIdNum">数据来源：{{ (cityAttractions.find(a => a.id === crowdIdNum) || {}).name || '目的地景区' }}</div>
        </div>
      </div>
      </div>
    </div>

    <!-- 地图选景点弹窗（同配置页地图效果，点图片添加为候选安排） -->
    <el-dialog v-model="mapVisible" title="从地图选景点 · 点图片或城市名添加为候选安排（拉近后显示城市名）" width="920px" class="map-picker-dialog">
      <div class="map-picker-wrap">
        <BaiduMap :photo-markers="photoMarkers" :pick-cities="pickerCityList" :zoom="5" @photo-click="onPickSpot" @city-pick="onPickCity" />
        <CulturePopup
          v-model:visible="cultureVisible"
          :photo="culturePhoto"
          :attraction="cultureAttraction"
          add-label="添加到行程"
          @add-to-dest="addSpotToTrip"
        />
      </div>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted, onActivated, onDeactivated, nextTick, watch } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getTripDetail, addItem, vote, deleteItem, sendChat, getChatHistory, getConsensus, updateTrip,
  type Trip, type TripItem, type TripChat, type VoteStat
} from '@/api/trip'
import BaiduMap, { type PhotoMarker, type RoutePlace } from '@/components/trip/BaiduMap.vue'
import CulturePopup from '@/components/trip/CulturePopup.vue'
import CrowdPanel from '@/views/attraction/CrowdPanel.vue'
import { recommend, type Hotel } from '@/api/hotel'
import { openCtripLink } from '@/utils/ctrip'
import { getCurrentCrowd } from '@/api/crowd'
import { pageAttractions, type Attraction } from '@/api/attraction'
import { chatStream } from '@/api/ai'
import { syncTripReminders } from '@/api/reminder'
import { getWeather, weatherIcon, type WeatherForecast } from '@/api/weather'
import MarkdownView from '@/components/common/MarkdownView.vue'
import VoiceInputButton from '@/components/common/VoiceInputButton.vue'
import { FULL_REGIONS, ALL_PLACE_NAMES, ALL_PROVINCES } from '@/utils/regions-full'
import { parsePlanMapPoints, type PlanMapData } from '@/utils/plan-points'

const props = defineProps<{
  trip: Trip
  userName: string
  /** 当前登录用户是否管理员（用于角色标识展示） */
  isAdmin?: boolean
}>()

const emit = defineEmits<{
  (e: 'back'): void
  (e: 'share'): void
}>()

const loading = ref(false)
const members = ref<{ id: number; userName: string; role: string; joinedTime: string }[]>([])
const items = ref<TripItem[]>([])
const voteStats = ref<Record<number, VoteStat>>({})
/** 当前用户本次会话中对各项目的投票（up/down），用于高亮按钮 */
const myVotes = ref<Record<number, 'up' | 'down'>>({})
const consensus = ref<TripItem[]>([])
const chatList = ref<TripChat[]>([])
const chatInput = ref('')
const chatBox = ref<HTMLElement>()
/** 聊天模式：群聊 / 问 AI */
const chatMode = ref<'group' | 'ai'>('group')
const aiChat = ref<{ role: 'user' | 'assistant'; content: string }[]>([])
const aiInput = ref('')
const aiSending = ref(false)
const aiBox = ref<HTMLElement>()
const adding = ref(false)

const newItem = ref<{ name: string; city: string; day: number }>({ name: '', city: '', day: 0 })

// ---- 保存线路实况：行程地图 + 目的地人流/拥堵 ----
/** 地图天数切换：0=总览（全部安排），N=只看第 N 天 */
const mapDay = ref(0)
/** AI 规划原文解析：地图点清单 + 每天城市上下文（跨城行程里第 6 天在漠河，打点就不能拿主城市编码） */
const planMap = computed<PlanMapData>(() => parsePlanMapPoints(props.trip.planMarkdown || ''))
const planPoints = computed<Record<number, string[]>>(() => planMap.value.points)
const mapDays = computed(() => {
  const all = new Set<number>(items.value.map((it) => it.day || 1))
  Object.keys(planPoints.value).forEach((k) => all.add(Number(k)))
  return Array.from(all).sort((a, b) => a - b)
})

/** 行程地图点位：优先用 AI「地图点」（云小游给出的具体路线）；无原文时回退协作条目 */
const tripRoutePlaces = computed<RoutePlace[]>(() => {
  const seen = new Set<string>()
  const push = (name: string, city?: string, cap = 8) => {
    const t = (name || '').trim()
    if (!t || t.length > 14 || /[，,。；;]/.test(t)) return
    const key = t + '|' + (city || '')
    if (seen.has(key)) return
    seen.add(key)
    out.push({ name: t, city: city || props.trip.city || undefined })
  }
  const out: RoutePlace[] = []
  const keys = Object.keys(planPoints.value).map(Number).sort((a, b) => a - b)
  if (keys.length) {
    const days = mapDay.value > 0 ? [mapDay.value] : keys
    for (const d of days) {
      for (const name of planPoints.value[d] || []) {
        // 城市上下文优先级：地点名括号提示（北极村旅游区（漠河））> 协作条目精确匹配 >
        // 当天城市（住宿行/大交通解析，如第6天=漠河）> 行程主城市
        const core = name.replace(/[（(][^（）()]*[）)]/g, '').trim()
        const city =
          planMap.value.pointCities[name] ||
          planMap.value.pointCities[core] ||
          placeCity(name) ||
          planMap.value.dayCities[d] ||
          props.trip.city ||
          undefined
        push(name, city, mapDay.value > 0 ? 8 : 12)
        if (out.length >= (mapDay.value > 0 ? 8 : 12)) break
      }
      if (out.length >= (mapDay.value > 0 ? 8 : 12)) break
    }
    if (out.length) return out
  }
  // 回退：协作条目
  for (const it of items.value) {
    if (mapDay.value > 0 && (it.day || 1) !== mapDay.value) continue
    push(it.name || '', it.city || props.trip.city || undefined)
    if (out.length >= 8) break
  }
  if (!out.length && props.trip.city) out.push({ name: props.trip.city, city: props.trip.city })
  return out
})

/** 目的地城市可查人流的景区列表（用于切换；城市跟随地图选中的天） */
const cityAttractions = ref<Attraction[]>([])
const crowdId = ref<number | null>(null)
const crowdIdNum = computed(() => crowdId.value ?? 0)

async function loadCityAttractions(city?: string) {
  const c = city || props.trip.city || ''
  if (!c) return
  try {
    const res = await pageAttractions({ page: 1, size: 20, city: c })
    cityAttractions.value = (res.data?.records || []).filter((a) => a.id != null)
    if (cityAttractions.value.length) crowdId.value = cityAttractions.value[0].id!
    else crowdId.value = null
  } catch { /* 人流数据加载失败不影响主流程 */ }
}

/** 目的地酒店推荐（携程可订，按性价比排序） */
const hotelList = ref<Hotel[]>([])
const hotelLoading = ref(false)
async function loadHotels() {
  const city = props.trip.city || ''
  if (!city) return
  hotelLoading.value = true
  try {
    const res = await recommend({ city, limit: 5 })
    hotelList.value = res.data || []
  } catch { hotelList.value = [] } finally { hotelLoading.value = false }
}
function bookHotel(h: Hotel) {
  void openCtripLink(h)
}

/** 目的地实时天气/人流摘要（来自景区实时人流接口，随所选景区刷新） */
const weatherInfo = ref<{ temperature?: number; weather?: string; utilization?: number; count?: number; capacity?: number } | null>(null)

// ---- 城市级天气（高德，不依赖景区库；行程城市无收录景区时天气仍可用） ----
const cityWeather = ref<WeatherForecast | null>(null)
const cityFirst = computed(() => cityWeather.value?.forecasts?.[0] || null)

async function loadCityWeather(city?: string) {
  const c = city || props.trip.city || ''
  if (!c) { cityWeather.value = null; return }
  try {
    const res = await getWeather(c)
    cityWeather.value = res.data || null
  } catch { cityWeather.value = null }
}

/** 实况卡片（天气/人流）跟随地图选中的天：第6天=漠河就看漠河的天气与实况；
 *  总览或当天城市未知时回落行程主城市。重规划后 planMarkdown 更新会自动重算。 */
const liveCity = ref(props.trip.city || '')
watch(
  [mapDay, () => planMap.value.dayCities, () => props.trip.city],
  () => {
    const c = planMap.value.dayCities[mapDay.value] || props.trip.city || ''
    if (c && c !== liveCity.value) liveCity.value = c
    else if (!c && liveCity.value !== (props.trip.city || '')) liveCity.value = props.trip.city || ''
  },
  { immediate: true }
)
watch(liveCity, (c) => {
  void loadCityWeather(c)
  void loadCityAttractions(c)
}, { immediate: true })
watch(crowdIdNum, async (id) => {
  if (!id) return
  try {
    const res = await getCurrentCrowd(id)
    weatherInfo.value = res.data || null
  } catch { weatherInfo.value = null }
}, { immediate: true })

// ---- 城市下拉选项：全国省份-城市静态数据集（省份可选“全省”） ----
/** 城市级联：['山西'] = 全省；['山西','太原'] = 太原市（与全国省-市数据集一致） */
const cityCascadeOptions = FULL_REGIONS.map(g => ({
  value: g.province,
  label: g.province,
  children: g.cities.length ? g.cities.map(c => ({ value: c, label: c })) : undefined
}))
const newItemCityPath = ref<string[]>([])

function onNewItemCityChange(v: string[] | null) {
  const path = v || []
  newItem.value.city = path.length ? path[path.length - 1] : ''
}

/** 名称联想选中城市后，同步级联回显路径 */
function syncCityPath(city: string) {
  if (!city) { newItemCityPath.value = []; return }
  const g = FULL_REGIONS.find(gr => gr.cities.includes(city))
  newItemCityPath.value = g ? (g.cities.length ? [g.province, city] : [g.province]) : []
}
const cityNames = ALL_PLACE_NAMES
const cityNameSet = new Set(cityNames)

// ---- 地点输入下拉补齐（城市前缀 + 景点关键字搜索，与景区管理同源同量） ----
const nameSuggOpen = ref(false)
const nameSuggs = ref<{ label: string; sub?: string; city?: string }[]>([])
let nameSuggTimer: ReturnType<typeof setTimeout> | undefined

watch(() => newItem.value.name, (kw) => {
  if (nameSuggTimer) clearTimeout(nameSuggTimer)
  nameSuggTimer = setTimeout(async () => {
    const k = (kw || '').trim()
    if (!k) { nameSuggs.value = []; return }
    const cityHits = ALL_PLACE_NAMES.filter((c) => c.includes(k)).slice(0, 3).map((c) => ({ label: c, sub: ALL_PROVINCES.includes(c) ? '省份' : '城市', city: ALL_PROVINCES.includes(c) ? undefined : c }))
    try {
      // 每页 10 条与景区管理一致；副文案展示 城市·等级·票价，选中自动带出城市
      const res = await pageAttractions({ page: 1, size: 10, keyword: k })
      const ats = (res.data?.records || []).map((a) => ({
        label: a.name,
        sub: [a.city, a.level, a.ticketPrice != null ? `¥${a.ticketPrice}` : ''].filter(Boolean).join(' · '),
        city: a.city
      }))
      nameSuggs.value = [...cityHits, ...ats].slice(0, 12)
    } catch {
      nameSuggs.value = cityHits
    }
  }, 250)
})

function pickNameSugg(s: { label: string; sub?: string; city?: string }) {
  newItem.value.name = s.label
  // 选中景点时自动带上其所属城市；选城市则直接填入城市下拉
  if (s.sub === '城市') newItem.value.city = s.label
  else if (s.city && cityNameSet.has(s.city)) newItem.value.city = s.city
  syncCityPath(newItem.value.city)
  nameSuggOpen.value = false
}
function blurNameSugg() {
  setTimeout(() => { nameSuggOpen.value = false }, 150)
}

/** ==================== AI 重新规划（把所有成员添加的候选安排交给 AI 重新编排） ==================== */
const replanning = ref(false)

/** 页内视图：collab=协作协商主页；plan=规划成果子页（AI 计划 / 行程地图 / 目的地实况） */
const activeTab = ref<'collab' | 'plan'>('collab')
/** 协作主页底部「规划成果」折叠条展开态（默认收起） */
const planExpanded = ref(false)
/** 折叠条内「AI 行程计划」子下拉展开态（默认展开，下拉查看具体规划） */
const planDetailExpanded = ref(true)

/** AI 行程计划按「## 标题」切顶级章节、「### 标题」切子章节（如 第1天/第2天），供分段折叠渲染 */
interface PlanSection {
  title: string
  body: string
  children: { title: string; body: string }[]
}
const planSections = computed<PlanSection[]>(() => {
  const md = props.trip.planMarkdown || ''
  if (!md.trim()) return []
  const sections: PlanSection[] = []
  let cur: PlanSection | null = null
  let curChild: { title: string; body: string } | null = null
  for (const line of md.split(/\r?\n/)) {
    if (/^##\s+/.test(line)) {
      cur = { title: line.replace(/^##\s+/, '').trim(), body: '', children: [] }
      sections.push(cur)
      curChild = null
      continue
    }
    if (/^###\s+/.test(line) && cur) {
      curChild = { title: line.replace(/^###\s+/, '').trim(), body: '' }
      cur.children.push(curChild)
      continue
    }
    if (cur) {
      if (curChild) curChild.body += line + '\n'
      else cur.body += line + '\n'
    }
  }
  return sections
})
/** 各章节折叠态（默认收起，点标题下拉查看） */
const expandedSections = ref<Record<string, boolean>>({})
const expandedChildren = ref<Record<string, boolean>>({})
function toggleSection(key: string) {
  expandedSections.value[key] = !expandedSections.value[key]
}
function toggleChild(key: string) {
  expandedChildren.value[key] = !expandedChildren.value[key]
}

/** 把全部候选安排整理成带序号的清单文本（未分配天数，AI 重排时统一排版） */
function buildItemsDigest(): string {
  return flatItems.value
    .map((it, i) => `${i + 1}. ${it.name}${it.city ? `（${it.city}）` : ''}${it.proposedBy ? ` — ${it.proposedBy}提议` : ''}`)
    .join('\n')
}

/** 目标天数：优先从行程标题提取「N日/天」，默认 5 天 */
const replanDays = computed(() => {
  const m = String(props.trip.title || '').match(/(\d+)\s*[日天]/)
  return m ? Math.max(1, Number(m[1])) : 5
})

/** 成员跨城提议涉及的城市（与主目的地不同）：
 *  旧版 prompt 只写「目的地：主城市」，AI 会因"不在目的地"丢弃跨城提议（如主目的地广州、提议岳麓山在长沙）；
 *  显式列出这些城市并在目的地行声明必须纳入，从源头消除矛盾。 */
const replanExtraCities = computed(() => {
  const main = (props.trip.city || '').trim()
  const set = new Set<string>()
  flatItems.value.forEach(it => {
    const c = (it.city || '').trim()
    if (c && c !== main) set.add(c)
  })
  return [...set]
})

function buildReplanPrompt(extraHint?: string): string {
  const digest = buildItemsDigest()
  const mainCity = (props.trip.city || '').trim()
  const extraCities = replanExtraCities.value
  const destLine = `（主目的地：${mainCity || '见清单'}；行程主题：${props.trip.title}${extraCities.length ? `；成员跨城提议还涉及：${extraCities.join('、')}` : ''}）。`
  const crossCityRule = extraCities.length
    ? `\n【成员跨城提议（强制纳入）】上列"成员跨城提议还涉及"的城市来自成员的明确提议，这些城市的候选条目与主目的地条目同等重要：必须为它们安排专门的天数（可利用抵达/返程日的顺路衔接，或单独一天），并在时间轴表格中注明高铁/航班等大交通。严禁以"不在主目的地范围"为由丢弃、省略或降级为"可选"。`
    : ''
  return `请根据以下协作行程的候选安排清单，重新设计一份 ${replanDays.value} 天行程${destLine}

【现有候选安排（全部成员共同添加，尚未分配天数——天数归属与先后顺序由你统一排版）】
${digest}
${crossCityRule}
【重规划要求（强制，按优先级排序）】
1.【最高优先级】清单中的每一条都必须出现在新行程里：既要在「二、分日时间轴」对应天的表格中**逐字出现条目名**，也要写进当天「## 地图点」的地点列表——漏掉任何一条即为不合格输出。若某条目与主线地理跨度很大（如跨省远端景点），也必须为它安排专门的天数或半天，并在表格中注明高铁/航班等大交通方式，**严禁丢弃、省略或写成"可选"**。
2. 可以根据地理顺路原则调整条目所属天数与先后顺序（此优先级低于上一条）；条目不足或天数富余时，可补充同区域的合理景点凑满 ${replanDays.value} 天。

【地理路线约束（最重要）】
- 行程按地理顺路编排：前段安排抵达城市与近郊；中间各天在同一城市或地理顺路的城市游玩，同一天内的地点必须彼此相近，不要跨城折返；已游玩过的地点不要在后续天重复出现；最后一天以返程城市（车站/机场附近）收尾，只安排返程前的轻松活动。
- 每天的城市归属要合理：当天表格里的安排必须都在同一天可达的范围内。
- 「地图点」的第N天地点必须与第N天实际活动的城市一致；返程交通（如动车/高铁车次、出发城市的车站名）只写在时间轴表格里，严禁混入地图点——地图上不允许出现一个不在当天活动城市里的车站名。

【输出结构（必须用 Markdown）】
## 一、整体行程总览
用短横线列表，每天一行：- 第1天｜主题（≤12字）
## 二、分日时间轴（每天用「第X天：主题」开头）
每一天用 Markdown 表格，表头固定：| 时间 | 安排 | 亮点 / 拍照 | 避坑 / 贴士 |
每天表格下方补一行「🍜 必吃：…（人均）」，再补一行「🏨 住宿：…（参考 xx 元/晚）」，住宿选在当天游玩的城市。
## 三、美食清单
## 四、拍照 & 避坑合集
## 五、预算与出行贴士
用表格列出门票/餐饮/交通/住宿/合计（元/人，区间，注明"参考"）。
## 地图点
按天列出当天要去的地点（只写具体景点/街区/车站名，中文逗号分隔，每天 3–5 个）：
第1天：地点A，地点B，地点C
第2天：…

【输出前自查】逐条核对候选清单：每个条目名都要在「分日时间轴」和「地图点」中找到，缺少任何一条就补上再输出。
${extraHint || ''}
【务必精简】每天时间轴表格最多 4 行、每格不超过 20 字；严格只规划 ${replanDays.value} 天；每天以「第X天」开头；价格注明"参考"，不确定写"以官方为准"。`
}

/** 地图点名称 → 所属城市：优先按名称模糊匹配协作条目（好友跨城提议的条目带自己的城市）。
 *  匹配不到条目时返回 undefined，由调用方决定回退（当天城市 → 行程主城市），
 *  不在这里直接兜底主城市——跨城行程会把漠河的点位编码到长沙。 */
function placeCity(name: string): string | undefined {
  const n = (name || '').trim()
  if (!n) return undefined
  const core = (s: string) => (s || '').replace(/（[^）]*）|\([^)]*\)/g, '').trim()
  const hit = items.value.find(it => {
    const a = core(it.name)
    if (!a) return false
    return a === n || a.includes(n) || n.includes(a)
  })
  return hit?.city || undefined
}

/** 覆盖校验：找出未出现在生成文本里的候选条目。
 *  匹配规则：去括号核心名或其去"旅游区/景区/度假村"后缀的短名，任一出现即视为已覆盖
 *  （AI 常把"北极村旅游区"简写为"北极村"，避免误判缺失导致无意义重试）。 */
function findMissingItems(text: string): string[] {
  if (!text) return []
  return items.value
    .map(it => ({ name: it.name || '', city: it.city }))
    .filter(({ name }) => {
      const core = name.replace(/（[^）]*）|\([^)]*\)/g, '').replace(/^(飞|到|去|逛|玩|高铁|回)+/, '').trim()
      if (!core || core.length < 2) return false
      const shortCore = core.replace(/(旅游区|景区|度假村|风景区|度假区)$/, '').trim()
      // 复合名拆别名：AI 常把「岳麓山—橘子洲旅游区」简写成「岳麓山」——按破折号/间隔号拆段，
      // 任一段（≥2 字）出现即视为已覆盖，避免误判缺失触发无意义重试
      const aliases = core.split(/[—–\-·・、]+/)
        .map(s => s.replace(/(旅游区|景区|度假村|风景区|度假区)$/, '').trim())
        .filter(s => s.length >= 2)
      const hit = text.includes(core)
        || (shortCore.length >= 3 && text.includes(shortCore))
        || aliases.some(a => text.includes(a))
      return !hit
    })
    .map(({ name, city }) => `${name}${city ? `（${city}）` : ''}`)
}

/** 生成一次重规划文本（Promise 化；失败 reject 带原因，绝不静默吞掉） */
function generatePlan(extraHint?: string): Promise<string> {
  return new Promise((resolve, reject) => {
    let fullText = ''
    chatStream({ message: buildReplanPrompt(extraHint) }, {
      onChunk: (chunk) => { fullText += chunk },
      onDone: () => resolve(fullText),
      onError: (e) => reject(e instanceof Error ? e : new Error('AI 生成失败'))
    })
  })
}

/** 生成并保存重规划（silent=true 时不弹确认、成功只轻提示；供自动重规划复用）。
 *  生成后做条目覆盖校验，有遗漏最多重试 2 次（点名缺失条目）；最终仍缺失时自动追加
 *  「补充安排」段写入成果，保证每条候选都可见。失败必提示原因。 */
async function replanNow(silent: boolean) {
  replanning.value = true
  try {
    let text = ''
    let missing: string[] = []
    try {
      text = await generatePlan()
      missing = findMissingItems(text)
      for (let attempt = 1; attempt <= 2 && text && missing.length; attempt++) {
        // 覆盖校验未通过 → 明确告知 AI 遗漏了哪些条目，重试（最多 2 次）
        text = await generatePlan(`\n\n【重要修正（第${attempt}次）：上一次输出仍然遗漏了以下候选条目，本次必须把它们的原样名称写入对应天的「分日时间轴」表格和「地图点」——为远端条目安排专门天数并注明大交通，一条都不能少：${missing.join('；')}】`)
        missing = findMissingItems(text)
      }
    } catch (e) {
      // 生成失败：无论手动还是自动触发都必须让用户知道原因
      const msg = e instanceof Error ? e.message : 'AI 生成失败'
      ElMessage.error(`AI 重新规划未完成：${msg}`)
      return
    }
    if (!text) {
      ElMessage.warning('AI 重新规划未生成结果，请重试')
      return
    }
    // 最终兜底：重试后仍有遗漏 → 追加「补充安排」段，保证这些候选也出现在成果里
    if (missing.length) {
      text += `\n\n## 补充安排（AI 暂未编排进主线的候选）\n${missing.map(m => `- ${m} —— 与主线地理跨度较大，建议单独安排天数并补足大交通`).join('\n')}\n`
    }
    try {
      await updateTrip(props.trip.id, { planMarkdown: text })
    } catch (e) {
      const status = (e as { response?: { status?: number } })?.response?.status
      ElMessage.error(status === 401 ? '登录已过期，规划结果未能保存——请刷新页面重新登录后重试' : '规划结果已生成但保存失败，请稍后重试')
      return
    }
    await reload()
    // AI 规划完成 → 自动同步行程提醒（按规划天数生成每日提醒 + 补建出发提醒；静默失败不阻断）
    void syncTripReminders(props.trip.id).then((res) => {
      const n = (res.data?.created || 0) + (res.data?.updated || 0)
      if (n > 0) {
        ElMessage.info(`已自动同步 ${n} 条行程提醒，可在「行程提醒」页查看`)
      }
    }).catch(() => {})
    // 规划成果全部联动刷新：地图/时间轴随 planMarkdown 重算，
    // 天气/目的地实况按新计划当天城市重查，酒店推荐重拉
    const freshCity = planMap.value.dayCities[mapDay.value] || props.trip.city || ''
    if (freshCity && freshCity !== liveCity.value) liveCity.value = freshCity
    void loadCityWeather(freshCity || liveCity.value)
    void loadCityAttractions(freshCity || liveCity.value)
    void loadHotels()
    if (missing.length) {
      const tip = `${missing.length} 条候选以「补充安排」形式列入成果末尾：${missing.join('、')}`
      if (silent) ElMessage.info(`行程已重新规划，${tip}`)
      else ElMessage.warning(`行程已重新规划，AI 两次生成仍未编排 ${tip}`)
    } else {
      ElMessage[silent ? 'info' : 'success'](
        silent ? '行程已按最新提议自动重新规划，地图与时间轴已同步' : 'AI 已重新规划行程，地图与时间轴已同步更新'
      )
    }
  } finally {
    replanning.value = false
  }
}

/** 手动入口：确认后重新规划 */
async function replanTrip() {
  if (!items.value.length) {
    ElMessage.warning('还没有候选安排，先添加景点再重新规划')
    return
  }
  try {
    await ElMessageBox.confirm(
      `将把当前 ${items.value.length} 条候选安排（含各成员添加的景点）交给 AI 重新编排成 ${replanDays.value} 天行程，并覆盖现有 AI 规划原文。确定继续？`,
      'AI 重新规划',
      { type: 'warning', confirmButtonText: '开始重新规划', cancelButtonText: '取消' }
    )
  } catch { return }
  await replanNow(false)
}

/** ==================== 提议后自动重规划（防抖 + 单飞；生成期间又有新提议则排队补跑） ==================== */
let autoReplanTimer: number | undefined
let autoReplanRunning = false
let autoReplanDirty = false
/** 首次加载完成标志：WS 首次同步不算"新增提议" */
let itemsLoadedOnce = false

function scheduleAutoReplan() {
  autoReplanDirty = true
  if (autoReplanRunning) return // 正在生成；finally 里看 dirty 决定补跑
  if (autoReplanTimer != null) clearTimeout(autoReplanTimer)
  // 3 秒防抖：好友连续快速添加多条时合并为一次重规划
  autoReplanTimer = window.setTimeout(() => { void runAutoReplan() }, 3000)
}

async function runAutoReplan() {
  if (autoReplanRunning) return
  if (!items.value.length) { autoReplanDirty = false; return }
  autoReplanRunning = true
  autoReplanDirty = false
  try {
    await replanNow(true)
  } finally {
    autoReplanRunning = false
    if (autoReplanDirty) {
      autoReplanTimer = window.setTimeout(() => { void runAutoReplan() }, 2000)
    }
  }
}

/** 补填/修改出发日期（提醒功能依赖）；首次补填会自动生成出发前 1 天的提醒 */
async function onStartDateChange(e: Event) {
  const v = (e.target as HTMLInputElement).value || ''
  try {
    await updateTrip(props.trip.id, { startDate: v || undefined })
    props.trip.startDate = v || undefined
    ElMessage.success(v ? '出发日期已保存，已自动生成出发提醒' : '出发日期已清空')
  } catch { /* 拦截器已提示 */ }
}

// ---- 地图选景点（同配置页地图效果） ----
const mapVisible = ref(false)
const photoMarkers = ref<PhotoMarker[]>([])
const attractionMap = ref<Record<string, Attraction>>({})
const cultureVisible = ref(false)
const culturePhoto = ref<PhotoMarker | null>(null)
const cultureAttraction = ref<Attraction | null>(null)
let mapLoaded = false

async function loadMapAttractions() {
  if (mapLoaded) return
  try {
    const res = await pageAttractions({ page: 1, size: 50 })
    const records = res.data?.records || []
    const m: Record<string, Attraction> = {}
    records.forEach((a) => { if (a.name) m[a.name] = a })
    attractionMap.value = m
    photoMarkers.value = records
      .filter((a) => a.latitude && a.longitude && (a.coverImageSigned || a.coverImage))
      .map((a) => ({
        name: a.name,
        img: a.coverImageSigned || a.coverImage || '',
        lng: a.longitude!,
        lat: a.latitude!,
        city: a.city
      }))
    mapLoaded = true
  } catch { /* 地图景点加载失败不影响主流程 */ }
}

function openMapPicker() {
  mapVisible.value = true
  loadMapAttractions()
}

/** 点地图景点图片 → 弹出文化背景卡片 */
function onPickSpot(p: PhotoMarker) {
  culturePhoto.value = p
  cultureAttraction.value = attractionMap.value[p.name] || null
  cultureVisible.value = true
}

/** 卡片“添加到行程” → 一步添加为当前天数的候选安排 */
async function addSpotToTrip(p: PhotoMarker) {
  const day = 0 // 候选安排不预先归属天数，由 AI 重规划统一排版
  try {
    await addItem(props.trip.id, {
      name: p.name,
      city: p.city || undefined,
      day,
      orderSeq: 0,
      category: 'attraction',
      proposedBy: props.userName
    })
    ElMessage.success(`已添加「${p.name}」到候选清单`)
    cultureVisible.value = false
    mapVisible.value = false
    await reload()
    scheduleAutoReplan()
  } catch { /* 拦截器已提示 */ }
}

/** 地图选点弹窗里可点选的城市名单（全国省份+城市静态数据） */
const pickerCityList = computed(() => cityNames)

/** 点击城市名 → 直接把该城市作为候选安排加入对应天数 */
async function onPickCity(name: string) {
  try {
    await addItem(props.trip.id, {
      name,
      city: name,
      day: 0,
      orderSeq: 0,
      proposedBy: props.userName
    })
    ElMessage.success(`已添加城市「${name}」到候选清单`)
    await reload()
    scheduleAutoReplan()
  } catch { /* 拦截器已提示 */ }
}

/** 候选安排扁平清单（不按天分组：天数归属由 AI 重规划时统一排版），按提议先后排序 */
const flatItems = computed(() => [...items.value].sort((a, b) => (a.id || 0) - (b.id || 0)))

function stat(itemId: number): VoteStat {
  return voteStats.value[itemId] || { up: 0, down: 0, voters: [] }
}
function votedUp(itemId: number) {
  return myVotes.value[itemId] === 'up'
}
function votedDown(itemId: number) {
  return myVotes.value[itemId] === 'down'
}

async function loadDetail() {
  loading.value = true
  try {
    const res = await getTripDetail(props.trip.id)
    members.value = res.data.members || []
    items.value = res.data.items || []
    voteStats.value = normalizeStats(res.data.voteStats || {})
  } finally {
    loading.value = false
  }
}

/** voteStats 的 key 从 JSON 回来是字符串，统一成数字 */
function normalizeStats(raw: Record<string | number, VoteStat>): Record<number, VoteStat> {
  const out: Record<number, VoteStat> = {}
  Object.keys(raw).forEach((k) => { out[Number(k)] = raw[k] })
  return out
}

async function loadConsensus() {
  try {
    const res = await getConsensus(props.trip.id)
    consensus.value = res.data || []
  } catch { consensus.value = [] }
}

async function loadChat() {
  try {
    const res = await getChatHistory(props.trip.id)
    chatList.value = res.data || []
    nextTick(() => { if (chatBox.value) chatBox.value.scrollTop = chatBox.value.scrollHeight })
  } catch { chatList.value = [] }
}

async function reload() {
  await Promise.all([loadDetail(), loadConsensus(), loadChat()])
  checkPlanCoversItems()
}

/** 校验现有 AI 原文是否覆盖全部候选条目；不覆盖（如新行程/好友提议后未重排）则自动补一次重规划 */
let planCheckedForTrip = 0

function checkPlanCoversItems() {
  if (planCheckedForTrip === props.trip.id) return
  planCheckedForTrip = props.trip.id
  if (!items.value.length) return
  const missing = findMissingItems(props.trip.planMarkdown || '')
  if (missing.length) {
    scheduleAutoReplan()
  }
}

// ---- 真实时同步：WebSocket 推送 + 低频轮询兜底 ----
let pollTimer: number | null = null
let ws: WebSocket | null = null
let wsReconnectTimer: number | null = null
let realtimeActive = false
const wsConnected = ref(false)

function chatAtBottom(): boolean {
  const el = chatBox.value
  if (!el) return true
  return el.scrollHeight - el.scrollTop - el.clientHeight < 48
}

async function refreshSilently() {
  try {
    const [d, c, h] = await Promise.all([
      getTripDetail(props.trip.id),
      getConsensus(props.trip.id),
      getChatHistory(props.trip.id)
    ])
    const prevItemIds = new Set(items.value.map(i => i.id))
    members.value = d.data.members || []
    items.value = d.data.items || []
    // 有新条目（其他成员实时提议）→ 触发防抖自动重规划。
    // 首次加载跳过（items 从空变满属正常初始化，不能当成"新增提议"）；
    // 重规划本身不新增条目，也不会误触发。
    if (itemsLoadedOnce && (items.value.length !== prevItemIds.size || items.value.some(i => !prevItemIds.has(i.id)))) {
      scheduleAutoReplan()
    }
    itemsLoadedOnce = true
    checkPlanCoversItems()
    voteStats.value = normalizeStats(d.data.voteStats || {})
    consensus.value = c.data || []
    const incoming = h.data || []
    const changed = incoming.length !== chatList.value.length ||
      (incoming.length > 0 && chatList.value.length > 0 && incoming[incoming.length - 1].id !== chatList.value[chatList.value.length - 1].id)
    if (changed) {
      const atBottom = chatAtBottom()
      chatList.value = incoming
      if (atBottom) nextTick(() => { if (chatBox.value) chatBox.value.scrollTop = chatBox.value.scrollHeight })
    }
  } catch { /* 轮询失败忽略 */ }
}

function connectRealtime() {
  if (ws && (ws.readyState === WebSocket.OPEN || ws.readyState === WebSocket.CONNECTING)) return
  try {
    const proto = location.protocol === 'https:' ? 'wss' : 'ws'
    // 握手时后端校验查询参数中的 JWT（浏览器 WS 无法自定义请求头）
    const token = localStorage.getItem('wenlv_token') || ''
    const socket = new WebSocket(`${proto}://${location.host}/ws/trips?token=${encodeURIComponent(token)}`)
    ws = socket
    socket.onopen = () => {
      wsConnected.value = true
      socket.send(JSON.stringify({ tripId: props.trip.id }))
    }
    socket.onmessage = () => { refreshSilently() }
    socket.onerror = () => { try { socket.close() } catch { /* ignore */ } }
    socket.onclose = () => {
      wsConnected.value = false
      ws = null
      if (realtimeActive) wsReconnectTimer = window.setTimeout(connectRealtime, 3000)
    }
  } catch { /* ignore */ }
}

function disconnectRealtime() {
  if (wsReconnectTimer !== null) { clearTimeout(wsReconnectTimer); wsReconnectTimer = null }
  if (ws) { try { ws.close() } catch { /* ignore */ } ws = null }
  wsConnected.value = false
}

function startPolling() {
  stopPolling()
  realtimeActive = true
  connectRealtime()
  // 兜底轮询：WebSocket 断开时也能更新
  pollTimer = window.setInterval(refreshSilently, 15000)
}
function stopPolling() {
  realtimeActive = false
  if (pollTimer !== null) { clearInterval(pollTimer); pollTimer = null }
  disconnectRealtime()
}

async function doAddItem() {
  if (!newItem.value.name.trim()) return
  adding.value = true
  try {
    // proposedBy 由后端取当前登录用户，前端不传；day=0 表示未分配天数，由 AI 重规划统一排版
    await addItem(props.trip.id, {
      name: newItem.value.name.trim(),
      city: newItem.value.city.trim() || undefined,
      day: 0,
      orderSeq: 0,
      category: 'attraction'
    })
    newItem.value = { name: '', city: '', day: 0 }
    syncCityPath('')
    ElMessage.success('已添加')
    await reload()
    scheduleAutoReplan()
  } catch { /* 拦截器已提示 */ } finally { adding.value = false }
}

async function doVote(itemId: number, type: 'up' | 'down') {
  myVotes.value[itemId] = type
  try {
    // 投票人由后端取当前登录用户
    await vote(props.trip.id, { itemId, voteType: type })
    await Promise.all([loadDetail(), loadConsensus()])
  } catch { /* ignore */ }
}

async function doDeleteItem(itemId: number) {
  try {
    await ElMessageBox.confirm('确定删除该安排？', '删除', { type: 'warning' })
  } catch { return }
  try {
    await deleteItem(props.trip.id, itemId)
    ElMessage.success('已删除')
    await reload()
  } catch { /* ignore */ }
}

async function doSendChat() {
  const msg = chatInput.value.trim()
  if (!msg) return
  chatInput.value = ''
  try {
    // 发言人由后端取当前登录用户
    await sendChat(props.trip.id, msg)
    await loadChat()
  } catch { /* ignore */ }
}

function onChatEnter(e: KeyboardEvent) {
  if (e.isComposing) return
  doSendChat()
}
function onAddEnter(e: KeyboardEvent) {
  if (e.isComposing) return
  // 有候选时优先选中第一条（自动带上城市），否则按原文添加
  if (nameSuggOpen.value && nameSuggs.value.length) { pickNameSugg(nameSuggs.value[0]); return }
  doAddItem()
}

// ---- 问 AI：与「AI 伴游」一致的自由对话（流式） ----
function onAiEnter(e: KeyboardEvent) {
  if (e.isComposing) return
  doAiSend()
}

/** 语音识别中间结果：实时回显到输入框 */
function onVoiceInterim(text: string) {
  aiInput.value = text
}

/** 语音识别最终结果：自动发送（与 AI 伴游语音提问一致） */
function onVoiceResult(text: string) {
  if (aiSending.value) return
  aiInput.value = text
  doAiSend()
}

function scrollAi() {
  nextTick(() => { if (aiBox.value) aiBox.value.scrollTop = aiBox.value.scrollHeight })
}

async function doAiSend() {
  const text = aiInput.value.trim()
  if (!text || aiSending.value) return
  aiInput.value = ''
  aiChat.value.push({ role: 'user', content: text })
  aiChat.value.push({ role: 'assistant', content: '' })
  const idx = aiChat.value.length - 1
  aiSending.value = true
  scrollAi()
  try {
    await chatStream({ message: text }, {
      onChunk: (chunk) => {
        aiChat.value[idx].content += chunk
        scrollAi()
      },
      onDone: () => { aiSending.value = false; scrollAi() },
      onError: () => { aiSending.value = false; ElMessage.error('AI 对话失败，请稍后重试') }
    })
  } catch {
    aiSending.value = false
    ElMessage.error('AI 对话失败，请稍后重试')
  }
}

onMounted(() => {
  reload()
  loadCityAttractions()
  loadHotels()
  startPolling()
})
onUnmounted(stopPolling)
onActivated(startPolling)
onDeactivated(stopPolling)
</script>

<style scoped>
.collab-page { padding: 20px 24px; min-height: calc(100vh - 112px); background: var(--wenlv-soft-bg); }

.collab-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 18px; }
.head-left { display: flex; align-items: center; gap: 14px; }
.back-btn { border: 1px solid var(--wenlv-border); background: var(--wenlv-card-bg); border-radius: 8px; padding: 6px 14px; cursor: pointer; color: var(--wenlv-muted); }
.back-btn:hover { background: var(--wenlv-primary-soft); color: var(--wenlv-primary); }
.head-title { font-size: 20px; font-weight: 700; color: var(--wenlv-text); margin: 0; }
.head-sub { font-size: 12px; color: var(--wenlv-muted); }
.live { color: #52c41a; font-weight: 600; display: inline-flex; align-items: center; gap: 4px; }
.live.off { color: #faad14; }
.live.off .live-dot { background: #faad14; }
.live-dot { width: 6px; height: 6px; border-radius: 50%; background: #52c41a; animation: livepulse 1.6s infinite; }
@keyframes livepulse { 0%, 100% { opacity: 1; transform: scale(1); } 50% { opacity: 0.35; transform: scale(0.8); } }

.collab-grid { display: grid; grid-template-columns: 1.4fr 1fr; gap: 18px; }

/* 右栏（成员/共识/讨论）拉伸填满左栏高度：讨论卡 flex:1 吃掉剩余空间，消除与规划成果折叠条之间的空白 */
.col-side { height: 100%; }
.col-side .chat-card { flex: 1; min-height: 260px; }
.col-side .chat-list { max-height: none; flex: 1; min-height: 140px; }

/* AI 重规划进行中的全局状态条 */
.replan-status-bar {
  display: flex; align-items: center; gap: 10px;
  margin-bottom: 14px; padding: 10px 16px;
  background: linear-gradient(90deg, rgba(245, 158, 11, 0.14), rgba(245, 158, 11, 0.05));
  border: 1px dashed #f0b429; border-radius: 10px;
  color: #b45309; font-size: 13px; font-weight: 500;
}
.rs-spinner {
  width: 14px; height: 14px; border-radius: 50%;
  border: 2px solid #f0b429; border-top-color: transparent;
  animation: rs-spin 0.8s linear infinite; flex-shrink: 0;
}
@keyframes rs-spin { to { transform: rotate(360deg); } }

/* 规划成果子页（AI 计划 / 行程地图 / 目的地实况） */
.plan-page { display: flex; flex-direction: column; gap: 16px; }
.plan-page-tip { background: var(--wenlv-soft-bg, #f0f5f3); border: 1px dashed #bfd8cf; color: #5c7a6f; border-radius: 8px; padding: 10px 14px; font-size: 13px; }

/* 协作主页底部：可折叠「规划成果」条 */
.plan-collapse { margin-top: 18px; }
.plan-collapse-head {
  display: flex; align-items: center; justify-content: space-between; gap: 12px;
  width: 100%; padding: 13px 18px;
  background: var(--wenlv-card-bg); border: 1px solid var(--wenlv-border);
  border-radius: 12px; cursor: pointer; text-align: left;
  transition: border-color .15s, box-shadow .15s;
}
.plan-collapse-head:hover { border-color: var(--wenlv-primary); box-shadow: 0 2px 8px rgba(0,0,0,0.05); }
.pc-title { font-size: 14.5px; font-weight: 600; color: var(--wenlv-text); display: flex; flex-direction: column; gap: 3px; }
.pc-sub { font-size: 12px; font-weight: 400; color: var(--wenlv-muted); }
.pc-right { display: flex; align-items: center; gap: 10px; flex-shrink: 0; }
.plan-live-badge {
  display: inline-flex; align-items: center; gap: 6px;
  font-size: 11.5px; font-weight: 600; color: #16a34a;
  background: rgba(34, 197, 94, 0.12); border-radius: 12px; padding: 3px 10px;
  white-space: nowrap;
}
.plan-live-badge .live-dot { background: #22c55e; }
.plan-live-badge.busy { color: #f59e0b; background: rgba(245, 158, 11, 0.14); }
.plan-live-badge.busy .live-dot { background: #f59e0b; animation: livepulse 0.9s infinite; }
.pc-chevron { color: var(--wenlv-muted); transition: transform .2s ease; font-size: 13px; }
.pc-chevron.open { transform: rotate(180deg); }
.plan-collapse-body {
  display: flex; flex-direction: column; gap: 16px;
  padding: 16px 18px; margin-top: -8px;
  background: var(--wenlv-card-bg);
  border: 1px solid var(--wenlv-border); border-top: none;
  border-radius: 0 0 12px 12px;
}
@media (max-width: 768px) {
  .plan-collapse-head { flex-direction: column; align-items: flex-start; gap: 8px; padding: 12px 14px; }
  .pc-sub { display: none; }
  .plan-collapse-body { padding: 12px 14px; }
}

/* AI 行程计划内的章节折叠（一、二、三 / 第1天·第2天·第3天）：黑字下拉条风格 */
.plan-section {
  border: 1px solid var(--wenlv-border-weak, #e5e7eb);
  border-radius: 10px;
  margin-bottom: 10px;
  overflow: hidden;
  background: var(--wenlv-card-bg);
}
.plan-section-head {
  display: flex; align-items: center; justify-content: space-between; gap: 8px;
  width: 100%; padding: 10px 14px;
  background: var(--wenlv-soft-bg, #f5f5f5); border: none;
  cursor: pointer; text-align: left;
  font-size: 14px; font-weight: 600; color: var(--wenlv-text);
  transition: background-color .15s;
}
.plan-section-head:hover { background: var(--wenlv-primary-soft); }
.plan-section-body { padding: 4px 12px 12px; }
.plan-subsection {
  border: 1px dashed var(--wenlv-border-weak, #d9d9d9);
  border-radius: 8px;
  margin: 8px 0;
  overflow: hidden;
}
.plan-subsection-head {
  display: flex; align-items: center; justify-content: space-between; gap: 8px;
  width: 100%; padding: 8px 12px;
  background: transparent; border: none;
  cursor: pointer; text-align: left;
  font-size: 13.5px; font-weight: 600; color: var(--wenlv-text);
  transition: background-color .15s;
}
.plan-subsection-head:hover { background: var(--wenlv-primary-soft); }
.plan-subsection-body { padding: 0 12px 10px; }
.col-items, .col-side { display: flex; flex-direction: column; gap: 18px; }
.col-card { background: var(--wenlv-card-bg); border-radius: 12px; padding: 18px; box-shadow: 0 2px 10px rgba(0,0,0,0.05); }
.col-title { font-size: 15px; font-weight: 600; color: var(--wenlv-text); margin-bottom: 14px; }

/* 添加项目 */
.date-row { display: flex; align-items: center; gap: 10px; background: var(--wenlv-soft-bg); border-radius: 10px; padding: 10px 12px; margin-bottom: 12px; flex-wrap: wrap; }
.date-label { font-size: 13px; font-weight: 600; color: var(--wenlv-text); }
.date-input { height: 32px; border: 1px solid var(--wenlv-border); border-radius: 8px; padding: 0 8px; font-size: 13px; color: var(--wenlv-text); background: var(--wenlv-card-bg); outline: none; }
.date-input:focus { border-color: var(--wenlv-primary); }
.date-hint { font-size: 12px; color: #faad14; }
.add-item-box { background: var(--wenlv-soft-bg); border-radius: 10px; padding: 12px; margin-bottom: 16px; }
.add-item-row { display: flex; gap: 8px; margin-bottom: 10px; flex-wrap: wrap; }
.add-input { flex: 1; min-width: 140px; height: 36px; border: 1px solid var(--wenlv-border); border-radius: 8px; padding: 0 10px; font-size: 13px; outline: none; background: var(--wenlv-card-bg); }
.add-input.small { flex: 0 0 110px; min-width: 90px; }
.add-input:focus { border-color: var(--wenlv-primary); }

/* 地点输入下拉补齐 */
.add-input-wrap { position: relative; flex: 1; min-width: 140px; display: flex; }
.add-input-wrap .add-input { width: 100%; }
.sugg-pop {
  position: absolute; top: calc(100% + 6px); left: 0; z-index: 60;
  min-width: 230px; max-height: 264px; overflow-y: auto;
  background: var(--wenlv-card-bg); border: 1px solid var(--wenlv-border); border-radius: 10px;
  box-shadow: 0 8px 24px rgba(31, 35, 41, 0.14); padding: 6px;
}
.sugg-item { display: flex; align-items: center; gap: 8px; padding: 7px 9px; border-radius: 7px; cursor: pointer; font-size: 13px; color: var(--wenlv-text); }
.sugg-item:hover { background: var(--wenlv-primary-soft); }
.sugg-name { flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.sugg-sub { flex-shrink: 0; font-size: 11px; color: var(--wenlv-muted); max-width: 120px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.day-select { display: flex; align-items: center; gap: 4px; background: var(--wenlv-card-bg); border: 1px solid var(--wenlv-border); border-radius: 8px; padding: 0 8px; height: 36px; }
.day-label { font-size: 12px; color: var(--wenlv-muted); }
.day-num { width: 40px; border: none; outline: none; text-align: center; font-size: 13px; }
.add-btn { width: 100%; height: 36px; border: none; border-radius: 8px; background: linear-gradient(135deg, var(--wenlv-primary), var(--wenlv-primary-dark)); color: #fff; font-size: 13px; font-weight: 600; cursor: pointer; }
.add-btn:disabled { opacity: 0.5; cursor: not-allowed; }
.add-actions { display: flex; gap: 10px; }
.add-actions .add-btn { flex: 1; width: auto; }
.map-pick-btn { height: 36px; border: 1px dashed var(--wenlv-primary); background: var(--wenlv-primary-soft); color: var(--wenlv-primary); border-radius: 8px; padding: 0 14px; font-size: 13px; cursor: pointer; white-space: nowrap; }
.map-pick-btn:hover { background: var(--wenlv-primary-soft); }
.map-picker-wrap { position: relative; width: 100%; height: 520px; }
.map-picker-dialog :deep(.el-dialog__body) { padding: 0; }

/* 保存线路实况：行程地图 + 目的地人流 */
/* 同行卡片等高拉伸（默认 stretch），行程地图自动撑满避免下方大片空白 */
.collab-live { display: grid; grid-template-columns: 1fr 1fr; gap: 18px; margin-top: 18px; }
.collab-live .col-card { display: flex; flex-direction: column; }
.collab-live .live-map-wrap { flex: 1; height: auto; min-height: 380px; }
@media (max-width: 768px) {
  .collab-live { grid-template-columns: 1fr; }
  .collab-live .live-map-wrap { min-height: 300px; }
}
.hotel-mini { display: flex; align-items: center; gap: 10px; background: var(--wenlv-soft-bg); border-radius: 8px; padding: 10px 12px; margin-bottom: 8px; cursor: pointer; }
.hotel-mini:hover { background: var(--wenlv-primary-soft); }
.hotel-mini:last-child { margin-bottom: 0; }
.hm-name { flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; font-size: 13px; font-weight: 600; color: var(--wenlv-text); }
.hm-meta { flex-shrink: 0; font-size: 12px; color: var(--wenlv-muted); }
.hm-book { flex-shrink: 0; font-size: 12px; color: var(--wenlv-primary); }
.weather-box { background: linear-gradient(135deg, #f0f6ff, #f5f0ff); border-radius: 10px; padding: 14px 16px; }
.wx-main { display: flex; align-items: baseline; gap: 10px; }
.wx-temp { font-size: 26px; font-weight: 700; color: var(--wenlv-text); }
.wx-desc { font-size: 14px; color: var(--wenlv-muted); }
.wx-crowd { margin-top: 8px; font-size: 12.5px; color: var(--wenlv-muted); }
.muted-line { opacity: 0.75; }
.wx-tip { margin-top: 6px; font-size: 11.5px; color: #9ca3af; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.map-title { display: flex; align-items: center; flex-wrap: wrap; gap: 8px; }
.map-pills { display: inline-flex; gap: 6px; flex-wrap: wrap; }
.map-pills .pill { padding: 2px 10px; border-radius: 12px; background: var(--wenlv-soft-bg); color: var(--wenlv-muted); font-size: 12px; cursor: pointer; user-select: none; }
.map-pills .pill.on { background: var(--wenlv-primary); color: #fff; font-weight: 600; }
.live-map-wrap { height: 380px; border-radius: 10px; overflow: hidden; }
.crowd-select { margin-left: 8px; font-size: 12px; padding: 3px 6px; border-radius: 6px; border: 1px solid var(--wenlv-border); background: var(--wenlv-card-bg); color: var(--wenlv-text); max-width: 230px; }
.live-city { font-size: 12px; font-weight: 500; color: var(--wenlv-text-secondary, inherit); opacity: .85; margin-left: 2px; }

/* 项目列表 */
.day-group { margin-bottom: 16px; }
.day-group-title { font-size: 13px; font-weight: 600; color: var(--wenlv-primary); padding: 6px 0; border-bottom: 1px solid var(--wenlv-border-weak); margin-bottom: 8px; }
/* 条目底色必须跟随主题：深色主题（暗夜星空/复古像素等）下 text 为浅色，写死浅底会导致白字白底不可读 */
.item-row { display: flex; align-items: center; justify-content: space-between; gap: 10px; padding: 10px 12px; border-radius: 8px; background: var(--wenlv-soft-bg); margin-bottom: 8px; }
.item-row:hover { background: var(--wenlv-primary-soft); }
.item-main { flex: 1; min-width: 0; }
.item-name { font-size: 14px; font-weight: 500; color: var(--wenlv-text); }
.item-meta { display: flex; gap: 10px; font-size: 12px; color: var(--wenlv-muted); margin-top: 3px; flex-wrap: wrap; }
.proposer { color: var(--wenlv-muted); }
.cat-tag { background: var(--wenlv-primary-soft); color: var(--wenlv-primary); border-radius: 4px; padding: 0 6px; }
.item-vote { display: flex; align-items: center; gap: 6px; }
.vote-btn { border: 1px solid var(--wenlv-border); background: var(--wenlv-card-bg); border-radius: 6px; padding: 4px 8px; font-size: 12px; cursor: pointer; color: var(--wenlv-muted); }
.vote-btn.up.active { border-color: #52c41a; background: rgba(82, 196, 38, 0.15); color: #52c41a; }
.vote-btn.down.active { border-color: #f56c6c; background: rgba(245, 108, 108, 0.15); color: #f56c6c; }
.vote-btn:hover { border-color: var(--wenlv-primary); }
.del-btn { border: none; background: transparent; color: #c0c4cc; cursor: pointer; font-size: 14px; }
.del-btn:hover { color: #f56c6c; }

.empty-hint { text-align: center; color: var(--wenlv-muted); font-size: 13px; padding: 20px 0; }
.empty-hint.small { padding: 10px 0; }

/* 成员 */
.member-list { display: flex; flex-wrap: wrap; gap: 8px; }
.member-chip { background: var(--wenlv-soft-bg); color: var(--wenlv-muted); border-radius: 14px; padding: 4px 12px; font-size: 13px; display: inline-flex; align-items: center; gap: 4px; }
.member-chip.me { background: var(--wenlv-primary-soft); color: var(--wenlv-primary); font-weight: 600; }
.member-chip.creator { border: 1px solid #ffd591; }
.crown { font-size: 11px; }
.role-badge { background: rgba(40, 125, 250, 0.12); color: var(--wenlv-primary); border-radius: 4px; padding: 0 6px; font-size: 11px; font-weight: 600; margin-left: 4px; }

/* 共识 */
.consensus-item { font-size: 13px; color: var(--wenlv-muted); padding: 6px 10px; background: rgba(250, 173, 20, 0.12); border-radius: 6px; margin-bottom: 6px; border-left: 3px solid #faad14; }

/* 聊天 */
.chat-card { display: flex; flex-direction: column; }
.chat-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 12px; }
.chat-title { margin-bottom: 0; }
.chat-mode { display: flex; background: var(--wenlv-soft-bg); border-radius: 8px; padding: 2px; }
.chat-mode button { border: none; background: transparent; padding: 4px 12px; border-radius: 6px; font-size: 12px; color: var(--wenlv-muted); cursor: pointer; }
.chat-mode button.active { background: var(--wenlv-card-bg); color: var(--wenlv-primary); font-weight: 600; box-shadow: 0 1px 3px rgba(0, 0, 0, 0.08); }
.chat-msg.ai .chat-bubble { background: var(--wenlv-soft-bg); color: var(--wenlv-text); }
.typing-dots { display: inline-flex; gap: 4px; align-items: center; }
.typing-dots span { width: 6px; height: 6px; border-radius: 50%; background: #7b5cf6; animation: dotblink 1.2s infinite both; }
.typing-dots span:nth-child(2) { animation-delay: 0.2s; }
.typing-dots span:nth-child(3) { animation-delay: 0.4s; }
@keyframes dotblink { 0%, 80%, 100% { opacity: 0.2; transform: scale(0.8); } 40% { opacity: 1; transform: scale(1); } }
.chat-list { max-height: 260px; overflow-y: auto; display: flex; flex-direction: column; gap: 10px; padding: 4px 0; }
.chat-msg { display: flex; flex-direction: column; align-items: flex-start; }
.chat-msg.me { align-items: flex-end; }
.chat-author { font-size: 11px; color: var(--wenlv-muted); margin-bottom: 2px; }
.chat-bubble { background: var(--wenlv-card-bg); border: 1px solid var(--wenlv-border); color: var(--wenlv-text); border-radius: 10px; padding: 8px 12px; font-size: 13px; max-width: 80%; word-break: break-word; }
.chat-msg.me .chat-bubble { background: var(--wenlv-primary-soft); border-color: #bcd7ff; color: var(--wenlv-primary); }
.me-tag { color: var(--wenlv-primary); font-weight: 600; }
.chat-input-bar { display: flex; gap: 8px; margin-top: 12px; }
.chat-input { flex: 1; height: 36px; border: 1px solid var(--wenlv-border); border-radius: 8px; padding: 0 10px; font-size: 13px; outline: none; }
.chat-input:focus { border-color: var(--wenlv-primary); }
.chat-send { width: 56px; height: 36px; border: none; border-radius: 8px; background: var(--wenlv-primary); color: #fff; font-size: 13px; cursor: pointer; }
.chat-send:disabled { opacity: 0.5; cursor: not-allowed; }

@media (max-width: 960px) {
  .collab-grid { grid-template-columns: 1fr; }
}
</style>