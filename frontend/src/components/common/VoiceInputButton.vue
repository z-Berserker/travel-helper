<template>
  <span class="voice-input-group">
    <button
      type="button"
      class="voice-lang-btn"
      :title="t('voice.tip', { lang: voiceLang === 'zh-CN' ? t('voice.langZh') : t('voice.langEn') })"
      :disabled="listening || disabled"
      @click="toggleLang"
    >
      {{ voiceLang === 'zh-CN' ? '中' : 'EN' }}
    </button>
    <button
      type="button"
      class="voice-input-btn"
      :class="{ listening }"
      :title="listening ? t('voice.stop') : t('voice.start')"
      :disabled="disabled"
      @click="toggle"
    >
      {{ listening ? '⏹' : '🎤' }}
    </button>
  </span>
</template>

<script setup lang="ts">
/**
 * 可复用语音输入按钮：点击开始识别，说完自动把最终文本 emit 给父组件。
 * 中间结果也会实时 emit（interim 事件），供父组件在输入框中回显。
 * 支持中/英双语识别：通过左侧小按钮切换（持久化到 localStorage），
 * 识别语言独立于界面语言，可自由组合。
 */
import { onBeforeUnmount, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { createRecognizer, getSpeechSupport } from '@/utils/speech'

defineProps<{ disabled?: boolean }>()
const emit = defineEmits<{
  (e: 'result', text: string): void
  (e: 'interim', text: string): void
}>()

const { t } = useI18n()
const support = getSpeechSupport()
const listening = ref(false)
const VOICE_LANG_KEY = 'wenlv-voice-lang'
const saved = (() => {
  try {
    return localStorage.getItem(VOICE_LANG_KEY)
  } catch {
    return null
  }
})()
const voiceLang = ref<'zh-CN' | 'en-US'>(saved === 'en-US' ? 'en-US' : 'zh-CN')
let handle: ReturnType<typeof createRecognizer> | null = null

function toggleLang() {
  voiceLang.value = voiceLang.value === 'zh-CN' ? 'en-US' : 'zh-CN'
  try {
    localStorage.setItem(VOICE_LANG_KEY, voiceLang.value)
  } catch {
    /* 忽略 */
  }
}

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
    ElMessage.warning(t('voice.unsupported'))
    return
  }
  handle?.stop()
  handle = createRecognizer({
    lang: voiceLang.value,
    onStart: () => { listening.value = true },
    onResult: (text, isFinal) => {
      if (isFinal) {
        const t2 = text.trim()
        if (t2) emit('result', t2)
        stopInternal()
      } else {
        emit('interim', text)
      }
    },
    onEnd: () => { listening.value = false },
    onError: (error) => {
      listening.value = false
      const msg = error === 'not-allowed'
        ? t('voice.micDenied')
        : t('voice.failed', { error })
      ElMessage.warning(msg)
    }
  })
  handle.start()
}

onBeforeUnmount(() => handle?.stop())
</script>

<style scoped>
.voice-input-group {
  display: inline-flex;
  gap: 6px;
  flex-shrink: 0;
  align-items: center;
}
.voice-lang-btn {
  width: 30px;
  height: 36px;
  border: 1px solid var(--wenlv-border, #dfe9e5);
  border-radius: 8px;
  background: var(--wenlv-card-bg, #fff);
  font-size: 12px;
  font-weight: 600;
  cursor: pointer;
  color: var(--wenlv-primary, #0f9d8c);
  transition: border-color .15s;
}
.voice-lang-btn:hover { border-color: var(--wenlv-primary, #0f9d8c); }
.voice-lang-btn:disabled { opacity: .5; cursor: not-allowed; }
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
