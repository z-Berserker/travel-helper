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
  color: #1f2329;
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
  color: #1f2329;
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
  color: #4e5969;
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
  background: #b6c2d2;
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
  color: #287dfa;
}

.md-tok.bold {
  font-weight: 600;
  color: #1f2329;
}
.md-tok.code {
  font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  font-size: 12px;
  background: #eef1f6;
  border-radius: 4px;
  padding: 1px 5px;
}
</style>
