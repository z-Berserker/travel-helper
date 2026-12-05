// 前台运行后端（local,obs profile），由 Bash 后台任务持有进程，避免被会话清理回收
import { spawn } from 'node:child_process'
import { existsSync, readFileSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const scriptDir = dirname(fileURLToPath(import.meta.url))
const root = resolve(scriptDir, '..')
const jarPath = join(root, 'backend', 'target', 'mxyxy-demo-0.1.0.jar')

function loadEnvFile(file) {
  if (!existsSync(file)) return {}
  const out = {}
  for (const line of readFileSync(file, 'utf8').split(/\r?\n/)) {
    const m = line.match(/^\s*([^#][^=]*)=(.*)$/)
    if (m) out[m[1].trim()] = m[2].trim()
  }
  return out
}

const env = {
  ...process.env,
  ...loadEnvFile(join(scriptDir, '.env.local')),
  ...loadEnvFile(join(scriptDir, '.env.cloud.local')),
}
// 关键：清掉会话注入的端口变量，否则 Spring 会把它当服务端口
delete env.SERVER__PORT
delete env.PORT
delete env.SERVER_PORT

const javaExe = process.env.JAVA_HOME ? join(process.env.JAVA_HOME, 'bin', 'java.exe') : 'java'
console.log('[runner] java =', javaExe)
console.log('[runner] jar  =', jarPath, existsSync(jarPath) ? 'OK' : 'MISSING')

const child = spawn(javaExe, ['-jar', jarPath, '--spring.profiles.active=local,obs'], {
  cwd: join(root, 'backend'),
  env,
  stdio: 'inherit',
})
child.on('exit', (code, sig) => console.log('[runner] backend exited', code, sig))
