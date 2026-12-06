<template>
  <el-badge :value="unread" :max="99" :hidden="unread === 0" class="reminder-badge">
    <span class="reminder-bell" title="行程提醒" @click="goReminderCenter">🔔</span>
  </el-badge>
</template>

<script setup lang="ts">
import { onMounted, onUnmounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElNotification } from 'element-plus'
import {
  markNotificationRead,
  markPopupDone,
  pendingPopupNotifications,
  unreadNotificationCount
} from '@/api/reminder'

const router = useRouter()
const unread = ref(0)
let timer: number | undefined
let ticking = false

async function tick() {
  if (ticking) return
  ticking = true
  try {
    const countRes = await unreadNotificationCount()
    unread.value = countRes.data || 0

    const pending = await pendingPopupNotifications()
    const list = pending.data || []
    if (list.length) {
      // 只标记实际弹出的前 3 条，剩余通知下一轮继续弹出，避免被静默吞掉
      const shown = list.slice(0, 3)
      shown.forEach((item) => {
        ElNotification({
          title: item.title,
          message: item.content || '您有一条行程提醒，点击查看详情',
          type: 'warning',
          duration: 10000,
          position: 'top-right',
          onClick: () => {
            markNotificationRead(item.id).catch(() => {})
            router.push('/reminders?tab=notifications')
          }
        })
      })
      await markPopupDone(shown.map((item) => item.id))
      const refreshed = await unreadNotificationCount()
      unread.value = refreshed.data || 0
    }
  } catch {
    // 未登录或网络异常时静默，等待下一轮
  } finally {
    ticking = false
  }
}

function goReminderCenter() {
  router.push('/reminders?tab=notifications')
}

onMounted(() => {
  tick()
  timer = window.setInterval(tick, 20000)
})

onUnmounted(() => {
  if (timer) window.clearInterval(timer)
})
</script>

<style scoped>
.reminder-badge {
  display: inline-flex;
  align-items: center;
}

.reminder-bell {
  cursor: pointer;
  font-size: 18px;
  line-height: 1;
  filter: grayscale(0.15);
  transition: transform 0.15s;
}

.reminder-bell:hover {
  transform: scale(1.12);
}
</style>