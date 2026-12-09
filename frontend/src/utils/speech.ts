/**
 * 浏览器语音能力封装：TTS（speechSynthesis）+ STT（SpeechRecognition）。
 * 优先使用浏览器原生能力，无需额外服务；不支持时前端给出降级提示。
 */

export interface SpeechSupport {
  tts: boolean
  stt: boolean
  geolocation: boolean
}

export function getSpeechSupport(): SpeechSupport {
  if (typeof window === 'undefined') {
    return { tts: false, stt: false, geolocation: false }
  }
  return {
    tts: 'speechSynthesis' in window,
    stt: Boolean((window as unknown as Record<string, unknown>).SpeechRecognition
      || (window as unknown as Record<string, unknown>).webkitSpeechRecognition),
    geolocation: 'geolocation' in navigator
  }
}

let cachedVoice: SpeechSynthesisVoice | null = null

/** 挑选中文语音（优先微软/谷歌等高质量语音） */
function pickChineseVoice(): SpeechSynthesisVoice | null {
  if (cachedVoice) {
    return cachedVoice
  }
  const voices = window.speechSynthesis.getVoices()
  const chinese = voices.filter(
    (voice) => /^zh([-_]|$)/i.test(voice.lang) || /chinese|中文|普通话|国語/i.test(voice.name)
  )
  const preferred = chinese.find((voice) =>
    /xiaoxiao|xiaoyi|huihui|tingting|yaoyao|google|natural/i.test(voice.name)
  )
  cachedVoice = preferred || chinese[0] || null
  return cachedVoice
}

// 语音列表可能异步加载，提前触发一次
if (typeof window !== 'undefined' && 'speechSynthesis' in window) {
  window.speechSynthesis.getVoices()
  window.speechSynthesis.addEventListener?.('voiceschanged', () => {
    cachedVoice = null
  })
}

export interface SpeakOptions {
  rate?: number
  pitch?: number
  onStart?: () => void
  onEnd?: () => void
  onError?: (error: string) => void
}

/** 朗读文本，返回是否成功发起 */
export function speak(text: string, options: SpeakOptions = {}): boolean {
  if (!('speechSynthesis' in window) || !text.trim()) {
    return false
  }
  window.speechSynthesis.cancel()
  const utterance = new SpeechSynthesisUtterance(text)
  utterance.lang = 'zh-CN'
  utterance.rate = options.rate ?? 1.02
  utterance.pitch = options.pitch ?? 1
  const voice = pickChineseVoice()
  if (voice) {
    utterance.voice = voice
  }
  utterance.onstart = () => options.onStart?.()
  utterance.onend = () => options.onEnd?.()
  utterance.onerror = (event) => options.onError?.(event.error || 'speech-error')
  window.speechSynthesis.speak(utterance)
  return true
}

export function stopSpeaking(): void {
  if ('speechSynthesis' in window) {
    window.speechSynthesis.cancel()
  }
}

export function isSpeaking(): boolean {
  return 'speechSynthesis' in window && window.speechSynthesis.speaking
}

export interface RecognizeHandlers {
  /** 识别语言，如 zh-CN / en-US，默认 zh-CN */
  lang?: string
  onStart?: () => void
  onResult: (text: string, isFinal: boolean) => void
  onEnd?: () => void
  onError?: (error: string) => void
}

export interface RecognizerHandle {
  supported: boolean
  start: () => void
  stop: () => void
}

interface SpeechRecognitionLike {
  lang: string
  continuous: boolean
  interimResults: boolean
  onstart: (() => void) | null
  onresult: ((event: SpeechRecognitionResultLike) => void) | null
  onerror: ((event: { error?: string }) => void) | null
  onend: (() => void) | null
  start: () => void
  stop: () => void
}

interface SpeechRecognitionResultLike {
  resultIndex: number
  results: ArrayLike<ArrayLike<{ transcript: string }> & { isFinal: boolean }>
}

type SpeechRecognitionCtor = new () => SpeechRecognitionLike

/** 创建语音识别器（每次调用创建新实例），lang 支持中/英切换 */
export function createRecognizer(handlers: RecognizeHandlers): RecognizerHandle {
  if (typeof window === 'undefined') {
    return { supported: false, start: () => undefined, stop: () => undefined }
  }
  const win = window as unknown as Record<string, unknown>
  const Ctor = (win.SpeechRecognition || win.webkitSpeechRecognition) as SpeechRecognitionCtor | undefined
  if (!Ctor) {
    return { supported: false, start: () => undefined, stop: () => undefined }
  }
  const recognition = new Ctor()
  recognition.lang = handlers.lang || 'zh-CN'
  recognition.continuous = false
  recognition.interimResults = true
  recognition.onstart = () => handlers.onStart?.()
  recognition.onresult = (event) => {
    let finalText = ''
    let interimText = ''
    for (let i = event.resultIndex; i < event.results.length; i += 1) {
      const result = event.results[i]
      if (result.isFinal) {
        finalText += result[0].transcript
      } else {
        interimText += result[0].transcript
      }
    }
    handlers.onResult(finalText || interimText, Boolean(finalText))
  }
  recognition.onerror = (event) => handlers.onError?.(event.error || 'speech-error')
  recognition.onend = () => handlers.onEnd?.()
  return {
    supported: true,
    start: () => recognition.start(),
    stop: () => recognition.stop()
  }
}