/**
 * 构建期生成首屏主题清单：从预置风格定义导出轻量 { keys, darkKeys, decorators }。
 * 新增风格只需在 src/theme/presets.ts 中补充定义，index.html 无需手改。
 */
import fs from 'node:fs'
import path from 'node:path'
import { fileURLToPath } from 'node:url'

const root = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..')
const presetsPath = path.join(root, 'src', 'theme', 'presets.ts')
const decoratorsPath = path.join(root, 'src', 'theme', 'decorators.ts')
const outPath = path.join(root, 'public', 'theme-manifest.js')

const source = fs.readFileSync(presetsPath, 'utf8')

// 解析装饰器 key -> CSS 类名映射
const classMap = {}
const decoratorSource = fs.readFileSync(decoratorsPath, 'utf8')
const pairPattern = /\['([a-z0-9-]+)',\s*'(deco-[a-z0-9-]+)'\]/g
let pair = pairPattern.exec(decoratorSource)
while (pair) {
  classMap[pair[1]] = pair[2]
  pair = pairPattern.exec(decoratorSource)
}

const blocks = source.split(/styleId:\s*'/).slice(1)
const keys = []
const darkKeys = []
const decorators = {}
for (const block of blocks) {
  const idMatch = block.match(/^([a-z0-9_]+)'/)
  if (!idMatch) continue
  const styleId = idMatch[1]
  const schemeMatch = block.match(/scheme:\s*'(light|dark)'/)
  keys.push(styleId)
  if (schemeMatch && schemeMatch[1] === 'dark') darkKeys.push(styleId)
  const decoratorMatch = block.match(/decorators:\s*\[([^\]]*)\]/)
  const decoratorKeys = decoratorMatch
    ? [...decoratorMatch[1].matchAll(/'([^']+)'/g)].map((item) => item[1])
    : []
  decorators[styleId] = decoratorKeys.map((key) => classMap[key]).filter(Boolean)
}

if (!keys.length) {
  throw new Error('[gen-theme-manifest] 未从 presets.ts 解析到任何风格定义')
}

const output = `/* 自动生成，请勿手动修改；来源：src/theme/presets.ts */
;(function () {
  window.__WENLV_THEME_MANIFEST__ = {
    keys: ${JSON.stringify(keys)},
    darkKeys: ${JSON.stringify(darkKeys)},
    decorators: ${JSON.stringify(decorators)}
  }
})()
`

fs.mkdirSync(path.dirname(outPath), { recursive: true })
fs.writeFileSync(outPath, output, 'utf8')
console.log(`[gen-theme-manifest] ${keys.length} styles -> public/theme-manifest.js`)