<template>
  <div class="reminder-page">
    <div class="page-head">
      <div>
        <h1 class="page-title">行程提醒</h1>
        <p class="page-sub">出发提醒、每日行程、自定义提醒统一管理，到点自动在网页弹出通知</p>
      </div>
      <el-button type="primary" size="large" @click="openCreate">＋ 新建提醒</el-button>
    </div>

    <div class="stat-row">
      <div class="stat-card">
        <div class="stat-icon pending">⏰</div>
        <div>
          <div class="stat-value">{{ pendingCount }}</div>
          <div class="stat-label">待提醒</div>
        </div>
      </div>
      <div class="stat-card">
        <div class="stat-icon today">📅</div>
        <div>
          <div class="stat-value">{{ todayCount }}</div>
          <div class="stat-label">今日提醒</div>
        </div>
      </div>
      <div class="stat-card">
        <div class="stat-icon notice">🔔</div>
        <div>
          <div class="stat-value">{{ unreadCount }}</div>
          <div class="stat-label">未读通知</div>
        </div>
      </div>
    </div>

    <el-tabs v-model="activeTab" class="reminder-tabs">
      <el-tab-pane label="我的提醒" name="reminders">
        <el-table :data="reminders" class="reminder-table" :show-overflow-tooltip="true">
          <el-table-column label="提醒时间" width="170">
            <template #default="{ row }">
              <div class="time-cell">
                <span class="time-main">{{ formatDateTime(row.remindTime) }}</span>
                <span v-if="row.status === 'pending'" class="time-count">{{ countdown(row.remindTime) }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="提醒内容" min-width="220">
            <template #default="{ row }">
              <div class="title-cell">{{ row.title }}</div>
              <div v-if="row.content" class="content-cell">{{ row.content }}</div>
            </template>
          </el-table-column>
          <el-table-column label="类型" width="110">
            <template #default="{ row }">
              <el-tag size="small" :type="typeTagType(row.type)">{{ typeLabel(row.type) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="关联行程" width="180">
            <template #default="{ row }">
              <span class="trip-name">{{ row.tripTitle || '—' }}</span>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag size="small" :type="statusTagType(row.status)">{{ statusLabel(row.status) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="操作" width="200" align="right">
            <template #default="{ row }">
              <template v-if="row.status === 'pending'">
                <el-button link type="primary" @click="openEdit(row)">编辑</el-button>
                <el-button link type="warning" @click="doCancel(row)">取消</el-button>
              </template>
              <el-button v-if="row.status === 'cancelled'" link type="success" @click="doReactivate(row)">
                添加
              </el-button>
              <el-button link type="danger" @click="doDelete(row)">删除</el-button>
            </template>
          </el-table-column>
          <template #empty>
            <el-empty description="还没有提醒，点击右上角新建一个吧" :image-size="90" />
          </template>
        </el-table>
      </el-tab-pane>

      <el-tab-pane name="notifications">
        <template #label>
          <span class="tab-label">
            通知中心
            <el-badge v-if="unreadCount > 0" :value="unreadCount" :max="99" class="tab-badge" />
          </span>
        </template>
        <div class="notice-toolbar">
          <span class="notice-summary">共 {{ notifications.length }} 条通知，{{ unreadCount }} 条未读</span>
          <el-button :disabled="unreadCount === 0" size="small" @click="readAll">全部标为已读</el-button>
        </div>
        <div v-if="notifications.length" class="notice-list">
          <div
            v-for="item in notifications"
            :key="item.id"
            class="notice-item"
            :class="{ unread: item.readFlag === 0 }"
            @click="readOne(item)"
          >
            <span class="notice-dot" />
            <div class="notice-main">
              <div class="notice-title">{{ item.title }}</div>
              <div v-if="item.content" class="notice-content">{{ item.content }}</div>
              <div class="notice-meta">
                {{ item.tripTitle ? item.tripTitle + ' · ' : '' }}{{ formatDateTime(item.createTime) }}
              </div>
            </div>
            <el-tag size="small" :type="item.readFlag === 0 ? 'warning' : 'info'">
              {{ item.readFlag === 0 ? '未读' : '已读' }}
            </el-tag>
          </div>
        </div>
        <el-empty v-else description="暂无通知，提醒到点后会在这里出现" :image-size="90" />
      </el-tab-pane>
    </el-tabs>

    <ReminderDialog v-model="dialogVisible" :reminder="editing" @saved="loadAll" />
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, onUnmounted, ref, watch } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import {
  cancelReminder,
  deleteReminder,
  listNotifications,
  listReminders,
  markAllNotificationsRead,
  markNotificationRead,
  reactivateReminder,
  unreadNotificationCount,
  type TripReminder,
  type UserNotification
} from '@/api/reminder'
import ReminderDialog from '@/components/trip/ReminderDialog.vue'

const route = useRoute()
const activeTab = ref(route.query.tab === 'notifications' ? 'notifications' : 'reminders')

// 顶栏铃铛跳转时路由 query 变化、组件被复用，需要同步切换标签页
watch(
  () => route.query.tab,
  (tab) => {
    activeTab.value = tab === 'notifications' ? 'notifications' : 'reminders'
  }
)

const reminders = ref<TripReminder[]>([])
const notifications = ref<UserNotification[]>([])
const unreadCount = ref(0)
const dialogVisible = ref(false)
const editing = ref<TripReminder | null>(null)
let timer: number | undefined

const pendingCount = computed(() => reminders.value.filter((r) => r.status === 'pending').length)
const todayCount = computed(() => {
  const today = formatDate(new Date())
  return reminders.value.filter(
    (r) => r.status === 'pending' && r.remindTime && r.remindTime.slice(0, 10) === today
  ).length
})

const typeLabels: Record<string, string> = {
  TRIP_START: '出发提醒',
  ITINERARY: '每日行程',
  CUSTOM: '自定义'
}
const statusLabels: Record<string, string> = {
  pending: '待提醒',
  sent: '已提醒',
  cancelled: '已取消'
}

function typeLabel(type: string) {
  return typeLabels[type] || type
}
function statusLabel(status?: string) {
  return statusLabels[status || ''] || status || ''
}
function typeTagType(type: string) {
  if (type === 'TRIP_START') return 'danger'
  if (type === 'ITINERARY') return 'success'
  return 'info'
}
function statusTagType(status?: string) {
  if (status === 'pending') return 'warning'
  if (status === 'sent') return 'success'
  return 'info'
}

function formatDate(date: Date) {
  const y = date.getFullYear()
  const m = String(date.getMonth() + 1).padStart(2, '0')
  const d = String(date.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}`
}

function formatDateTime(value?: string) {
  if (!value) return '—'
  return value.replace('T', ' ').slice(0, 16)
}

function countdown(value?: string) {
  if (!value) return ''
  const diff = new Date(value).getTime() - Date.now()
  if (diff <= 0) return '已到时间'
  const minutes = Math.floor(diff / 60000)
  if (minutes < 60) return `${Math.max(minutes, 1)} 分钟后`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return `${hours} 小时后`
  return `${Math.floor(hours / 24)} 天后`
}

async function loadAll() {
  try {
    const [reminderRes, noticeRes, unreadRes] = await Promise.all([
      listReminders(),
      listNotifications(),
      unreadNotificationCount()
    ])
    reminders.value = reminderRes.data || []
    notifications.value = noticeRes.data || []
    unreadCount.value = unreadRes.data || 0
  } catch {
    // 请求拦截器已提示错误
  }
}

function openCreate() {
  editing.value = null
  dialogVisible.value = true
}

function openEdit(row: TripReminder) {
  editing.value = row
  dialogVisible.value = true
}

async function doCancel(row: TripReminder) {
  try {
    await ElMessageBox.confirm('取消后可以点击“添加”重新启用，确定取消这条提醒吗？', '取消提醒', {
      type: 'warning'
    })
  } catch {
    return
  }
  if (!row.id) return
  try {
    await cancelReminder(row.id)
    ElMessage.success('提醒已取消，可在操作列点击“添加”重新启用')
    await loadAll()
  } catch {
    // 请求拦截器已提示错误
  }
}

async function doReactivate(row: TripReminder) {
  if (!row.id) return
  const expired = !row.remindTime || new Date(row.remindTime).getTime() <= Date.now()
  if (expired) {
    ElMessage.info('提醒时间已过，请调整时间后重新添加')
    openEdit(row)
    return
  }
  try {
    await reactivateReminder(row.id)
    ElMessage.success('提醒已重新添加')
    await loadAll()
  } catch {
    // 请求拦截器已提示错误
  }
}

async function doDelete(row: TripReminder) {
  try {
    await ElMessageBox.confirm('删除后不可恢复，确定删除该提醒？', '删除提醒', { type: 'warning' })
  } catch {
    return
  }
  if (!row.id) return
  try {
    await deleteReminder(row.id)
    ElMessage.success('已删除')
    await loadAll()
  } catch {
    // 请求拦截器已提示错误
  }
}

async function readOne(item: UserNotification) {
  if (item.readFlag === 0) {
    await markNotificationRead(item.id)
    await loadAll()
  }
}

async function readAll() {
  await markAllNotificationsRead()
  ElMessage.success('已全部标为已读')
  await loadAll()
}

onMounted(() => {
  loadAll()
  timer = window.setInterval(loadAll, 30000)
})

onUnmounted(() => {
  if (timer) window.clearInterval(timer)
})
</script>

<style scoped>
.reminder-page {
  max-width: 1200px;
  margin: 0 auto;
}

.page-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  margin-bottom: 20px;
}

.page-title {
  margin: 0 0 6px;
  font-size: 24px;
  color: var(--wenlv-text);
}

.page-sub {
  margin: 0;
  font-size: 13px;
  color: var(--wenlv-muted);
}

.stat-row {
  display: flex;
  gap: 16px;
  margin-bottom: 20px;
}

.stat-card {
  flex: 1;
  display: flex;
  align-items: center;
  gap: 14px;
  background: var(--wenlv-card-bg);
  border-radius: 12px;
  padding: 18px 22px;
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.05);
}

.stat-icon {
  width: 44px;
  height: 44px;
  border-radius: 10px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
}

.stat-icon.pending {
  background: color-mix(in srgb, #e6a23c 16%, var(--wenlv-card-bg));
}

.stat-icon.today {
  background: var(--wenlv-primary-soft);
}

.stat-icon.notice {
  background: color-mix(in srgb, #722ed1 14%, var(--wenlv-card-bg));
}

.stat-value {
  font-size: 24px;
  font-weight: 700;
  color: var(--wenlv-text);
  line-height: 1.2;
}

.stat-label {
  font-size: 12px;
  color: var(--wenlv-muted);
}

.reminder-tabs {
  background: var(--wenlv-card-bg);
  border-radius: 12px;
  padding: 8px 20px 20px;
  box-shadow: 0 2px 10px rgba(0, 0, 0, 0.05);
}

.time-cell {
  display: flex;
  flex-direction: column;
  gap: 2px;
}

.time-main {
  color: var(--wenlv-text);
  font-size: 13px;
}

.time-count {
  color: #fa8c16;
  font-size: 12px;
}

.title-cell {
  color: var(--wenlv-text);
  font-weight: 500;
}

.content-cell {
  color: var(--wenlv-muted);
  font-size: 12px;
  margin-top: 2px;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}

.trip-name {
  color: var(--wenlv-muted);
  font-size: 13px;
}

.tab-label {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.notice-toolbar {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 8px;
}

.notice-summary {
  font-size: 13px;
  color: var(--wenlv-muted);
}

.notice-list {
  display: flex;
  flex-direction: column;
}

.notice-item {
  display: flex;
  align-items: flex-start;
  gap: 12px;
  padding: 14px 12px;
  border-bottom: 1px solid #f0f0f0;
  cursor: pointer;
  border-radius: 8px;
  transition: background 0.15s;
}

.notice-item:hover {
  background: var(--wenlv-soft-bg);
}

.notice-item.unread {
  background: color-mix(in srgb, #e6a23c 12%, var(--wenlv-card-bg));
}

.notice-dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: transparent;
  margin-top: 6px;
  flex-shrink: 0;
}

.notice-item.unread .notice-dot {
  background: #fa8c16;
}

.notice-main {
  flex: 1;
  min-width: 0;
}

.notice-title {
  font-size: 14px;
  font-weight: 600;
  color: var(--wenlv-text);
}

.notice-content {
  font-size: 13px;
  color: var(--wenlv-muted);
  margin-top: 4px;
  line-height: 1.5;
}

.notice-meta {
  font-size: 12px;
  color: var(--wenlv-muted);
  margin-top: 6px;
}
</style>