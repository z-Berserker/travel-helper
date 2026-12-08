// 打包后端 jar，不依赖 PATH 里的 mvn
//
// 背景：这台机器 mvn 不在 PATH，IDEA 自带的 maven3 也不便直接用（bin/mvn 是 shell
// 脚本，Windows 上要 cmd；直接 java -jar 也不成）。可行做法是用 maven 的
// classworlds 启动器，它放在 maven3/boot/ 下（不是 lib/）。
//
// 用法：node scripts/build-backend.mjs [额外 maven 参数...]
// 产物：backend/target/mxyxy-demo-0.1.0.jar
import { execFileSync, spawnSync } from 'node:child_process'
import { existsSync, readdirSync, statSync } from 'node:fs'
import { dirname, join, resolve } from 'node:path'
import { fileURLToPath } from 'node:url'

const scriptDir = dirname(fileURLToPath(import.meta.url))
const root = resolve(scriptDir, '..')
const backendDir = join(root, 'backend')
const jarPath = join(backendDir, 'target', 'mxyxy-demo-0.1.0.jar')

/** 在若干候选目录里找含 boot/plexus-classworlds-*.jar 的 maven3 安装 */
function findMavenHome() {
  const bases = [
    process.env.MAVEN_HOME,
    process.env.M2_HOME,
    join(root, '.tools', 'maven'), // 项目自带 Maven（.tools/ 不入 git，随本机存放）
    'C:/Program Files/JetBrains',
    'C:/Program Files/apache-maven',
    'C:/apache-maven',
  ].filter(Boolean)

  const candidates = []
  for (const b of bases) {
    if (/JetBrains$/.test(b)) {
      // IDEA 内置：plugins/maven/lib/maven3
      try {
        for (const idea of readdirSync(b)) {
          const m3 = join(b, idea, 'plugins', 'maven', 'lib', 'maven3')
          if (existsSync(join(m3, 'boot'))) candidates.push(m3)
        }
      } catch { /* 目录不存在，跳过 */ }
    } else {
      candidates.push(b)
    }
  }
  return candidates.find((m) => {
    try {
      return readdirSync(join(m, 'boot')).some((f) => /^plexus-classworlds-.*\.jar$/.test(f))
    } catch { return false }
  })
}

if (existsSync(jarPath)) {
  console.log('[打包前] 现有 jar：', (statSync(jarPath).size / 1048576).toFixed(1), 'MB', statSync(jarPath).mtime.toLocaleString('zh-CN'))
}

const mavenHome = findMavenHome()
if (!mavenHome) {
  console.error('[打包失败] 未找到可用的 Maven 安装（需含 boot/plexus-classworlds-*.jar）')
  process.exit(1)
}
const classworlds = join('boot', readdirSync(join(mavenHome, 'boot')).find((f) => /^plexus-classworlds-.*\.jar$/.test(f)))
console.log('[打包] maven =', mavenHome)
console.log('[打包] 启动器 =', classworlds)

const settings = join(backendDir, 'maven-settings.xml')
const args = [
  '-classpath', join(mavenHome, classworlds),
  `-Dclassworlds.conf=${join(mavenHome, 'bin', 'm2.conf')}`,
  `-Dmaven.home=${mavenHome}`,
  `-Dmaven.multiModuleProjectDirectory=${backendDir}`,
  'org.codehaus.plexus.classworlds.launcher.Launcher',
  '-o', // 离线：依赖已在本地仓库，避免外网慢
  '-DskipTests',
  ...(existsSync(settings) ? ['-s', settings] : []),
  'package',
  ...process.argv.slice(2),
]

const r = spawnSync('java', args, { cwd: backendDir, stdio: 'inherit' })
if (r.status !== 0) {
  console.error('\n[打包失败] Maven 退出码 =', r.status)
  console.error('若提示缺依赖，去掉 -o 重试（需联网到 aliyun 镜像）')
  process.exit(r.status ?? 1)
}

if (!existsSync(jarPath)) {
  console.error('[打包失败] 未生成 jar:', jarPath)
  process.exit(1)
}
const s = statSync(jarPath)
console.log('\n[打包成功]', jarPath)
console.log('[打包成功] 大小', (s.size / 1048576).toFixed(1), 'MB | 时间', s.mtime.toLocaleString('zh-CN'))
