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
          <div class="session-title">{{ item.title }}</div>
          <div class="session-meta">{{ item.messageCount }} 条消息</div>
        </div>
        <el-empty v-if="sessions.length === 0" description="暂无会话" :image-size="60" />
      </div>
    </aside>

    <section class="chat-panel">
      <div class="chat-header">
        <div>
          <h3 class="page-title">AI 伴游</h3>
          <p class="page-subtitle">基于景区知识回答路线、门票与玩法问题</p>
        </div>
        <el-button @click="newSession">清空当前会话</el-button>
      </div>

      <div ref="listRef" class="message-list">
        <div v-for="(item, index) in messages" :key="index" class="message" :class="item.role">
          <div class="bubble">{{ item.content }}</div>
        </div>
        <div v-if="sending && !streamingText" class="message assistant">
          <div class="bubble typing">正在思考...</div>
        </div>
        <el-empty
          v-if="messages.length === 0 && !sending"
          description="试试问我：推荐广州长隆一日游路线"
        />
      </div>

      <div class="composer">
        <el-input
          v-model="input"
          type="textarea"
          :rows="2"
          resize="none"
          placeholder="例如：推荐广州长隆一日游路线"
          @keyup.enter.exact="send"
        />
        <el-button type="primary" :loading="sending" @click="send">发送</el-button>
      </div>
    </section>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { chatStream, listMessages, listSessions, type AiSession } from '@/api/ai'

interface ViewMessage {
  role: 'user' | 'assistant'
  content: string
}

const sessions = ref<AiSession[]>([])
const sessionId = ref<number | null>(null)
const messages = ref<ViewMessage[]>([])
const input = ref('')
const sending = ref(false)
const streamingText = ref('')
const listRef = ref<HTMLDivElement>()

async function refreshSessions() {
  const result = await listSessions()
  sessions.value = result.data
}

async function loadMessages(id: number) {
  const result = await listMessages(id)
  messages.value = result.data
    .filter((item) => item.role === 'user' || item.role === 'assistant')
    .map((item) => ({ role: item.role as 'user' | 'assistant', content: item.content }))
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

async function scrollToBottom() {
  await nextTick()
  if (listRef.value) {
    listRef.value.scrollTop = listRef.value.scrollHeight
  }
}

async function send() {
  const text = input.value.trim()
  if (!text || sending.value) {
    return
  }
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
  } catch (error) {
    sending.value = false
    streamingText.value = ''
    ElMessage.error('AI 对话失败，请稍后重试')
  }
}

onMounted(async () => {
  await refreshSessions()
  if (sessions.value.length > 0) {
    await selectSession(sessions.value[0].id)
  }
})
</script>

<style scoped>
.chat-page {
  display: grid;
  grid-template-columns: 240px minmax(0, 1fr);
  gap: 16px;
  height: calc(100vh - 112px);
}

.session-panel {
  background: #fff;
  border-radius: 8px;
  padding: 16px;
  display: flex;
  flex-direction: column;
  min-height: 0;
}

.new-btn {
  width: 100%;
  margin-bottom: 12px;
}

.session-list {
  overflow-y: auto;
  flex: 1;
}

.session-item {
  padding: 10px 12px;
  border-radius: 6px;
  cursor: pointer;
  margin-bottom: 4px;
}

.session-item:hover {
  background: #f5f7fa;
}

.session-item.active {
  background: #eef3ff;
}

.session-title {
  font-size: 13px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.session-meta {
  margin-top: 4px;
  font-size: 12px;
  color: var(--wenlv-muted);
}

.chat-panel {
  background: #fff;
  border-radius: 8px;
  display: flex;
  flex-direction: column;
  min-height: 0;
  padding: 20px 24px;
}

.chat-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding-bottom: 12px;
  border-bottom: 1px solid var(--wenlv-border);
}

.message-list {
  flex: 1;
  overflow-y: auto;
  padding: 16px 4px;
}

.message {
  display: flex;
  margin-bottom: 12px;
}

.message.user {
  justify-content: flex-end;
}

.message.assistant {
  justify-content: flex-start;
}

.bubble {
  max-width: 72%;
  padding: 10px 14px;
  border-radius: 8px;
  line-height: 1.6;
  white-space: pre-wrap;
  word-break: break-word;
  font-size: 14px;
}

.message.user .bubble {
  background: var(--wenlv-primary);
  color: #fff;
}

.message.assistant .bubble {
  background: #f5f7fa;
  color: var(--wenlv-text);
}

.typing {
  color: var(--wenlv-muted);
}

.composer {
  display: flex;
  gap: 12px;
  align-items: flex-end;
  padding-top: 12px;
  border-top: 1px solid var(--wenlv-border);
}
</style>