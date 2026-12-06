/**
 * 行程提醒提示音：Web Audio 双音「叮-咚」。
 * 无需音频资源文件；浏览器要求 AudioContext 在用户手势后才能出声，
 * 首次触发前用户必然点击过页面（登录/浏览），resume() 即可恢复。
 */

const MUTE_KEY = 'wenlv_sound_muted'
let ctx: AudioContext | null = null

/** 是否已静音（记忆在 localStorage，跨页面生效） */
export function isSoundMuted(): boolean {
  try { return localStorage.getItem(MUTE_KEY) === '1' } catch { return false }
}

export function setSoundMuted(muted: boolean) {
  try { localStorage.setItem(MUTE_KEY, muted ? '1' : '0') } catch { /* ignore */ }
}

function ensureCtx(): AudioContext | null {
  try {
    const AC = (window as any).AudioContext || (window as any).webkitAudioContext
    if (!AC) return null
    if (!ctx) ctx = new AC() as AudioContext
    const c = ctx!
    if (c.state === 'suspended') c.resume().catch(() => { /* 浏览器策略限制时静默 */ })
    return c
  } catch { return null }
}

/** 播放两声「叮-咚」提示音（静音开关关闭时不响） */
export function playReminderChime() {
  if (isSoundMuted()) return
  const ac = ensureCtx()
  if (!ac) return
  const beep = (freq: number, start: number, dur: number, vol = 0.32) => {
    const osc = ac.createOscillator()
    const gain = ac.createGain()
    osc.type = 'sine'
    osc.frequency.value = freq
    const t0 = ac.currentTime + start
    gain.gain.setValueAtTime(0.0001, t0)
    gain.gain.exponentialRampToValueAtTime(vol, t0 + 0.02)
    gain.gain.exponentialRampToValueAtTime(0.0001, t0 + dur)
    osc.connect(gain).connect(ac.destination)
    osc.start(t0)
    osc.stop(t0 + dur + 0.05)
  }
  beep(880, 0, 0.18)     // 叮
  beep(1318.5, 0.16, 0.28) // 咚（E6，上扬收尾）
}
