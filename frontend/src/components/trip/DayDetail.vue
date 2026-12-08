<template>
  <div class="day-detail-body">
    <div v-if="day?.title" class="dd-title">{{ day.title }}</div>

    <!-- AI 时间表：时间 | 安排 | 亮点/拍照 | 避坑 -->
    <div v-if="scheduleRows.length" class="dd-table-wrap">
      <table class="dd-table">
        <thead>
          <tr>
            <th class="col-time">时间</th>
            <th class="col-plan">安排</th>
            <th class="col-highlight">亮点 / 拍照</th>
            <th class="col-tip">避坑</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(row, i) in scheduleRows" :key="'r' + i">
            <td class="col-time">{{ row[0] }}</td>
            <td class="col-plan">{{ row[1] }}</td>
            <td class="col-highlight">{{ row[2] || '-' }}</td>
            <td class="col-tip">{{ row[3] || '-' }}</td>
          </tr>
        </tbody>
      </table>
    </div>

    <div v-if="plainItems.length" class="dd-items">
      <div v-for="(it, i) in plainItems" :key="'i' + i" class="dd-item">
        <span class="dd-icon">{{ itemIcon(it.label) }}</span>
        <div class="dd-main">
          <span class="dd-label">{{ it.label }}</span>
          <p class="dd-text">{{ it.text }}</p>
        </div>
      </div>
    </div>

    <p v-for="(n, i) in plainNotes" :key="'n' + i" class="dd-note">{{ n }}</p>

    <div v-if="!day || (!scheduleRows.length && !plainItems.length && !plainNotes.length)" class="dd-empty">暂无内容</div>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { itemIcon, type ItineraryDay } from '@/utils/markdown'

const props = defineProps<{ day?: ItineraryDay | null }>()

/** 时间段正则：08:30-09:30 / 08:30 / Day1 09:00-11:00 等 */
const TIME_RE = /^\d{1,2}[:：]\d{2}(\s*[-–~至到]\s*\d{1,2}[:：]\d{2})?$/

/**
 * 把 AI 输出的表格行（parseItinerary 降级为 "a · b · c · d"）还原成四列时间表。
 * 条件：至少 3 段，且第一段形如时间。
 */
const scheduleRows = computed<string[][]>(() => {
  const rows: string[][] = []
  const sources = [
    ...(props.day?.items || []).map((i) => `${i.label} · ${i.text}`),
    ...(props.day?.notes || [])
  ]
  for (const line of sources) {
    const cells = line.split(' · ').map((s) => s.trim()).filter(Boolean)
    if (cells.length >= 3 && TIME_RE.test(cells[0])) {
      rows.push(cells.slice(0, 4))
    }
  }
  return rows
})

/** 非时间表的常规条目（住宿 / 必吃 / 费用等） */
const plainItems = computed(() => {
  return (props.day?.items || []).filter((i) => {
    const cells = [i.label, ...i.text.split(' · ')]
    return !(cells.length >= 4 && TIME_RE.test(i.label))
  })
})

/** 非时间表的正文段落 */
const plainNotes = computed(() => {
  return (props.day?.notes || []).filter((n) => {
    const cells = n.split(' · ').filter(Boolean)
    return !(cells.length >= 3 && TIME_RE.test(cells[0]))
  })
})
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
  color: var(--wenlv-text);
  line-height: 1.5;
  padding-bottom: 2px;
}

/* ---- AI 时间表 ---- */
.dd-table-wrap {
  overflow-x: hidden;
  border: 1px solid #e9eef6;
  border-radius: 10px;
  background: var(--wenlv-card-bg);
}

/* fixed 布局 + 100% 宽：四列按比例收窄并折行，窄面板内不再横向溢出 */
.dd-table {
  width: 100%;
  table-layout: fixed;
  border-collapse: collapse;
  font-size: 12.5px;
}

.dd-table th {
  background: var(--wenlv-soft-bg);
  color: var(--wenlv-muted);
  font-weight: 600;
  text-align: left;
  padding: 8px 8px;
  border-bottom: 1px solid #e9eef6;
  white-space: nowrap;
}

.dd-table td {
  padding: 8px 8px;
  border-bottom: 1px solid #f3f6fa;
  color: var(--wenlv-text);
  line-height: 1.5;
  vertical-align: top;
  word-break: break-word;
  overflow-wrap: anywhere;
}

.dd-table tr:last-child td { border-bottom: none; }

.dd-table .col-time { width: 78px; color: var(--wenlv-primary); font-weight: 600; white-space: nowrap; }
.dd-table .col-plan { width: 34%; }
.dd-table .col-highlight { width: auto; }
.dd-table .col-tip { width: 30%; color: #8a6d3b; }

.dd-items {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.dd-item {
  display: flex;
  gap: 10px;
  background: var(--wenlv-soft-bg);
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
  color: var(--wenlv-primary);
  margin-bottom: 2px;
}

.dd-text {
  margin: 0;
  font-size: 13px;
  line-height: 1.65;
  color: var(--wenlv-text);
  word-break: break-word;
}

.dd-note {
  margin: 0;
  font-size: 13px;
  line-height: 1.65;
  color: var(--wenlv-muted);
  white-space: pre-wrap;
  word-break: break-word;
}

.dd-empty {
  font-size: 13px;
  color: var(--wenlv-muted);
  padding: 8px 0;
}
</style>
