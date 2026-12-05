<template>
  <div class="trip-page">
    <!-- 左侧：行程列表/创建 -->
    <div class="left-panel">
      <el-card>
        <template #header><span class="card-title">🗺️ 我的行程</span></template>
        <el-button type="primary" @click="showCreate = true" style="width:100%;margin-bottom:12px">+ 创建新行程</el-button>
        <div v-for="t in myTripList" :key="t.id" class="trip-item" :class="{active: currentTrip?.id === t.id}" @click="loadTrip(t.id)">
          <div class="trip-info">
            <div class="trip-name">{{ t.title }}</div>
            <div class="trip-meta">{{ t.city || '未定' }} · {{ statusLabel(t.status) }}</div>
            <div class="share-code">分享码: {{ t.shareCode }}</div>
          </div>
          <el-button type="danger" size="small" text class="trip-delete" @click.stop="doDeleteTrip(t.id)">删除</el-button>
        </div>
        <el-empty v-if="!myTripList.length" description="暂无行程" />
      </el-card>

      <!-- 加入行程 -->
      <el-card style="margin-top:12px">
        <template #header><span class="card-title">🔗 加入行程</span></template>
        <el-input v-model="joinCode" placeholder="输入分享码" />
        <div class="join-actions">
          <el-button @click="doJoin" style="flex:1">加入</el-button>
          <el-button @click="joinCode = ''">重置</el-button>
        </div>
      </el-card>
    </div>

    <!-- 右侧：行程详情/协作 -->
    <div class="right-panel" v-if="currentTrip">
      <el-card>
        <template #header>
          <div class="trip-header">
            <span class="card-title">{{ currentTrip.title }}</span>
            <el-tag>{{ statusLabel(currentTrip.status) }}</el-tag>
            <el-button type="primary" size="small" @click="copyShareLink">复制分享链接</el-button>
          </div>
        </template>

        <!-- 成员列表 -->
        <div class="members-section">
          <span class="section-label">👥 成员 ({{ members.length }})</span>
          <el-tag v-for="m in members" :key="m.id" :type="m.role === 'creator' ? 'warning' : 'info'" style="margin:4px">
            {{ m.userName }}{{ m.role === 'creator' ? ' 👑' : '' }}
          </el-tag>
        </div>

        <!-- 添加候选景点 -->
        <div class="add-item-section">
          <el-input v-model="newItemName" placeholder="景点名称" style="width:200px" />
          <span class="input-label">第几天</span>
          <el-input-number v-model="newItemDay" :min="1" :max="10" style="width:90px" />
          <span class="input-label">预估费用(元)</span>
          <el-input-number v-model="newItemCost" :min="0" style="width:110px" />
          <el-button type="primary" @click="doAddItem">添加候选</el-button>
        </div>

        <!-- 候选景点+投票 -->
        <div class="items-section">
          <div class="items-title">
            <h4>📋 候选景点投票</h4>
            <el-button type="warning" size="small" @click="doResetVotes">重置投票</el-button>
          </div>
          <div v-for="item in tripItems" :key="item.id" class="item-row">
            <div class="item-info">
              <span class="item-day">Day{{ item.day }}</span>
              <span class="item-name">{{ item.name }}</span>
              <span class="item-cost" v-if="item.estimatedCost">¥{{ item.estimatedCost }}</span>
              <span class="item-proposer">由 {{ item.proposedBy }} 提议</span>
            </div>
            <div class="vote-actions">
              <el-button :type="hasVoted(item.id, 'up') ? 'success' : 'default'" size="small" @click="doVote(item.id, 'up')">
                👍 {{ voteStats[item.id]?.up || 0 }}
              </el-button>
              <el-button :type="hasVoted(item.id, 'down') ? 'danger' : 'default'" size="small" @click="doVote(item.id, 'down')">
                👎 {{ voteStats[item.id]?.down || 0 }}
              </el-button>
              <el-button type="danger" size="small" text @click="doDeleteItem(item.id)">删除</el-button>
            </div>
          </div>
        </div>

        <!-- 共识推荐 -->
        <div class="consensus-section">
          <el-button type="success" @click="loadConsensus">🎯 查看共识推荐</el-button>
          <div v-if="consensusList.length" class="consensus-result">
            <el-alert type="success" :closable="false" title="全员同意的景点">
              <div v-for="c in consensusList" :key="c.id">✅ Day{{ c.day }} - {{ c.name }}</div>
            </el-alert>
          </div>
        </div>

        <!-- 聊天区 -->
        <div class="chat-section">
          <h4>💬 行程讨论</h4>
          <div class="chat-messages" ref="chatBox">
            <div v-for="msg in chatList" :key="msg.id" class="chat-msg">
              <span class="chat-user">{{ msg.userName }}:</span>
              <span class="chat-text">{{ msg.message }}</span>
            </div>
          </div>
          <div class="chat-input">
            <el-input v-model="chatMessage" placeholder="输入消息..." @keyup.enter="doSendChat" />
            <el-button type="primary" @click="doSendChat">发送</el-button>
          </div>
        </div>
      </el-card>
    </div>
    <div class="right-panel" v-else>
      <el-empty description="选择或创建一个行程开始协作" />
    </div>

    <!-- 创建行程对话框 -->
    <el-dialog v-model="showCreate" title="创建新行程" width="500px">
      <el-form label-width="80px">
        <el-form-item label="标题"><el-input v-model="createForm.title" /></el-form-item>
        <el-form-item label="城市">
          <el-select v-model="createForm.city" filterable placeholder="选择或搜索城市" style="width:100%">
            <el-option v-for="c in cityOptions" :key="c" :label="c" :value="c" />
          </el-select>
        </el-form-item>
        <el-form-item label="描述"><el-input v-model="createForm.description" type="textarea" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showCreate = false">取消</el-button>
        <el-button @click="resetCreateForm">重置</el-button>
        <el-button type="primary" @click="doCreate">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { createTrip, getTripDetail, myTrips, joinTrip, addItem, vote, sendChat, getChatHistory, getConsensus, deleteTrip, deleteItem, resetVotes, type Trip, type TripItem, type TripChat } from '@/api/trip'

const userName = ref(localStorage.getItem('wenlv_user') ? JSON.parse(localStorage.getItem('wenlv_user')!).nickname || '匿名用户' : '匿名用户')

// 城市下拉选项（17个旅游城市，支持搜索过滤）
const cityOptions = ['北京', '上海', '广州', '深圳', '杭州', '南京', '苏州', '成都', '重庆', '西安', '昆明', '厦门', '青岛', '三亚', '丽江', '大理', '桂林']

const statusLabels: Record<string, string> = { planning: '规划中', ongoing: '进行中', finished: '已结束', cancelled: '已取消' }
function statusLabel(s: string) { return statusLabels[s] || s }

const myTripList = ref<Trip[]>([])
const currentTrip = ref<Trip | null>(null)
const members = ref<any[]>([])
const tripItems = ref<TripItem[]>([])
const voteStats = ref<Record<number, { up: number; down: number; voters: string[] }>>({})
const chatList = ref<TripChat[]>([])
const consensusList = ref<TripItem[]>([])

const showCreate = ref(false)
const createForm = ref({ title: '', city: '', description: '' })
const joinCode = ref('')
const newItemName = ref('')
const newItemDay = ref(1)
const newItemCost = ref(0)
const chatMessage = ref('')
const chatBox = ref<HTMLElement>()

async function loadMyTrips() {
  const res = await myTrips(userName.value)
  myTripList.value = res.data || []
}

async function loadTrip(id: number) {
  const res = await getTripDetail(id)
  currentTrip.value = res.data.trip
  members.value = res.data.members
  tripItems.value = res.data.items
  voteStats.value = res.data.voteStats
  const chatRes = await getChatHistory(id)
  chatList.value = chatRes.data || []
}

async function doCreate() {
  const res = await createTrip({ ...createForm.value, creatorName: userName.value, creatorId: 0 })
  ElMessage.success('行程已创建')
  showCreate.value = false
  await loadMyTrips()
  await loadTrip(res.data.id)
}

async function doJoin() {
  if (!joinCode.value) return
  const res = await joinTrip(joinCode.value, userName.value)
  ElMessage.success('已加入行程')
  await loadMyTrips()
  await loadTrip(res.data.id)
}

async function doAddItem() {
  if (!currentTrip.value || !newItemName.value) return
  await addItem(currentTrip.value.id, { name: newItemName.value, day: newItemDay.value, estimatedCost: newItemCost.value, proposedBy: userName.value })
  newItemName.value = ''
  await loadTrip(currentTrip.value.id)
}

function hasVoted(itemId: number, type: string): boolean {
  const stat = voteStats.value[itemId]
  return stat?.voters?.includes(userName.value) && type === 'up'
}

async function doVote(itemId: number, voteType: string) {
  if (!currentTrip.value) return
  try {
    await vote(currentTrip.value.id, { itemId, userName: userName.value, voteType })
    await loadTrip(currentTrip.value.id)
  } catch (e) {
    ElMessage.error('投票失败')
  }
}

async function doSendChat() {
  if (!currentTrip.value || !chatMessage.value) return
  await sendChat(currentTrip.value.id, userName.value, chatMessage.value)
  chatMessage.value = ''
  const res = await getChatHistory(currentTrip.value.id)
  chatList.value = res.data || []
}

async function loadConsensus() {
  if (!currentTrip.value) return
  try {
    const res = await getConsensus(currentTrip.value.id)
    consensusList.value = res.data || []
    if (consensusList.value.length === 0) {
      ElMessage.info('暂无共识景点，请先对所有候选景点投票赞成')
    } else {
      ElMessage.success(`找到 ${consensusList.value.length} 个共识景点！`)
    }
  } catch (e) {
    ElMessage.error('获取共识推荐失败')
  }
}

function copyShareLink() {
  if (!currentTrip.value) return
  const link = `${window.location.origin}/trips/${currentTrip.value.id}?code=${currentTrip.value.shareCode}`
  navigator.clipboard.writeText(link)
  ElMessage.success('分享链接已复制')
}

async function doDeleteTrip(id: number) {
  try {
    await ElMessageBox.confirm('确定删除该行程？将同时清除其成员、候选景点、投票和聊天记录，此操作不可恢复。', '删除行程', { type: 'warning' })
  } catch { return }
  await deleteTrip(id)
  ElMessage.success('行程已删除')
  if (currentTrip.value?.id === id) {
    currentTrip.value = null
    members.value = []
    tripItems.value = []
    voteStats.value = {}
    chatList.value = []
    consensusList.value = []
  }
  await loadMyTrips()
}

async function doDeleteItem(itemId: number) {
  if (!currentTrip.value) return
  try {
    await ElMessageBox.confirm('确定删除该候选景点？其投票记录将一并清除。', '删除候选景点', { type: 'warning' })
  } catch { return }
  await deleteItem(currentTrip.value.id, itemId)
  ElMessage.success('已删除')
  await loadTrip(currentTrip.value.id)
}

async function doResetVotes() {
  if (!currentTrip.value) return
  try {
    await ElMessageBox.confirm('确定清空当前行程的全部投票记录？此操作不可恢复。', '重置投票', { type: 'warning' })
  } catch { return }
  await resetVotes(currentTrip.value.id)
  ElMessage.success('投票已重置')
  await loadTrip(currentTrip.value.id)
}

function resetCreateForm() {
  createForm.value = { title: '', city: '', description: '' }
}

onMounted(() => loadMyTrips())
</script>

<style scoped>
.trip-page { display: flex; gap: 16px; }
.left-panel { width: 300px; flex-shrink: 0; }
.right-panel { flex: 1; }
.card-title { font-weight: bold; }
.trip-item { padding: 8px; border-radius: 4px; cursor: pointer; margin-bottom: 4px; display: flex; align-items: center; justify-content: space-between; }
.trip-info { flex: 1; min-width: 0; }
.trip-delete { flex-shrink: 0; margin-left: 8px; }
.join-actions { display: flex; gap: 8px; margin-top: 8px; }
.items-title { display: flex; align-items: center; justify-content: space-between; }
.trip-item:hover { background: #f5f7fa; }
.trip-item.active { background: #ecf5ff; }
.trip-name { font-weight: 500; }
.trip-meta { font-size: 12px; color: #999; }
.share-code { font-size: 11px; color: #ccc; }
.trip-header { display: flex; align-items: center; gap: 8px; }
.members-section { margin: 12px 0; }
.section-label { font-weight: 500; margin-right: 8px; }
.add-item-section { display: flex; align-items: center; gap: 4px; margin: 12px 0; }
.input-label { font-size: 13px; color: #606266; margin: 0 4px; white-space: nowrap; }
.items-section { margin: 16px 0; }
.item-row { display: flex; justify-content: space-between; align-items: center; padding: 8px; border-bottom: 1px solid #f0f0f0; }
.item-day { background: #409eff; color: white; padding: 2px 6px; border-radius: 4px; font-size: 12px; margin-right: 8px; }
.item-name { font-weight: 500; }
.item-cost { color: #f56c6c; margin-left: 8px; }
.item-proposer { color: #999; font-size: 12px; margin-left: 8px; }
.vote-actions { display: flex; gap: 4px; }
.consensus-section { margin: 16px 0; }
.chat-section { margin-top: 16px; }
.chat-messages { height: 200px; overflow-y: auto; border: 1px solid #ebeef5; border-radius: 4px; padding: 8px; }
.chat-msg { margin-bottom: 4px; }
.chat-user { font-weight: 500; color: #409eff; margin-right: 4px; }
.chat-input { display: flex; gap: 8px; margin-top: 8px; }
</style>
