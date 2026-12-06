// 以"脱离本会话"的方式启动前端 dev server（vite）
//
// 两个坑，都在这里处理掉了：
// 1) 作为当前会话子进程启动的 node，会话一清理就被杀。
//    解法：生成 .cmd 交给 explorer.exe 拉起，父进程变成 explorer，node 不再随会话回收。
// 2) node 可能装在含中文的路径下（如 D:\文旅系统开发\.tools\node-...），
//    而 cmd.exe 按 GBK 解析批处理，UTF-8 写的中文路径会被打乱。
//    解法：.cmd 保持纯 ASCII，只负责调用 PowerShell -EncodedCommand（base64 纯 ASCII），
//    真正的中文路径放在 Unicode 的 PowerShell 脚本里，由 Start-Process 原样传给 CreateProcessW。
//
// 用法：node scripts/start-frontend-detached.mjs [port]
import { execFileSync } from 'node:child_process'
import { existsSync, writeFileSync, unlinkSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import net from 'node:net'

const scriptDir = dirname(fileURLToPath(import.meta.url))
const root = resolve(scriptDir, '..')
const frontendDir = join(root, 'frontend')
const viteEntry = join(frontendDir, 'node_modules', 'vite', 'bin', 'vite.js')
const cmdPath = join(scriptDir, '.start-frontend.cmd')
const port = process.argv[2] || '5173'

if (!/^\d+$/.test(port)) {
  console.error('[启动失败] 端口必须是数字：' + port)
  process.exit(1)
}

if (!existsSync(viteEntry)) {
  console.error('[启动失败] 缺前端依赖，请先在 frontend 目录执行：npm install --registry=https://registry.npmmirror.com')
  process.exit(1)
}

// 直接用当前 node 的可执行文件，避免依赖 PATH 里 npm 的 .cmd shim
const nodeExe = process.execPath

const psQuote = (value) => `'${value.replace(/'/g, "''")}'`
const psScript = [
  `$node = ${psQuote(nodeExe)}`,
  `$vite = ${psQuote(viteEntry)}`,
  `$frontend = ${psQuote(frontendDir)}`,
  `$viteArgs = @('"' + $vite + '"', '--host', '127.0.0.1', '--port', ${psQuote(port)}, '--strictPort')`,
  'Start-Process -FilePath $node -ArgumentList $viteArgs -WorkingDirectory $frontend',
].join('\r\n')
const encoded = Buffer.from(psScript, 'utf16le').toString('base64')

const lines = [
  '@echo off',
  'setlocal',
  `powershell -NoProfile -ExecutionPolicy Bypass -EncodedCommand ${encoded}`,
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
    try { unlinkSync(cmdPath) } catch { /* 删不掉不影响 */ }
    process.exit(0)
  }
  process.stdout.write('.')
  await new Promise((r) => setTimeout(r, 2000))
}
console.log('\n[启动失败] 90 秒内 ' + port + ' 未监听')
console.log('可手动排查：cd frontend && npm run dev')
process.exit(1)