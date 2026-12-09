<template>
  <div class="crowd-panel">
    <el-card shadow="hover">
      <template #header>
        <div class="panel-header">
          <span class="title">📊 实时人流量</span>
          <el-tag :type="levelTag" size="small">{{ levelText }}</el-tag>
        </div>
      </template>

      <!-- 实时人数仪表盘 -->
      <div class="current-crowd" v-if="current">
        <div class="crowd-number">
          <span class="count">{{ current.count }}</span>
          <span class="unit">人</span>
        </div>
        <el-progress
          :percentage="current.utilization"
          :color="progressColor"
          :stroke-width="20"
          :format="(p: number) => `${p}% 容量`"
        />
        <div class="weather-info" v-if="current.weather">
          <span>{{ weatherIcon }} {{ current.temperature }}°C</span>
        </div>
      </div>

      <!-- 时段人流量柱状图 -->
      <div class="chart-section">
        <h4>📈 今日各时段人流量</h4>
        <div ref="hourChartRef" class="chart-container"></div>
      </div>

      <!-- 7天趋势 -->
      <div class="chart-section">
        <h4>📅 近7天人流趋势</h4>
        <div ref="trendChartRef" class="chart-container"></div>
      </div>

      <!-- 最佳游览建议 -->
      <div class="forecast-section" v-if="forecast">
        <el-alert
          :title="`💡 最佳游览时段 ${forecast.bestHourStart}:00 - ${forecast.bestHourEnd}:00`"
          :description="forecast.recommendation"
          type="success"
          show-icon
          :closable="false"
        />
      </div>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { ref, onMounted, onUnmounted, watch, nextTick } from 'vue'
import echarts from '@/utils/echarts'
import { themeChangeBus } from '@/theme'
import { themeChartColors } from '@/utils/theme-colors'
import { getCurrentCrowd, getDailyCrowd, getWeekTrend, getForecast, type CurrentCrowd, type CrowdHourData, type TrendData, type CrowdForecast } from '@/api/crowd'

const props = defineProps<{ attractionId: number }>()

const current = ref<CurrentCrowd | null>(null)
const hourData = ref<CrowdHourData[]>([])
const trendData = ref<TrendData[]>([])
const forecast = ref<CrowdForecast | null>(null)

const hourChartRef = ref<HTMLElement>()
const trendChartRef = ref<HTMLElement>()
let hourChart: echarts.ECharts | null = null
let trendChart: echarts.ECharts | null = null
// 折叠容器（v-show）内初始尺寸为 0：ResizeObserver 在容器变为可见/尺寸变化时自动 resize，避免图表空白
let hourObserver: ResizeObserver | null = null
let trendObserver: ResizeObserver | null = null

function ensureHourChart(): echarts.ECharts | null {
  if (!hourChartRef.value) return null
  if (!hourChart) {
    hourChart = echarts.init(hourChartRef.value)
    hourObserver = new ResizeObserver(() => hourChart?.resize())
    hourObserver.observe(hourChartRef.value)
  }
  return hourChart
}

function ensureTrendChart(): echarts.ECharts | null {
  if (!trendChartRef.value) return null
  if (!trendChart) {
    trendChart = echarts.init(trendChartRef.value)
    trendObserver = new ResizeObserver(() => trendChart?.resize())
    trendObserver.observe(trendChartRef.value)
  }
  return trendChart
}

const levelTag = ref<'success' | 'warning' | 'danger' | 'info'>('info')
const levelText = ref('')
const progressColor = ref('#409eff')

const weatherIcon = ref('☀️')

const levelConfig: Record<string, { tag: 'success' | 'warning' | 'danger' | 'info'; text: string; color: string }> = {
  low: { tag: 'success', text: '宽松', color: '#67c23a' },
  medium: { tag: 'warning', text: '适中', color: '#e6a23c' },
  high: { tag: 'danger', text: '拥挤', color: '#f56c6c' },
  peak: { tag: 'danger', text: '爆满', color: '#f56c6c' }
}

function updateLevel(level: string) {
  const cfg = levelConfig[level] || levelConfig.low
  levelTag.value = cfg.tag
  levelText.value = cfg.text
  progressColor.value = cfg.color
}

function updateWeatherIcon(weather?: string) {
  const icons: Record<string, string> = { sunny: '☀️', cloudy: '☁️', rainy: '🌧️', snowy: '❄️' }
  weatherIcon.value = icons[weather || 'sunny'] || '☀️'
}

function renderHourChart() {
  const chart = ensureHourChart()
  if (!chart) return

  if (!hourData.value.length) {
    chart.clear()
    chart.setOption({ title: { text: '暂无数据', left: 'center', top: 'center', textStyle: { color: '#999', fontSize: 14 } } })
    return
  }

  const levelColors: Record<string, string> = { low: '#67c23a', medium: '#e6a23c', high: '#f56c6c', peak: '#f56c6c' }
  const colors = themeChartColors()
  chart.setOption({
    tooltip: { trigger: 'axis', formatter: (p: any) => `${p[0].name}:00<br/>人数: ${p[0].value}` },
    xAxis: {
      type: 'category',
      data: hourData.value.map(d => d.hour),
      name: '时',
      axisLabel: { color: colors.text },
      axisLine: { lineStyle: { color: colors.line } }
    },
    yAxis: {
      type: 'value',
      name: '人数',
      axisLabel: { color: colors.text },
      splitLine: { lineStyle: { color: colors.split } }
    },
    series: [{
      type: 'bar',
      data: hourData.value.map(d => ({
        value: d.count,
        itemStyle: { color: levelColors[d.level] || colors.primary }
      })),
      barWidth: '60%'
    }],
    grid: { left: 50, right: 20, top: 30, bottom: 30 }
  })
}

function renderTrendChart() {
  const chart = ensureTrendChart()
  if (!chart) return

  if (!trendData.value.length) {
    chart.clear()
    chart.setOption({ title: { text: '暂无数据', left: 'center', top: 'center', textStyle: { color: '#999', fontSize: 14 } } })
    return
  }

  const colors = themeChartColors()
  chart.setOption({
    tooltip: { trigger: 'axis' },
    xAxis: {
      type: 'category',
      data: trendData.value.map(d => d.date.slice(5)),
      axisLabel: { color: colors.text },
      axisLine: { lineStyle: { color: colors.line } }
    },
    yAxis: {
      type: 'value',
      name: '峰值人数',
      axisLabel: { color: colors.text },
      splitLine: { lineStyle: { color: colors.split } }
    },
    series: [{
      type: 'line',
      data: trendData.value.map(d => d.maxCount),
      smooth: true,
      areaStyle: { opacity: 0.3, color: colors.primary },
      itemStyle: { color: colors.primary }
    }],
    grid: { left: 50, right: 20, top: 30, bottom: 30 }
  })
}

async function loadData() {
  const id = props.attractionId
  const [cur, daily, trend, fore] = await Promise.all([
    getCurrentCrowd(id),
    getDailyCrowd(id),
    getWeekTrend(id),
    getForecast(id)
  ])
  current.value = cur.data
  hourData.value = daily.data || []
  trendData.value = trend.data || []
  forecast.value = fore.data

  if (cur.data) {
    updateLevel(cur.data.level)
    updateWeatherIcon(cur.data.weather)
  }

  await nextTick()
  renderHourChart()
  renderTrendChart()
}

function handleResize() {
  hourChart?.resize()
  trendChart?.resize()
}

let unsubscribeTheme: (() => void) | null = null

onMounted(() => {
  loadData()
  window.addEventListener('resize', handleResize)
  unsubscribeTheme = themeChangeBus.subscribe(() => {
    renderHourChart()
    renderTrendChart()
  })
})

onUnmounted(() => {
  window.removeEventListener('resize', handleResize)
  hourObserver?.disconnect()
  trendObserver?.disconnect()
  if (unsubscribeTheme) {
    unsubscribeTheme()
    unsubscribeTheme = null
  }
  hourChart?.dispose()
  hourChart = null
  trendChart?.dispose()
  trendChart = null
})

watch(() => props.attractionId, () => loadData())
</script>

<style scoped>
.crowd-panel { margin: 16px 0; }
.panel-header { display: flex; justify-content: space-between; align-items: center; }
.panel-header .title { font-size: 16px; font-weight: bold; }
.current-crowd { text-align: center; margin-bottom: 20px; }
.crowd-number { margin-bottom: 12px; }
.crowd-number .count { font-size: 36px; font-weight: bold; color: var(--wenlv-primary); }
.crowd-number .unit { font-size: 14px; color: var(--wenlv-muted); margin-left: 4px; }
.weather-info { margin-top: 8px; color: #666; font-size: 14px; }
.chart-section { margin-top: 20px; }
.chart-section h4 { margin-bottom: 8px; color: var(--wenlv-text); }
.chart-container { height: 200px; }
.forecast-section { margin-top: 20px; }
</style>
