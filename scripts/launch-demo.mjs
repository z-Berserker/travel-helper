import { spawn, exec } from 'node:child_process'
import { appendFileSync, existsSync, readFileSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'
import net from 'node:net'

const scriptDir = dirname(fileURLToPath(import.meta.url))
const root = resolve(scriptDir, '..')
const envFile = join(scriptDir, '.env.local')
const logFile = join(scriptDir, 'launch-demo.log')
const javaExe = process.env.JAVA_HOME
  ? join(process.env.JAVA_HOME, 'bin', 'java.exe')
  : 'java'
const nodeExe = process.execPath
const jarPath = join(root, 'backend', 'target', 'mxyxy-demo-0.1.0.jar')
const vitePath = join(root, 'frontend', 'node_modules', 'vite', 'bin', 'vite.js')

function log(message) {
  appendFileSync(logFile, `${new Date().toISOString()} ${message}\n`, 'utf8')
}

function loadEnv() {
  if (!existsSync(envFile)) {
    return {}
  }
  const result = {}
  for (const line of readFileSync(envFile, 'utf8').split(/\r?\n/)) {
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

const env = { ...process.env, ...loadEnv() }
log('启动器开始运行')

if (!env.DB_PASSWORD) {
  log('缺少 DB_PASSWORD')
  console.error('请先在 scripts/.env.local 中配置 DB_PASSWORD')
  process.exit(1)
}

if (!(await checkPort(8080))) {
  if (!existsSync(jarPath)) {
    console.error('未找到后端 jar，请先在 backend 目录执行构建')
    process.exit(1)
  }
  const backend = spawn(javaExe, ['-jar', jarPath, '--spring.profiles.active=local'], {
    cwd: join(root, 'backend'),
    env,
    detached: true,
    stdio: 'ignore',
    windowsHide: true
  })
  backend.unref()
  log('已启动后端进程')
}

if (!(await checkPort(5173))) {
  if (!existsSync(vitePath)) {
    console.error('未找到前端依赖，请先在 frontend 目录执行 npm install')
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
  log('已启动前端进程')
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
  log('前后端就绪，打开浏览器')
  exec('start "" "http://localhost:5173/"', { windowsHide: true })
} else {
  log('启动超时')
    console.error('服务启动超时，请查看 backend/logs/mxyxy-demo.log')
  process.exit(1)
}
