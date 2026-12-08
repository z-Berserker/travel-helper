/**
 * 预置风格库 · 10 款完整风格定义
 * 每个风格均由「配色 / 图案与纹理 / 图像与插画 / 形态与质感」四维度共同定义。
 */
import type { StyleDefinition } from '@/types/style'

export interface StyleSchemeComparisonRow {
  aspect: string
  colorOnly: string
  fullVisual: string
}

/** 「纯颜色变化方案 vs 全维度视觉风格方案」对比说明数据（供详情面板消费） */
export const STYLE_SCHEME_COMPARISON: readonly StyleSchemeComparisonRow[] = [
  { aspect: '变化维度', colorOnly: '仅配色', fullVisual: '配色 + 纹理 + 图像 + 形态质感' },
  { aspect: '视觉表现', colorOnly: '单一、风格间易同质化', fullVisual: '丰富、可辨识度高、场景适配强' },
  { aspect: '用户感知', colorOnly: '“只是换了颜色”', fullVisual: '“换了整个世界的观感”' },
  { aspect: '适用场景广度', colorOnly: '通用但平淡', fullVisual: '覆盖亲子、科技、夜游、怀旧等多元场景' },
  { aspect: '优点', colorOnly: '实现简单、性能低开销、易维护', fullVisual: '表达力强、差异化明显、可扩展性高' },
  { aspect: '缺点/代价', colorOnly: '缺乏个性、难以满足差异化诉求', fullVisual: '资源与性能开销更高、设计与维护成本更高' },
  { aspect: '结论', colorOnly: '作为基础能力保留', fullVisual: '作为主推能力并支持持续扩展' }
]

export const BUILTIN_STYLE_DEFINITIONS: readonly StyleDefinition[] = [
  {
    styleId: 'qinglv',
    name: '青绿山水',
    description: '清新青绿 · 山水文旅风',
    groupId: 'classic',
    scheme: 'light',
    version: 1,
    enabled: true,
    palette: {
      primary: '#0e9f8a',
      accent: '#3fb8a3',
      pageBg: '#f3f8f6',
      cardBg: '#ffffff',
      text: '#1f2d29',
      border: '#dfe9e5'
    },
    texture: { type: 'glow', params: { strength: 'weak' } },
    image: { renderMode: 'photo', iconStyle: 'natural', decorationRule: '实景照片，自然饱和度' },
    form: { radiusLevel: 'lg', borderStyle: 'thin', shadowStyle: 'soft', fontFamily: 'sans', material: 'smooth' },
    thumbnail: { swatches: ['#0e9f8a', '#f3f8f6', '#ffffff'], previewToken: 'qinglv' },
    applicableScenes: ['大众文旅', '自然景区', '常规行程浏览'],
    pros: ['通用性强、可读性好', '性能开销低、易维护'],
    cons: ['视觉个性较弱', '风格差异易停留在配色层面'],
    decorators: []
  },
  {
    styleId: 'ocean',
    name: '碧海蓝天',
    description: '澄澈蓝调 · 海滨度假风',
    groupId: 'classic',
    scheme: 'light',
    version: 1,
    enabled: true,
    palette: {
      primary: '#2563eb',
      accent: '#60a5fa',
      pageBg: '#f2f7fd',
      cardBg: '#ffffff',
      text: '#1e293b',
      border: '#dfe8f5'
    },
    texture: { type: 'solid', params: {} },
    image: { renderMode: 'photo', iconStyle: 'natural', decorationRule: '实景照片，偏冷调' },
    form: { radiusLevel: 'lg', borderStyle: 'thin', shadowStyle: 'soft', fontFamily: 'sans', material: 'smooth' },
    thumbnail: { swatches: ['#2563eb', '#f2f7fd', '#ffffff'], previewToken: 'ocean' },
    applicableScenes: ['海滨度假', '酒店预订', '夏季出行'],
    pros: ['清爽专业、冷色调舒缓', '通用性与可读性好'],
    cons: ['视觉个性较弱', '夜间场景表现一般'],
    decorators: []
  },
  {
    styleId: 'sunset',
    name: '日落金橙',
    description: '暖阳橙调 · 落日漫游风',
    groupId: 'classic',
    scheme: 'light',
    version: 1,
    enabled: true,
    palette: {
      primary: '#ea6a12',
      accent: '#f59e0b',
      pageBg: '#fdf8f3',
      cardBg: '#ffffff',
      text: '#2b2119',
      border: '#f0e3d4'
    },
    texture: { type: 'solid', params: {} },
    image: { renderMode: 'photo', iconStyle: 'natural', decorationRule: '实景照片，暖调' },
    form: { radiusLevel: 'lg', borderStyle: 'thin', shadowStyle: 'soft', fontFamily: 'sans', material: 'smooth' },
    thumbnail: { swatches: ['#ea6a12', '#fdf8f3', '#ffffff'], previewToken: 'sunset' },
    applicableScenes: ['落日夜游预热', '美食与休闲', '家庭出行'],
    pros: ['温暖有活力、亲和力强', '信息层级清晰'],
    cons: ['高饱和场景下长时间阅读略疲劳', '专业场景表现一般'],
    decorators: []
  },
  {
    styleId: 'sakura',
    name: '樱花物语',
    description: '柔粉浪漫 · 春日花季风',
    groupId: 'classic',
    scheme: 'light',
    version: 1,
    enabled: true,
    palette: {
      primary: '#db4a87',
      accent: '#f472b6',
      pageBg: '#fdf5f8',
      cardBg: '#ffffff',
      text: '#2f1f28',
      border: '#f2dde6'
    },
    texture: { type: 'solid', params: {} },
    image: { renderMode: 'photo-filter', iconStyle: 'natural', decorationRule: '实景照片，柔焦' },
    form: { radiusLevel: 'lg', borderStyle: 'thin', shadowStyle: 'soft', fontFamily: 'sans', material: 'smooth' },
    thumbnail: { swatches: ['#db4a87', '#fdf5f8', '#ffffff'], previewToken: 'sakura' },
    applicableScenes: ['春日花季', '亲子与女性用户场景', '休闲内容浏览'],
    pros: ['柔和浪漫、辨识度较好', '氛围感强'],
    cons: ['色彩偏甜、商务场景不适用', '深色内容适配有限'],
    decorators: []
  },
  {
    styleId: 'ink',
    name: '水墨古韵',
    description: '宣纸墨色 · 东方古典风',
    groupId: 'classic',
    scheme: 'light',
    version: 1,
    enabled: true,
    palette: {
      primary: '#566b63',
      accent: '#8a9b93',
      pageBg: '#f6f4ee',
      cardBg: '#fffdf8',
      text: '#2d2a23',
      border: '#e3ded2'
    },
    texture: { type: 'paper', params: { grain: 'soft' } },
    image: { renderMode: 'photo-filter', iconStyle: 'classic', decorationRule: '实景照片转淡彩、水墨意象' },
    form: { radiusLevel: 'md', borderStyle: 'thin', shadowStyle: 'soft', fontFamily: 'serif', material: 'paper' },
    thumbnail: { swatches: ['#566b63', '#f6f4ee', '#fffdf8'], previewToken: 'ink' },
    applicableScenes: ['文化古镇', '博物馆', '东方美学主题'],
    pros: ['质感独特、文化气质强', '阅读舒适'],
    cons: ['低饱和配色、年轻用户吸引力有限', '重装饰资源需控制体积'],
    decorators: ['ink-paper']
  },
  {
    styleId: 'midnight',
    name: '暗夜星空',
    description: '深色暗夜 · 沉浸夜游风',
    groupId: 'classic',
    scheme: 'dark',
    version: 1,
    enabled: true,
    palette: {
      primary: '#7c9cff',
      accent: '#a78bfa',
      pageBg: '#0d121b',
      cardBg: '#161e2b',
      text: '#e7edf7',
      border: '#273346'
    },
    texture: { type: 'glow', params: { strength: 'weak' } },
    image: { renderMode: 'photo', iconStyle: 'natural', decorationRule: '实景照片压暗' },
    form: { radiusLevel: 'lg', borderStyle: 'none', shadowStyle: 'deep', fontFamily: 'sans', material: 'smooth' },
    thumbnail: { swatches: ['#7c9cff', '#0d121b', '#161e2b'], previewToken: 'midnight' },
    applicableScenes: ['夜游', '沉浸式体验', '深色偏好用户'],
    pros: ['沉浸感强、护眼', '高对比清晰'],
    cons: ['浅色内容适配成本高', '对比度控制要求高'],
    decorators: []
  },
  {
    styleId: 'cartoon',
    name: '糖果卡通',
    description: '圆润描边 · 波普卡通风',
    groupId: 'visual',
    scheme: 'light',
    version: 1,
    enabled: true,
    palette: {
      primary: '#ff7a45',
      accent: '#4ecdc4',
      pageBg: '#fff7ec',
      cardBg: '#ffffff',
      text: '#3d2b1f',
      border: '#f0d9b5'
    },
    texture: { type: 'dots', params: { size: '2px', gap: '34px' } },
    image: { renderMode: 'cartoon-outline', iconStyle: 'rounded', decorationRule: '卡通描边插画、圆润图标' },
    form: { radiusLevel: 'lg', borderStyle: 'thick', shadowStyle: 'hard', fontFamily: 'rounded', material: 'smooth' },
    thumbnail: { swatches: ['#ff7a45', '#fff7ec', '#ffffff'], previewToken: 'cartoon' },
    applicableScenes: ['亲子游', '年轻用户', '活动促销', '轻松场景'],
    pros: ['亲和力强、辨识度高、活泼易传播', '圆润形态降低使用门槛'],
    cons: ['严肃/专业场景不适用', '重装饰可能干扰信息密度'],
    decorators: ['cartoon-outline']
  },
  {
    styleId: 'mecha',
    name: '机甲纪元',
    description: '钢铁机甲 · 硬核工业风',
    groupId: 'visual',
    scheme: 'dark',
    version: 1,
    enabled: true,
    palette: {
      primary: '#ff6a00',
      accent: '#ffb020',
      pageBg: '#0f1216',
      cardBg: '#181d24',
      text: '#e6edf5',
      border: '#35404e'
    },
    texture: { type: 'armor-split', params: { pattern: 'armor', metal: 'brushed' } },
    image: { renderMode: 'wireframe', iconStyle: 'geometric', decorationRule: '线框/硬边插画、几何图标' },
    form: { radiusLevel: 'none', borderStyle: 'metal', shadowStyle: 'deep', fontFamily: 'industrial', material: 'metal' },
    thumbnail: { swatches: ['#ff6a00', '#0f1216', '#181d24'], previewToken: 'mecha' },
    applicableScenes: ['科技展馆', '游戏化互动', '硬核用户专题'],
    pros: ['个性鲜明、科技感与力量感强', '工业级视觉记忆点突出'],
    cons: ['过于硬朗，长时间阅读易疲劳', '浅色内容适配成本高'],
    decorators: ['mecha-cut-corner']
  },
  {
    styleId: 'neon',
    name: '未来霓虹',
    description: '赛博霓虹 · 未来科技风',
    groupId: 'visual',
    scheme: 'dark',
    version: 1,
    enabled: true,
    palette: {
      primary: '#00e5ff',
      accent: '#7c3aed',
      pageBg: '#050816',
      cardBg: '#0e1626',
      text: '#dff6ff',
      border: '#1f3b5c'
    },
    texture: { type: 'gradient-band', params: { scanline: 'soft', glow: 'cyan-violet' } },
    image: { renderMode: 'neon-glow', iconStyle: 'glow', decorationRule: '霓虹光效插画、发光图标' },
    form: { radiusLevel: 'sm', borderStyle: 'inner-glow', shadowStyle: 'glow', fontFamily: 'tech', material: 'glass' },
    thumbnail: { swatches: ['#00e5ff', '#050816', '#0e1626'], previewToken: 'neon' },
    applicableScenes: ['夜游', '科技主题', '潮流营销', '沉浸体验'],
    pros: ['视觉冲击强、沉浸感强、适合夜间场景', '未来科技氛围突出'],
    cons: ['发光元素易造成视觉疲劳', '对比与可读性控制要求高'],
    decorators: ['neon-glow']
  },
  {
    styleId: 'pixel',
    name: '复古像素',
    description: '街机像素 · 复古游戏风',
    groupId: 'visual',
    scheme: 'dark',
    version: 1,
    enabled: true,
    palette: {
      primary: '#ffd93d',
      accent: '#ff8a5c',
      pageBg: '#1a1b2e',
      cardBg: '#23243a',
      text: '#f2f1ff',
      border: '#4a4b6d'
    },
    texture: { type: 'pixel-block', params: { scale: '4px', antiAlias: 'off' } },
    image: { renderMode: 'pixel-8bit', iconStyle: 'pixel', decorationRule: '8bit 像素插画、像素图标' },
    form: { radiusLevel: 'none', borderStyle: 'thick', shadowStyle: 'pixel', fontFamily: 'monospace', material: 'pixel' },
    thumbnail: { swatches: ['#ffd93d', '#1a1b2e', '#23243a'], previewToken: 'pixel' },
    applicableScenes: ['怀旧主题', '游戏化营销', '文创周边联动'],
    pros: ['情怀与趣味性强、记忆点突出', '复古街机辨识度高'],
    cons: ['精细内容展示不佳，小字号可读性差', '风格受众有限'],
    decorators: ['pixel-block']
  }
]

export function findBuiltinDefinition(styleId: string): StyleDefinition | undefined {
  return BUILTIN_STYLE_DEFINITIONS.find((item) => item.styleId === styleId)
}