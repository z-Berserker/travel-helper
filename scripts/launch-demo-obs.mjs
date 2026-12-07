import { execFileSync, spawn, exec } from 'node:child_process'
import { appendFileSync, existsSync, readFileSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import net from 'node:net'

const scriptDir = dirname(fileURLToPath(import.meta.url))
const root = resolve(scriptDir, '..')
const logFile = join(scriptDir, 'launch-demo-obs.log')
const javaExe = process.env.JAVA_HOME
  ? join(process.env.JAVA_HOME, 'bin', 'java.exe')
  : 'java'
const nodeExe = process.execPath
const jarPath = join(root, 'backend', 'target', 'mxyxy-demo-0.1.0.jar')
const vitePath = join(root, 'frontend', 'node_modules', 'vite', 'bin', 'vite.js')

function log(message) {
  appendFileSync(logFile, `${new Date().toISOString()} ${message}\n`, 'utf8')
}

function loadEnvFile(file) {
  if (!existsSync(file)) {
    return {}
  }
  const result = {}
  for (const line of readFileSync(file, 'utf8').split(/\r?\n/)) {
    const matched = line.match(/^\s*([^#][^=]*)=(.*)$/)
    if (matched) {
      result[matched[1].trim()] = matched[2].trim()
    }
  }
  return result
}

function checkPort(port) {
  return new Promise((resolvePort) => {
    const socket = net.createConnection({ host: '127.0.0.1', port })
    socket.setTimeout(800)
    socket.once('connect', () => {
      socket.destroy()
      resolvePort(true)
    })
    socket.once('timeout', () => {
      socket.destroy()
      resolvePort(false)
    })
    socket.once('error', () => resolvePort(false))
  })
}

async function checkHttp(url) {
  try {
    const response = await fetch(url)
    return response.ok
  } catch {
    return false
  }
}

function stopWenlvBackend() {
  try {
    const script = `Get-CimInstance Win32_Process -Filter "Name='java.exe'" | Where-Object { $_.CommandLine -like '*mxyxy-demo-0.1.0.jar*' } | ForEach-Object { Stop-Process -Id $_.ProcessId -Force }`
    execFileSync('powershell.exe', ['-NoProfile', '-Command', script], {
      windowsHide: true,
      stdio: 'ignore'
    })
    log('已停止旧的文旅后端进程')
  } catch (error) {
    log(`停止旧后端失败：${error.message}`)
  }
}

const env = {
  ...process.env,
  ...loadEnvFile(join(scriptDir, '.env.local')),
  ...loadEnvFile(join(scriptDir, '.env.cloud.local'))
}

log('OBS 模式启动器开始运行')

if (!env.DB_PASSWORD) {
  log('缺少 DB_PASSWORD')
  process.exit(1)
}
if (!env.OBS_ENDPOINT || !env.OBS_BUCKET || !env.OBS_AK || !env.OBS_SK) {
  log('OBS 配置不完整，请检查 scripts/.env.cloud.local')
  process.exit(1)
}
if (!existsSync(jarPath)) {
  log('未找到后端 jar')
  process.exit(1)
}

if (await checkPort(8080)) {
  stopWenlvBackend()
  for (let i = 0; i < 20; i += 1) {
    if (!(await checkPort(8080))) {
      break
    }
    await new Promise((resolveWait) => setTimeout(resolveWait, 500))
  }
}

if (!(await checkPort(8080))) {
  const backend = spawn(javaExe, ['-jar', jarPath, '--spring.profiles.active=local,obs'], {
    cwd: join(root, 'backend'),
    env,
    detached: true,
    stdio: 'ignore',
    windowsHide: true
  })
  backend.unref()
  log('已启动 OBS 模式后端（local,obs）')
}

if (!(await checkPort(5173))) {
  if (!existsSync(vitePath)) {
    log('未找到前端依赖，请先在 frontend 执行 npm install')
    process.exit(1)
  }
  const frontend = spawn(nodeExe, [vitePath, '--port', '5173', '--strictPort'], {
    cwd: join(root, 'frontend'),
    env,
    detached: true,
    stdio: 'ignore',
    windowsHide: true
  })
  frontend.unref()
  log('已启动前端')
}

let ready = false
for (let i = 0; i < 90; i += 1) {
  const backendOk = await checkHttp('http://localhost:8080/api/v1/health')
  const frontendOk = await checkHttp('http://localhost:5173/')
  if (backendOk && frontendOk) {
    ready = true
    break
  }
  await new Promise((resolveWait) => setTimeout(resolveWait, 1000))
}

if (ready) {
  log('OBS 模式就绪，打开浏览器')
  exec('start "" "http://localhost:5173/"', { windowsHide: true })
} else {
  log('启动超时，请查看 backend/logs/wenlv-demo.log')
  process.exit(1)
}
