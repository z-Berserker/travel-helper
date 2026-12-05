// 以"脱离本会话"的方式启动前端 dev server（vite）
//
// 和 start-backend-detached.mjs 同一个思路：生成纯 ASCII 的 .cmd 交给 explorer.exe 拉起，
// 这样关掉部署窗口后前端也不会跟着退出；路径含中文也不会被 cmd 的 GBK 解析打乱。
//
// 用法：node scripts/start-frontend-detached.mjs [port]
import { execFileSync } from 'node:child_process'
import { existsSync, writeFileSync, statSync, unlinkSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import net from 'node:net'

const scriptDir = dirname(fileURLToPath(import.meta.url))
const root = resolve(scriptDir, '..')
const frontendDir = join(root, 'frontend')
const viteEntry = join(frontendDir, 'node_modules', 'vite', 'bin', 'vite.js')
const cmdPath = join(scriptDir, '.start-frontend.cmd')
const port = process.argv[2] || '5173'

if (!existsSync(viteEntry)) {
  console.error('[启动失败] 缺前端依赖，请先在 frontend 目录执行：npm install --registry=https://registry.npmmirror.com')
  process.exit(1)
}

// 直接用当前 node 的可执行文件，避免依赖 PATH 里 npm 的 .cmd shim
const nodeExe = process.execPath
if (!/^[\x20-\x7e]+$/.test(nodeExe)) {
  console.error('[启动失败] node 路径含非 ASCII 字符，无法生成 cmd：' + nodeExe)
  process.exit(1)
}

const lines = [
  '@echo off',
  'setlocal',
  'cd /d "%~dp0..\\frontend"',
  `start "wenlv-frontend" "${nodeExe}" node_modules\\vite\\bin\\vite.js --host 127.0.0.1 --port ${port}`,
  'endlocal',
]
const body = lines.join('\r\n') + '\r\n'
if (!/^[\x00-\x7f]*$/.test(body)) {
  console.error('[启动失败] 生成的 cmd 含非 ASCII 字符，拒绝执行')
  process.exit(1)
}
writeFileSync(cmdPath, body, 'latin1')

try {
  execFileSync('explorer.exe', [cmdPath], { windowsHide: true })
} catch { /* explorer 常返回 1，忽略 */ }

console.log('[已拉起] 前端目录 =', frontendDir)
console.log('[已拉起] node     =', nodeExe)
console.log('[已拉起] 端口     =', port)

const probe = () => new Promise((res) => {
  const sock = net.createConnection({ host: '127.0.0.1', port: Number(port) })
  sock.setTimeout(800)
  sock.once('connect', () => { sock.destroy(); res(true) })
  sock.once('timeout', () => { sock.destroy(); res(false) })
  sock.once('error', () => res(false))
})

const deadline = Date.now() + 90_000
process.stdout.write('[等待] 探测 ' + port + ' ')
while (Date.now() < deadline) {
  if (await probe()) {
    console.log('\n[启动成功] ' + port + ' 已监听')
    try { unlinkSync(cmdPath) } catch { /* 忽略 */ }
    process.exit(0)
  }
  process.stdout.write('.')
  await new Promise((r) => setTimeout(r, 2000))
}
console.log('\n[启动失败] 90 秒内 ' + port + ' 未监听')
process.exit(1)
