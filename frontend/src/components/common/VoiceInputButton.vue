<template>
  <button
    type="button"
    class="voice-input-btn"
    :class="{ listening }"
    :title="listening ? '停止语音输入' : '语音输入'"
    :disabled="disabled"
    @click="toggle"
  >
    {{ listening ? '⏹' : '🎤' }}
  </button>
</template>

<script setup lang="ts">
/**
 * 可复用语音输入按钮：点击开始识别（中文），说完自动把最终文本 emit 给父组件。
 * 中间结果也会实时 emit（interim 事件），供父组件在输入框中回显。
 * 用于所有 AI 对话输入框（AI 伴游 / 协作行程问 AI / 规划页 AI 问答）。
 */
import { onBeforeUnmount, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { createRecognizer, getSpeechSupport } from '@/utils/speech'

defineProps<{ disabled?: boolean }>()
const emit = defineEmits<{
  (e: 'result', text: string): void
  (e: 'interim', text: string): void
}>()

const support = getSpeechSupport()
const listening = ref(false)
let handle: ReturnType<typeof createRecognizer> | null = null

function stopInternal() {
  handle?.stop()
  listening.value = false
}

function toggle() {
  if (listening.value) {
    stopInternal()
    return
  }
  if (!support.stt) {
    ElMessage.warning('当前浏览器不支持语音识别（推荐 Chrome / Edge）')
    return
  }
  handle?.stop()
  handle = createRecognizer({
    onStart: () => { listening.value = true },
    onResult: (text, isFinal) => {
      if (isFinal) {
        const t = text.trim()
        if (t) emit('result', t)
        stopInternal()
      } else {
        emit('interim', text)
      }
    },
    onEnd: () => { listening.value = false },
    onError: (error) => {
      listening.value = false
      const msg = error === 'not-allowed'
        ? '麦克风权限被拒绝，请在浏览器中允许麦克风'
        : `语音识别失败：${error}`
      ElMessage.warning(msg)
    }
  })
  handle.start()
}

onBeforeUnmount(() => handle?.stop())
</script>

<style scoped>
.voice-input-btn {
  flex-shrink: 0;
  width: 36px;
  height: 36px;
  border: 1px solid var(--wenlv-border, #dfe9e5);
  border-radius: 8px;
  background: var(--wenlv-card-bg, #fff);
  font-size: 15px;
  cursor: pointer;
  line-height: 1;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  transition: transform .15s, box-shadow .15s;
}
.voice-input-btn:hover { border-color: var(--wenlv-primary, #0f9d8c); }
.voice-input-btn.listening {
  border-color: #f56c6c;
  color: #f56c6c;
  animation: voice-pulse 1.2s infinite;
}
@keyframes voice-pulse {
  0%, 100% { box-shadow: 0 0 0 0 rgba(245, 108, 108, 0.35); }
  50% { box-shadow: 0 0 0 6px rgba(245, 108, 108, 0.12); }
}
</style>
