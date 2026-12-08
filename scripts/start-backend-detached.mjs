// 以"脱离本会话"的方式启动后端
//
// 两个坑，都在这里处理掉了：
// 1) 作为当前会话子进程启动的 java，会话一清理就被杀（0xFFFFFFFF）。
//    解法：生成 .cmd 交给 explorer.exe 拉起，父进程变成 explorer，javaw 不再随会话回收。
// 2) 项目路径可能含中文，而 cmd.exe 按 GBK 解析批处理，UTF-8 写的中文路径会被打乱。
//    解法：.cmd 内容保持纯 ASCII，路径用 %~dp0 在运行时展开，jar 用相对路径。
//
// 用法：
//   node scripts/start-backend-detached.mjs            # 默认 local profile
//   node scripts/start-backend-detached.mjs local,obs  # 带 OBS
//
// 产物：backend/.start-detached.cmd（已被 gitignore），启动成功即删除
import { execFileSync } from 'node:child_process'
import { existsSync, readFileSync, writeFileSync, statSync, unlinkSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import net from 'node:net'

const scriptDir = dirname(fileURLToPath(import.meta.url))
const root = resolve(scriptDir, '..')
const backendDir = join(root, 'backend')
const jarPath = join(backendDir, 'target', 'mxyxy-demo-0.1.0.jar')
const logPath = join(backendDir, 'logs', 'mxyxy-demo.log') // 由 logback-spring.xml 的 ${LOG_HOME} 决定
const cmdPath = join(backendDir, '.start-detached.cmd')
const profiles = process.argv[2] || 'local'
const extraArgs = process.argv.slice(3)

if (!existsSync(jarPath)) {
  console.error('[启动失败] 找不到 jar:', jarPath)
  console.error('请先打包：node scripts/build-backend.mjs')
  process.exit(1)
}

function loadEnvFile(file) {
  if (!existsSync(file)) return {}
  const out = {}
  for (const line of readFileSync(file, 'utf8').split(/\r?\n/)) {
    const m = line.match(/^\s*([^#][^=]*)=(.*)$/)
    if (m) out[m[1].trim()] = m[2].trim().replace(/^"(.*)"$/, '$1')
  }
  return out
}

/** 找 javaw：JAVA_HOME → PATH；路径必须是纯 ASCII 才能写进 cmd */
function findJavaw() {
  const cands = []
  if (process.env.JAVA_HOME) cands.push(join(process.env.JAVA_HOME, 'bin', 'javaw.exe'))
  for (const d of (process.env.PATH || process.env.Path || '').split(';')) {
    if (d.trim()) cands.push(join(d.trim(), 'javaw.exe'))
  }
  const hit = cands.find((p) => {
    try { return existsSync(p) && /^[\x20-\x7e]+$/.test(p) } catch { return false }
  })
  return hit || 'javaw'
}

const env = {
  ...loadEnvFile(join(scriptDir, '.env.local')),
}
// .env.cloud.local 仅用于云端部署（cloud/local,obs profile），其未开通项为空值；
// 空值不得覆盖 .env.local 的本地值（否则本地启动会因 DB_PASSWORD 为空连不上数据库）
for (const [k, v] of Object.entries(loadEnvFile(join(scriptDir, '.env.cloud.local')))) {
  if (v !== '') env[k] = v
}
// 会话可能注入 SERVER__PORT/PORT，Spring 会误当服务端口用
for (const k of ['SERVER__PORT', 'PORT', 'SERVER_PORT']) delete env[k]

const lines = ['@echo off', 'setlocal', 'cd /d "%~dp0"']
let skipped = 0
for (const [k, v] of Object.entries(env)) {
  // 值必须是纯 ASCII，且不含 cmd 特殊字符，否则整行跳过（宁缺不错）
  if (!/^[\x20-\x7e]*$/.test(v) || /["%^&\r\n]/.test(v)) { skipped++; continue }
  lines.push(`set "${k}=${v}"`)
}

const javaw = findJavaw()
const javaExe = javaw.includes(' ') ? `"${javaw}"` : javaw
const args = [
  '-jar', 'target\\mxyxy-demo-0.1.0.jar',
  `--spring.profiles.active=${profiles}`,
  // 外部配置目录：backend\config\application-local.yml（一键脚本生成，不入库）
  '--spring.config.additional-location=file:./config/',
  ...extraArgs,
]
// 日志不用重定向：`start` 启动的子进程不继承 cmd 的 `>` 重定向，
// 且 --logging.file.name 会被 logback-spring.xml 的 ${LOG_HOME} 覆盖 → 固定看 backend/logs/mxyxy-demo.log
lines.push(`start "wenlv-backend" ${javaExe} ${args.join(' ')}`)
lines.push('endlocal')

const body = lines.join('\r\n') + '\r\n'
if (!/^[\x00-\x7f]*$/.test(body)) {
  console.error('[启动失败] 生成的 cmd 含非 ASCII 字符，拒绝执行（会导致路径乱码）')
  process.exit(1)
}
writeFileSync(cmdPath, body, 'latin1') // 纯 ASCII，latin1 与 UTF-8 字节一致

// explorer.exe 即便成功拉起也常返回退出码 1，不能据此判断成败，只能靠端口探测
try {
  execFileSync('explorer.exe', [cmdPath], { windowsHide: true })
} catch { /* 忽略 */ }

const s = statSync(jarPath)
console.log('[已拉起] jar    =', jarPath)
console.log('[已拉起] 大小   =', (s.size / 1048576).toFixed(1), 'MB | 修改', s.mtime.toLocaleString('zh-CN'))
console.log('[已拉起] java   =', javaw)
console.log('[已拉起] profile=', profiles)
console.log('[已拉起] 环境   =', Object.keys(env).length, '项', skipped ? `（跳过 ${skipped} 项非 ASCII/含特殊字符）` : '')
console.log('[已拉起] 日志   =', logPath)

const probe = () => new Promise((res) => {
  const sock = net.createConnection({ host: '127.0.0.1', port: 8080 })
  sock.setTimeout(800)
  sock.once('connect', () => { sock.destroy(); res(true) })
  sock.once('timeout', () => { sock.destroy(); res(false) })
  sock.once('error', () => res(false))
})

const deadline = Date.now() + 120_000
process.stdout.write('[等待] 探测 8080 ')
while (Date.now() < deadline) {
  if (await probe()) {
    console.log('\n[启动成功] 8080 已监听')
    try { unlinkSync(cmdPath) } catch { /* 删不掉不影响 */ } // 里面有密钥，启动即删
    process.exit(0)
  }
  process.stdout.write('.')
  await new Promise((r) => setTimeout(r, 3000))
}
console.log('\n[启动失败] 120 秒内 8080 未监听。日志:', logPath)
console.log('可手动排查：cd backend; java -jar target\\mxyxy-demo-0.1.0.jar --spring.profiles.active=local')
process.exit(1)
