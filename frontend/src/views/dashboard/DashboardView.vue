<template>
  <div>
    <div class="stats">
      <div class="stat-card">
        <div class="stat-label">景区总数</div>
        <div class="stat-value">{{ stats.total }}</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">覆盖城市</div>
        <div class="stat-value">{{ stats.cities }}</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">5A 景区</div>
        <div class="stat-value">{{ stats.fiveA }}</div>
      </div>
      <div class="stat-card">
        <div class="stat-label">收费景区均价</div>
        <div class="stat-value">￥{{ stats.avgPrice }}</div>
      </div>
    </div>

    <!-- 人流阈值预警 -->
    <div class="page-card alert-card">
      <div class="page-header">
        <div>
          <h3 class="page-title">⚠️ 人流预警</h3>
          <p class="page-subtitle">容量利用率 ≥ {{ ALERT_THRESHOLD }}% 或拥挤等级为「拥挤/爆满」的景区</p>
        </div>
        <el-tag :type="alerts.length ? 'danger' : 'success'" size="small">
          {{ alerts.length ? `${alerts.length} 个景区需关注` : '当前无预警' }}
        </el-tag>
      </div>
      <div v-if="alerts.length" class="alert-list">
        <div v-for="a in shownAlerts" :key="a.attractionId" class="alert-row" :class="a.level" @click="goAttraction(a.attractionId)">
          <span class="alert-name">{{ a.name }}</span>
          <span class="alert-city">{{ a.city }}</span>
          <el-progress
            :percentage="Math.min(a.utilization, 100)"
            :stroke-width="10"
            :color="a.level === 'peak' ? '#f56c6c' : '#e6a23c'"
            class="alert-bar"
          />
          <span class="alert-count">{{ a.count }}/{{ a.capacity }} 人 · {{ a.utilization }}%</span>
          <el-tag size="small" :type="a.level === 'peak' ? 'danger' : 'warning'">
            {{ levelText(a.level) }}
          </el-tag>
        </div>
        <div v-if="alerts.length > 10" class="alert-more">
          <el-button size="small" text type="primary" @click="alertsExpanded = !alertsExpanded">
            {{ alertsExpanded ? '收起' : `展开全部 ${alerts.length} 个景区` }}
          </el-button>
        </div>
      </div>
      <div v-else class="alert-empty">✅ 各景区客流平稳，暂无拥挤预警</div>
    </div>

    <!-- 景区 × 24小时人流热力图 -->
    <div class="page-card chart-card">
      <div class="page-header">
        <div>
          <h3 class="page-title">今日人流热力图</h3>
          <p class="page-subtitle">人流最活跃的景区 × 24 小时分布（颜色越红越拥挤）</p>
        </div>
      </div>
      <div ref="heatRef" class="chart"></div>
    </div>

    <div class="page-card chart-card">
      <div class="page-header">
        <div>
          <h3 class="page-title">城市景区分布</h3>
          <p class="page-subtitle">按城市统计景区数量，仅展示前 8 个城市</p>
        </div>
      </div>
      <div ref="chartRef" class="chart"></div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import echarts from '@/utils/echarts'
import { getAttractionStats, type CityStat } from '@/api/attraction'
import { getCrowdAlerts, getHeatmapMatrix, type CrowdAlert, type HeatmapMatrix } from '@/api/crowd'
import { themeChangeBus } from '@/theme'

const router = useRouter()
const ALERT_THRESHOLD = 80

const chartRef = ref<HTMLDivElement>()
const heatRef = ref<HTMLDivElement>()
let chart: echarts.ECharts | null = null
let heatChart: echarts.ECharts | null = null

const stats = reactive({
  total: 0,
  cities: 0,
  fiveA: 0,
  avgPrice: '0.00'
})

const alerts = ref<CrowdAlert[]>([])
/** 预警榜单默认只显示前十，点击"展开全部"查看其余 */
const alertsExpanded = ref(false)
const shownAlerts = computed(() => (alertsExpanded.value ? alerts.value : alerts.value.slice(0, 10)))
const matrix = ref<HeatmapMatrix | null>(null)
const cityDistribution = ref<CityStat[]>([])

/** 读取当前主题的 CSS 变量，供 ECharts 跟随主题换色 */
function themeColors() {
  const styles = getComputedStyle(document.documentElement)
  const read = (name: string, fallback: string) => styles.getPropertyValue(name).trim() || fallback
  return {
    primary: read('--wenlv-primary', '#2f6bff'),
    text: read('--wenlv-muted', '#6b7280'),
    textStrong: read('--wenlv-text', '#37474f'),
    line: read('--wenlv-border', '#e5e7eb'),
    split: read('--wenlv-border-weak', '#f1f5f9'),
    card: read('--wenlv-card-bg', '#ffffff')
  }
}

function levelText(level: string) {
  const map: Record<string, string> = { low: '宽松', medium: '适中', high: '拥挤', peak: '爆满' }
  return map[level] || level
}

function goAttraction(id: number) {
  router.push(`/attractions/${id}`)
}

function renderChart(distribution: CityStat[]) {
  if (!chartRef.value) {
    return
  }
  const colors = themeColors()
  chart = echarts.init(chartRef.value)
  chart.setOption({
    grid: { left: 40, right: 20, top: 20, bottom: 30 },
    tooltip: { trigger: 'axis' },
    xAxis: {
      type: 'category',
      data: distribution.map((item) => item.name),
      axisLine: { lineStyle: { color: colors.line } },
      axisLabel: { color: colors.text }
    },
    yAxis: {
      type: 'value',
      splitLine: { lineStyle: { color: colors.split } },
      axisLabel: { color: colors.text }
    },
    series: [
      {
        type: 'bar',
        data: distribution.map((item) => item.value),
        barWidth: 28,
        itemStyle: { color: colors.primary, borderRadius: [4, 4, 0, 0] }
      }
    ]
  })
}

function renderHeatmap(data: HeatmapMatrix) {
  if (!heatRef.value) return
  const colors = themeColors()
  heatChart = echarts.init(heatRef.value)
  const flat: [number, number, number][] = []
  data.matrix.forEach((row, y) => {
    row.forEach((v, x) => flat.push([x, y, v]))
  })
  heatChart.setOption({
    tooltip: {
      position: 'top',
      formatter: (p: { data: [number, number, number] }) =>
        `${data.attractions[p.data[1]]}<br/>${p.data[0]}:00 人数 ${p.data[2]}`
    },
    grid: { left: 140, right: 16, top: 12, bottom: 40 },
    xAxis: {
      type: 'category',
      data: data.hours.map((h) => `${h}时`),
      splitArea: { show: true },
      axisLabel: { color: colors.text, fontSize: 10 }
    },
    yAxis: {
      type: 'category',
      data: data.attractions,
      splitArea: { show: true },
      axisLabel: { color: colors.textStrong, fontSize: 11, width: 130, overflow: 'truncate' }
    },
    visualMap: {
      min: 0,
      max: Math.max(...flat.map((f) => f[2]), 1),
      calculable: true,
      orient: 'horizontal',
      left: 'center',
      bottom: 0,
      inRange: { color: ['#e8f7e8', '#ffe58f', '#ff9c6e', '#f5222d'] }
    },
    series: [
      {
        type: 'heatmap',
        data: flat,
        label: { show: false },
        itemStyle: { borderRadius: 3, borderColor: colors.card, borderWidth: 1 }
      }
    ]
  })
}

async function loadData() {
  const result = await getAttractionStats()
  const data = result.data
  stats.total = data.total
  stats.cities = data.cities
  stats.fiveA = data.fiveA
  stats.avgPrice = data.avgPrice
  cityDistribution.value = data.cityDistribution
  renderChart(data.cityDistribution)

  // 人流预警 + 热力图（失败不阻塞主统计展示）
  try {
    const alertRes = await getCrowdAlerts()
    alerts.value = alertRes.data || []
  } catch { alerts.value = [] }
  try {
    const matrixRes = await getHeatmapMatrix()
    if (matrixRes.data?.attractions?.length) {
      matrix.value = matrixRes.data
      renderHeatmap(matrixRes.data)
    }
  } catch { /* 人流数据缺失时隐藏热力图 */ }
}

function handleResize() {
  chart?.resize()
  heatChart?.resize()
}

/** 主题切换后按新配色重绘图表 */
function handleThemeChange() {
  chart?.dispose()
  chart = null
  heatChart?.dispose()
  heatChart = null
  if (cityDistribution.value.length) {
    renderChart(cityDistribution.value)
  }
  if (matrix.value) {
    renderHeatmap(matrix.value)
  }
}

let unsubscribeTheme: (() => void) | null = null

onMounted(() => {
  loadData()
  window.addEventListener('resize', handleResize)
  unsubscribeTheme = themeChangeBus.subscribe(() => handleThemeChange())
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  if (unsubscribeTheme) {
    unsubscribeTheme()
    unsubscribeTheme = null
  }
  chart?.dispose()
  heatChart?.dispose()
})
</script>

<style scoped>
.stats {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
  margin-bottom: 16px;
}

.stat-card {
  background: var(--wenlv-card-bg);
  border-radius: var(--wenlv-radius, 8px);
  padding: 20px 24px;
}

.stat-label {
  color: var(--wenlv-muted);
  font-size: 13px;
}

.stat-value {
  margin-top: 8px;
  font-size: 28px;
  font-weight: 600;
  color: var(--wenlv-text);
}

.chart-card {
  padding-bottom: 8px;
}

.chart {
  height: 320px;
}

/* ---- 人流预警 ---- */
.alert-card { margin-bottom: 16px; }
.alert-list { display: flex; flex-direction: column; gap: 10px; }
.alert-row {
  display: flex;
  align-items: center;
  gap: 14px;
  padding: 10px 14px;
  border-radius: var(--wenlv-radius, 8px);
  background: color-mix(in srgb, #e6a23c 14%, var(--wenlv-card-bg));
  border: 1px solid color-mix(in srgb, #e6a23c 38%, var(--wenlv-card-bg));
  cursor: pointer;
  flex-wrap: wrap;
}
.alert-row.peak {
  background: color-mix(in srgb, #f56c6c 14%, var(--wenlv-card-bg));
  border-color: color-mix(in srgb, #f56c6c 38%, var(--wenlv-card-bg));
}
.alert-row:hover { filter: brightness(0.97); }
.alert-name { font-weight: 600; color: var(--wenlv-text); min-width: 120px; }
.alert-city { font-size: 12px; color: var(--wenlv-muted); }
.alert-bar { flex: 1; min-width: 140px; }
.alert-count { font-size: 12px; color: var(--wenlv-muted); white-space: nowrap; }
.alert-more { text-align: center; padding: 4px 0 8px; }
.alert-empty { color: var(--wenlv-success, #52c41a); font-size: 13px; padding: 6px 0; }
</style>
