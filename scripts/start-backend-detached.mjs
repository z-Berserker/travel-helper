// 以“脱离本会话”的方式启动后端（local,obs profile）
//
// 两个坑，都在这里处理掉了：
// 1) Bash 后台任务挂在当前会话的 job object 下，会话一清理进程就被杀（0xFFFFFFFF）。
//    解法：生成 .cmd 交给 explorer.exe 拉起，父进程变成 explorer，javaw 不再随会话回收。
// 2) 项目路径含中文（D:\作业\...），而 cmd.exe 按 GBK 解析批处理，UTF-8 写的中文路径
//    会被打乱导致 cd/找不到 jar。解法：.cmd 内容保持纯 ASCII，路径用 %~dp0 在运行时
//    展开（cmd 内部是 Unicode，不受代码页影响），jar 用相对路径。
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
const logPath = join(backendDir, 'logs', 'mxyxy-demo.log') // 由 logback-spring.xml 的 ${LOG_HOME} 决定，--logging.file.name 会被它覆盖
const cmdPath = join(backendDir, '.start-detached.cmd')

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

const env = {
  ...loadEnvFile(join(scriptDir, '.env.local')),
  ...loadEnvFile(join(scriptDir, '.env.cloud.local')),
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
// 日志不用重定向：`start` 启动的子进程不继承 cmd 的 `>` 重定向（只会得到空文件），
// 而 --logging.file.name 又会被 logback-spring.xml 的 ${LOG_HOME} 覆盖。
// 结论：日志固定落在 backend/logs/mxyxy-demo.log，直接看那里。
lines.push('start "wenlv-backend" javaw -jar "target\\mxyxy-demo-0.1.0.jar" --spring.profiles.active=local,obs')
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
} catch { /* 忽略：见上 */ }

const s = statSync(jarPath)
console.log('[已拉起] jar  =', jarPath)
console.log('[已拉起] 大小 =', (s.size / 1048576).toFixed(1), 'MB | 修改', s.mtime.toLocaleString('zh-CN'))
console.log('[已拉起] 环境 =', Object.keys(env).length, '项', skipped ? `（跳过 ${skipped} 项非 ASCII/含特殊字符）` : '')
console.log('[已拉起] 日志 =', logPath)

// 轮询 8080 确认真的起来了（Spring Boot 首次启动约 10~30 秒）
const probe = () => new Promise((res) => {
  const sock = net.createConnection({ host: '127.0.0.1', port: 8080 })
  sock.setTimeout(800)
  sock.once('connect', () => { sock.destroy(); res(true) })
  sock.once('timeout', () => { sock.destroy(); res(false) })
  sock.once('error', () => res(false))
})

const deadline = Date.now() + 90_000
process.stdout.write('[等待] 探测 8080 ')
while (Date.now() < deadline) {
  if (await probe()) {
    console.log('\n[启动成功] 8080 已监听')
    try { unlinkSync(cmdPath) } catch { /* 删不掉也不影响 */ } // 里面有密钥，启动即删
    process.exit(0)
  }
  process.stdout.write('.')
  await new Promise((r) => setTimeout(r, 3000))
}
console.log('\n[启动失败] 90 秒内 8080 未监听。日志:', logPath)
console.log('可手动排查：在 backend 目录执行 start "" javaw -jar target\\mxyxy-demo-0.1.0.jar --spring.profiles.active=local,obs')
process.exit(1)
