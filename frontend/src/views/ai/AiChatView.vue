<template>
  <div class="chat-page">
    <aside class="session-panel">
      <el-button type="primary" class="new-btn" @click="newSession">新对话</el-button>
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
          <p class="page-subtitle">景区路线问答 + 酒店性价比推荐 + 携程预订/外卖</p>
        </div>
        <el-button @click="newSession">清空当前会话</el-button>
      </div>

      <div ref="listRef" class="message-list">
        <div v-for="(item, index) in messages" :key="index" class="message" :class="item.role">
          <div class="bubble" v-if="item.content">
            <MarkdownView v-if="item.role === 'assistant'" :text="item.content" />
            <template v-else>{{ item.content }}</template>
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
          type="textarea"
          :rows="2"
          resize="none"
          placeholder="例如：推荐广州长隆一日游路线，或问「广州住哪里性价比高」"
          @keyup.enter.exact="send"
        />
        <el-button type="primary" :loading="sending" @click="send">发送</el-button>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { chatStream, deleteSession, listMessages, listSessions, type AiSession } from '@/api/ai'
import { recommend, type Hotel } from '@/api/hotel'
import { buildCtripUrl } from '@/utils/ctrip'
import MarkdownView from '@/components/common/MarkdownView.vue'

const router = useRouter()

interface ViewMessage {
  role: 'user' | 'assistant'
  content: string
  hotels?: Hotel[]
}

const sessions = ref<AiSession[]>([])
const sessionId = ref<number | null>(null)
const messages = ref<ViewMessage[]>([])
const input = ref('')
const sending = ref(false)
const streamingText = ref('')
const listRef = ref<HTMLDivElement>()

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
  streamingText.value = ''
  messages.value.push({ role: 'user', content: text })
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
</script>

<style scoped>
.chat-page { display: grid; grid-template-columns: 240px minmax(0, 1fr); gap: 16px; height: calc(100vh - 112px); }
.session-panel { background: #fff; border-radius: 8px; padding: 16px; display: flex; flex-direction: column; min-height: 0; }
.new-btn { width: 100%; margin-bottom: 12px; }
.session-list { overflow-y: auto; flex: 1; }
.session-item { padding: 10px 12px; border-radius: 6px; cursor: pointer; margin-bottom: 4px; display: flex; align-items: center; justify-content: space-between; gap: 8px; }
.session-item:hover { background: #f5f7fa; }
.session-item.active { background: #eef3ff; }
.session-info { flex: 1; min-width: 0; }
.delete-btn { flex-shrink: 0; font-size: 12px; color: var(--el-color-danger); opacity: 0; transition: opacity 0.15s; }
.session-item:hover .delete-btn { opacity: 1; }
.session-title { font-size: 13px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.session-meta { margin-top: 4px; font-size: 12px; color: var(--wenlv-muted); }
.chat-panel { background: #fff; border-radius: 8px; display: flex; flex-direction: column; min-height: 0; padding: 20px 24px; }
.chat-header { display: flex; align-items: center; justify-content: space-between; padding-bottom: 12px; border-bottom: 1px solid var(--wenlv-border); }
.message-list { flex: 1; overflow-y: auto; padding: 16px 4px; }
.message { display: flex; margin-bottom: 12px; flex-direction: column; }
.message.user { align-items: flex-end; }
.message.assistant { align-items: flex-start; }
.bubble { max-width: 72%; padding: 10px 14px; border-radius: 8px; line-height: 1.6; white-space: pre-wrap; word-break: break-word; font-size: 14px; }
.message.user .bubble { background: var(--wenlv-primary); color: #fff; }
.message.assistant .bubble { background: #f5f7fa; color: var(--wenlv-text); white-space: normal; }
.typing { color: var(--wenlv-muted); }
.hotel-cards { max-width: 88%; background: #f5f7fa; border-radius: 8px; padding: 12px; display: flex; flex-direction: column; gap: 8px; }
.cards-title { font-size: 13px; font-weight: 600; color: var(--wenlv-text); }
.hotel-mini-card { background: #fff; border-radius: 6px; padding: 10px 12px; display: flex; gap: 10px; align-items: center; border: 1px solid #eee; cursor: pointer; }
.hotel-mini-card:hover { box-shadow: 0 2px 8px rgba(0,0,0,.06); }
.hc-rank { width: 24px; height: 24px; border-radius: 50%; background: var(--wenlv-primary); color: #fff; font-size: 12px; font-weight: 700; display: flex; align-items: center; justify-content: center; flex-shrink: 0; }
.hc-info { flex: 1; min-width: 0; }
.hc-name { font-size: 14px; font-weight: 600; margin-bottom: 2px; }
.hc-meta { display: flex; align-items: center; gap: 8px; font-size: 12px; color: var(--wenlv-muted); }
.hc-tags { margin-top: 4px; display: flex; gap: 4px; flex-wrap: wrap; }
.hc-tag { font-size: 11px; color: #666; background: #f0f0f0; padding: 1px 6px; border-radius: 3px; }
.hc-right { display: flex; flex-direction: column; align-items: flex-end; gap: 4px; flex-shrink: 0; }
.hc-price { font-size: 16px; font-weight: 700; color: #ff4d4f; }
.more-hotels { align-self: flex-end; font-size: 12px; }
.quick-bar { display: flex; gap: 8px; padding: 8px 0 4px; flex-wrap: wrap; }
.composer { display: flex; gap: 12px; align-items: flex-end; padding-top: 12px; border-top: 1px solid var(--wenlv-border); }
</style>
