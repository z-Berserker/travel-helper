<template>
  <div class="reminder-wrap">
    <el-badge :value="unread" :max="99" :hidden="unread === 0" class="reminder-badge">
      <span class="reminder-bell" title="行程提醒" @click="goReminderCenter">🔔</span>
    </el-badge>
    <span class="sound-toggle" :title="soundMuted ? '开启提示音' : '关闭提示音'" @click="toggleMute">
      {{ soundMuted ? '🔇' : '🔊' }}
    </span>
  </div>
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
import { playReminderChime, isSoundMuted, setSoundMuted } from '@/utils/sound'

const router = useRouter()
const unread = ref(0)
const soundMuted = ref(isSoundMuted())
let timer: number | undefined
let ticking = false

function toggleMute() {
  soundMuted.value = !soundMuted.value
  setSoundMuted(soundMuted.value)
}

async function tick() {
  if (ticking) return
  ticking = true
  try {
    const countRes = await unreadNotificationCount()
    unread.value = countRes.data || 0

    const pending = await pendingPopupNotifications()
    const list = pending.data || []
    if (list.length) {
      // 弹窗出现时播放「叮-咚」提示音（可点 🔇 关闭）
      playReminderChime()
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
.reminder-wrap {
  display: inline-flex;
  align-items: center;
  gap: 6px;
}

.sound-toggle {
  cursor: pointer;
  font-size: 15px;
  line-height: 1;
  opacity: 0.75;
  transition: transform 0.15s, opacity 0.15s;
}

.sound-toggle:hover {
  opacity: 1;
  transform: scale(1.1);
}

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