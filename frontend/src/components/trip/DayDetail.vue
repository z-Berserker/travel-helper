<template>
  <div class="day-detail-body">
    <div v-if="day?.title" class="dd-title">{{ day.title }}</div>

    <div v-if="day?.items.length" class="dd-items">
      <div v-for="(it, i) in day.items" :key="i" class="dd-item">
        <span class="dd-icon">{{ itemIcon(it.label) }}</span>
        <div class="dd-main">
          <span class="dd-label">{{ it.label }}</span>
          <p class="dd-text">{{ it.text }}</p>
        </div>
      </div>
    </div>

    <p v-for="(n, i) in day?.notes || []" :key="'n' + i" class="dd-note">{{ n }}</p>

    <div v-if="!day || (!day.items.length && !day.notes.length)" class="dd-empty">暂无内容</div>
  </div>
</template>

<script setup lang="ts">
import { itemIcon, type ItineraryDay } from '@/utils/markdown'

defineProps<{ day?: ItineraryDay | null }>()
</script>

<style scoped>
.day-detail-body {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.dd-title {
  font-size: 14px;
  font-weight: 600;
  color: #1f2329;
  line-height: 1.5;
  padding-bottom: 2px;
}

.dd-items {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.dd-item {
  display: flex;
  gap: 10px;
  background: #f7f9fc;
  border-radius: 10px;
  padding: 10px 12px;
}

.dd-icon {
  flex-shrink: 0;
  width: 24px;
  height: 24px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 14px;
  background: #eaf1ff;
  border-radius: 7px;
}

.dd-main {
  flex: 1;
  min-width: 0;
}

.dd-label {
  display: inline-block;
  font-size: 12px;
  font-weight: 600;
  color: #287dfa;
  margin-bottom: 2px;
}

.dd-text {
  margin: 0;
  font-size: 13px;
  line-height: 1.65;
  color: #37474f;
  word-break: break-word;
}

.dd-note {
  margin: 0;
  font-size: 13px;
  line-height: 1.65;
  color: #4e5969;
  white-space: pre-wrap;
  word-break: break-word;
}

.dd-empty {
  font-size: 13px;
  color: #a9b1bb;
  padding: 8px 0;
}
</style>
