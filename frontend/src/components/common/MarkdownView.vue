<template>
  <div class="md" :class="{ compact }">
    <template v-for="(b, i) in blocks" :key="i">
      <component
        :is="'h' + Math.min(b.level, 6)"
        v-if="b.type === 'heading'"
        class="md-head"
        :class="'md-head-' + b.level"
      >
        <span v-for="(t, j) in b.tokens" :key="j" class="md-tok" :class="{ bold: t.bold, code: t.code }">{{ t.text }}</span>
      </component>

      <ul v-else-if="b.type === 'list'" class="md-list" :class="{ ordered: b.ordered }">
        <li v-for="(item, j) in b.items" :key="j">
          <span v-for="(t, k) in item" :key="k" class="md-tok" :class="{ bold: t.bold, code: t.code }">{{ t.text }}</span>
        </li>
      </ul>

      <pre v-else-if="b.type === 'code'" class="md-code">{{ b.code }}</pre>

      <div v-else-if="b.type === 'table'" class="md-table-scroll">
        <table class="md-table">
          <thead>
            <tr>
              <th v-for="(c, j) in b.headers || []" :key="j">
                <span v-for="(t, k) in c" :key="k" class="md-tok" :class="{ bold: t.bold, code: t.code }">{{ t.text }}</span>
              </th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(row, ri) in b.rows || []" :key="ri">
              <td v-for="(c, ci) in row" :key="ci">
                <span v-for="(t, k) in c" :key="k" class="md-tok" :class="{ bold: t.bold, code: t.code }">{{ t.text }}</span>
              </td>
            </tr>
          </tbody>
        </table>
      </div>

      <p v-else class="md-p">
        <span v-for="(t, j) in b.tokens" :key="j" class="md-tok" :class="{ bold: t.bold, code: t.code }">{{ t.text }}</span>
      </p>
    </template>
  </div>
</template>

<script setup lang="ts">
import { computed } from 'vue'
import { parseBlocks } from '@/utils/markdown'

const props = withDefaults(defineProps<{ text?: string; compact?: boolean }>(), {
  text: '',
  compact: false,
})

const blocks = computed(() => parseBlocks(props.text))
</script>

<style scoped>
.md {
  font-size: 13px;
  line-height: 1.7;
  color: var(--wenlv-text);
  white-space: normal;
  word-break: break-word;
}
.md.compact {
  font-size: 12.5px;
  line-height: 1.65;
}
.md > :first-child {
  margin-top: 0;
}
.md > :last-child {
  margin-bottom: 0;
}

.md-head {
  font-weight: 600;
  color: var(--wenlv-text);
  margin: 14px 0 6px;
  line-height: 1.45;
}
.md-head-1,
.md-head-2 {
  font-size: 15px;
}
.md-head-3,
.md-head-4 {
  font-size: 14px;
}
.md-head-5,
.md-head-6 {
  font-size: 13px;
  color: var(--wenlv-muted);
}

.md-p {
  margin: 0 0 8px;
}

.md-list {
  margin: 4px 0 10px;
  padding-left: 0;
  list-style: none;
}
.md-list li {
  position: relative;
  padding-left: 16px;
  margin-bottom: 4px;
}
.md-list li::before {
  content: '';
  position: absolute;
  left: 4px;
  top: 0.68em;
  width: 5px;
  height: 5px;
  border-radius: 50%;
  background: var(--wenlv-muted);
}
.md-list.ordered {
  counter-reset: md-ol;
}
.md-list.ordered li {
  padding-left: 22px;
}
.md-list.ordered li::before {
  counter-increment: md-ol;
  content: counter(md-ol) '.';
  background: transparent;
  width: auto;
  height: auto;
  top: 0;
  left: 0;
  border-radius: 0;
  font-size: 12px;
  font-weight: 600;
  color: var(--wenlv-primary);
}

.md-tok.bold {
  font-weight: 600;
  color: var(--wenlv-text);
}
.md-tok.code {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12px;
  background: var(--wenlv-tag-bg);
  border-radius: 4px;
  padding: 1px 5px;
}

.md-table-scroll {
  overflow-x: auto;
  margin: 6px 0 12px;
}
.md-table {
  width: 100%;
  min-width: 460px;
  border-collapse: collapse;
  font-size: 12.5px;
  line-height: 1.5;
}
/* 首列（时间/项目）不换行，避免“08:3 0”这种竖排 */
.md-table th:first-child,
.md-table td:first-child {
  white-space: nowrap;
}
.md-table th,
.md-table td {
  border: 1px solid var(--wenlv-border);
  padding: 6px 9px;
  text-align: left;
  vertical-align: top;
}
.md-table th {
  background: var(--wenlv-soft-bg);
  font-weight: 600;
  color: var(--wenlv-text);
  white-space: nowrap;
}
.md-table td {
  color: var(--wenlv-text);
}

.md-code {
  margin: 6px 0 12px;
  padding: 10px 12px;
  background: var(--wenlv-soft-bg);
  border: 1px solid var(--wenlv-border-weak);
  border-radius: 8px;
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12px;
  line-height: 1.55;
  color: var(--wenlv-text);
  white-space: pre;
  overflow-x: auto;
}
</style>
