<template>
  <div class="collab-page" v-loading="loading">
    <!-- 顶部栏 -->
    <div class="collab-head">
      <div class="head-left">
        <button class="back-btn" @click="emit('back')">← 返回</button>
        <div class="head-title-wrap">
          <h2 class="head-title">{{ trip.title }}</h2>
          <span class="head-sub">{{ trip.city || '未定目的地' }} · {{ members.length }} 位成员</span>
        </div>
      </div>
      <div class="head-right">
        <el-button @click="reload">刷新</el-button>
        <el-button type="primary" @click="emit('share')">🔗 分享邀请好友</el-button>
      </div>
    </div>

    <div class="collab-grid">
      <!-- 左：行程项目 -->
      <div class="col-items">
        <div class="col-card">
          <div class="col-title">🗺️ 行程安排（协作编辑）</div>

          <!-- 添加项目 -->
          <div class="add-item-box">
            <div class="add-item-row">
              <input v-model="newItem.name" class="add-input" placeholder="景点 / 安排名称" @keydown.enter="onAddEnter" />
              <input v-model="newItem.city" class="add-input small" placeholder="城市（选填）" />
              <div class="day-select">
                <span class="day-label">第</span>
                <input v-model.number="newItem.day" class="day-num" type="number" min="1" />
                <span class="day-label">天</span>
              </div>
            </div>
            <button class="add-btn" :disabled="adding || !newItem.name.trim()" @click="doAddItem">
              {{ adding ? '添加中...' : '＋ 添加候选安排' }}
            </button>
          </div>

          <!-- 按天分组 -->
          <div v-if="!groupedItems.length" class="empty-hint">还没有行程安排，添加第一个吧~</div>
          <div v-for="group in groupedItems" :key="group.day" class="day-group">
            <div class="day-group-title">第{{ group.day }}天</div>
            <div v-for="item in group.items" :key="item.id" class="item-row">
              <div class="item-main">
                <div class="item-name">{{ item.name }}</div>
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
      </div>

      <!-- 右：成员 + 共识 + 聊天 -->
      <div class="col-side">
        <!-- 成员 -->
        <div class="col-card">
          <div class="col-title">👥 成员</div>
          <div class="member-list">
            <span v-for="m in members" :key="m.userName" class="member-chip" :class="{ me: m.userName === userName, creator: m.role === 'creator' }">
              {{ m.userName }}<span v-if="m.role === 'creator'" class="crown">👑</span>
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

        <!-- 聊天 -->
        <div class="col-card chat-card">
          <div class="col-title">💬 协作讨论</div>
          <div class="chat-list" ref="chatBox">
            <div v-if="!chatList.length" class="empty-hint small">还没有讨论，说点什么吧~</div>
            <div v-for="c in chatList" :key="c.id" class="chat-msg" :class="{ me: c.userName === userName }">
              <div class="chat-author">{{ c.userName }}</div>
              <div class="chat-bubble">{{ c.message }}</div>
            </div>
          </div>
          <div class="chat-input-bar">
            <input v-model="chatInput" class="chat-input" placeholder="输入消息..." @keydown.enter="onChatEnter" />
            <button class="chat-send" :disabled="!chatInput.trim()" @click="doSendChat">发送</button>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, nextTick } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  getTripDetail, addItem, vote, deleteItem, sendChat, getChatHistory, getConsensus,
  type Trip, type TripItem, type TripChat, type VoteStat
} from '@/api/trip'

const props = defineProps<{
  trip: Trip
  userName: string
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
const adding = ref(false)

const newItem = ref<{ name: string; city: string; day: number }>({ name: '', city: '', day: 1 })

const groupedItems = computed(() => {
  const map = new Map<number, TripItem[]>()
  for (const it of items.value) {
    const d = it.day || 1
    if (!map.has(d)) map.set(d, [])
    map.get(d)!.push(it)
  }
  return Array.from(map.entries())
    .sort((a, b) => a[0] - b[0])
    .map(([day, its]) => ({ day, items: its.sort((x, y) => (x.orderSeq || 0) - (y.orderSeq || 0)) }))
})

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
}

async function doAddItem() {
  if (!newItem.value.name.trim()) return
  adding.value = true
  try {
    await addItem(props.trip.id, {
      name: newItem.value.name.trim(),
      city: newItem.value.city.trim() || undefined,
      day: newItem.value.day || 1,
      orderSeq: 0,
      category: 'attraction',
      proposedBy: props.userName
    })
    newItem.value = { name: '', city: '', day: newItem.value.day }
    ElMessage.success('已添加')
    await reload()
  } catch { /* 拦截器已提示 */ } finally { adding.value = false }
}

async function doVote(itemId: number, type: 'up' | 'down') {
  myVotes.value[itemId] = type
  try {
    await vote(props.trip.id, { itemId, userName: props.userName, voteType: type })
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
    await sendChat(props.trip.id, props.userName, msg)
    await loadChat()
  } catch { /* ignore */ }
}

function onChatEnter(e: KeyboardEvent) {
  if (e.isComposing) return
  doSendChat()
}
function onAddEnter(e: KeyboardEvent) {
  if (e.isComposing) return
  doAddItem()
}

onMounted(() => reload())
</script>

<style scoped>
.collab-page { padding: 20px 24px; min-height: calc(100vh - 112px); background: #f5f8fc; }

.collab-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 18px; }
.head-left { display: flex; align-items: center; gap: 14px; }
.back-btn { border: 1px solid #e5e7eb; background: #fff; border-radius: 8px; padding: 6px 14px; cursor: pointer; color: #4e5969; }
.back-btn:hover { background: #f0f6ff; color: #287dfa; }
.head-title { font-size: 20px; font-weight: 700; color: #1f2329; margin: 0; }
.head-sub { font-size: 12px; color: #86909c; }

.collab-grid { display: grid; grid-template-columns: 1.4fr 1fr; gap: 18px; align-items: start; }
.col-items, .col-side { display: flex; flex-direction: column; gap: 18px; }
.col-card { background: #fff; border-radius: 12px; padding: 18px; box-shadow: 0 2px 10px rgba(0,0,0,0.05); }
.col-title { font-size: 15px; font-weight: 600; color: #1f2329; margin-bottom: 14px; }

/* 添加项目 */
.add-item-box { background: #f7f9fc; border-radius: 10px; padding: 12px; margin-bottom: 16px; }
.add-item-row { display: flex; gap: 8px; margin-bottom: 10px; flex-wrap: wrap; }
.add-input { flex: 1; min-width: 140px; height: 36px; border: 1px solid #e5e7eb; border-radius: 8px; padding: 0 10px; font-size: 13px; outline: none; background: #fff; }
.add-input.small { flex: 0 0 110px; min-width: 90px; }
.add-input:focus { border-color: #287dfa; }
.day-select { display: flex; align-items: center; gap: 4px; background: #fff; border: 1px solid #e5e7eb; border-radius: 8px; padding: 0 8px; height: 36px; }
.day-label { font-size: 12px; color: #86909c; }
.day-num { width: 40px; border: none; outline: none; text-align: center; font-size: 13px; }
.add-btn { width: 100%; height: 36px; border: none; border-radius: 8px; background: linear-gradient(135deg, #287dfa, #4a6cf5); color: #fff; font-size: 13px; font-weight: 600; cursor: pointer; }
.add-btn:disabled { opacity: 0.5; cursor: not-allowed; }

/* 项目列表 */
.day-group { margin-bottom: 16px; }
.day-group-title { font-size: 13px; font-weight: 600; color: #287dfa; padding: 6px 0; border-bottom: 1px solid #f0f0f0; margin-bottom: 8px; }
.item-row { display: flex; align-items: center; justify-content: space-between; gap: 10px; padding: 10px 12px; border-radius: 8px; background: #fafbfc; margin-bottom: 8px; }
.item-row:hover { background: #f0f6ff; }
.item-main { flex: 1; min-width: 0; }
.item-name { font-size: 14px; font-weight: 500; color: #1f2329; }
.item-meta { display: flex; gap: 10px; font-size: 12px; color: #86909c; margin-top: 3px; flex-wrap: wrap; }
.proposer { color: #a0a8b3; }
.cat-tag { background: #e8f1ff; color: #287dfa; border-radius: 4px; padding: 0 6px; }
.item-vote { display: flex; align-items: center; gap: 6px; }
.vote-btn { border: 1px solid #e5e7eb; background: #fff; border-radius: 6px; padding: 4px 8px; font-size: 12px; cursor: pointer; color: #4e5969; }
.vote-btn.up.active { border-color: #52c41a; background: #eafbe7; color: #389e0d; }
.vote-btn.down.active { border-color: #f56c6c; background: #fdecea; color: #d93026; }
.vote-btn:hover { border-color: #287dfa; }
.del-btn { border: none; background: transparent; color: #c0c4cc; cursor: pointer; font-size: 14px; }
.del-btn:hover { color: #f56c6c; }

.empty-hint { text-align: center; color: #a0a8b3; font-size: 13px; padding: 20px 0; }
.empty-hint.small { padding: 10px 0; }

/* 成员 */
.member-list { display: flex; flex-wrap: wrap; gap: 8px; }
.member-chip { background: #f2f3f5; color: #4e5969; border-radius: 14px; padding: 4px 12px; font-size: 13px; display: inline-flex; align-items: center; gap: 4px; }
.member-chip.me { background: #e8f1ff; color: #287dfa; font-weight: 600; }
.member-chip.creator { border: 1px solid #ffd591; }
.crown { font-size: 11px; }

/* 共识 */
.consensus-item { font-size: 13px; color: #4e5969; padding: 6px 10px; background: #fffbe6; border-radius: 6px; margin-bottom: 6px; border-left: 3px solid #faad14; }

/* 聊天 */
.chat-card { display: flex; flex-direction: column; }
.chat-list { max-height: 260px; overflow-y: auto; display: flex; flex-direction: column; gap: 10px; padding: 4px 0; }
.chat-msg { display: flex; flex-direction: column; align-items: flex-start; }
.chat-msg.me { align-items: flex-end; }
.chat-author { font-size: 11px; color: #a0a8b3; margin-bottom: 2px; }
.chat-bubble { background: #f2f3f5; color: #1f2329; border-radius: 10px; padding: 8px 12px; font-size: 13px; max-width: 80%; word-break: break-word; }
.chat-msg.me .chat-bubble { background: #e8f1ff; color: #287dfa; }
.chat-input-bar { display: flex; gap: 8px; margin-top: 12px; }
.chat-input { flex: 1; height: 36px; border: 1px solid #e5e7eb; border-radius: 8px; padding: 0 10px; font-size: 13px; outline: none; }
.chat-input:focus { border-color: #287dfa; }
.chat-send { width: 56px; height: 36px; border: none; border-radius: 8px; background: #287dfa; color: #fff; font-size: 13px; cursor: pointer; }
.chat-send:disabled { opacity: 0.5; cursor: not-allowed; }

@media (max-width: 960px) {
  .collab-grid { grid-template-columns: 1fr; }
}
</style>