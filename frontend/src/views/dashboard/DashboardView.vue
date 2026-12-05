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
import { onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import * as echarts from 'echarts'
import { getAttractionStats, type CityStat } from '@/api/attraction'

const chartRef = ref<HTMLDivElement>()
let chart: echarts.ECharts | null = null

const stats = reactive({
  total: 0,
  cities: 0,
  fiveA: 0,
  avgPrice: '0.00'
})

function renderChart(distribution: CityStat[]) {
  if (!chartRef.value) {
    return
  }
  chart = echarts.init(chartRef.value)
  chart.setOption({
    grid: { left: 40, right: 20, top: 20, bottom: 30 },
    tooltip: { trigger: 'axis' },
    xAxis: {
      type: 'category',
      data: distribution.map((item) => item.name),
      axisLine: { lineStyle: { color: '#e5e7eb' } },
      axisLabel: { color: '#6b7280' }
    },
    yAxis: {
      type: 'value',
      splitLine: { lineStyle: { color: '#f1f5f9' } },
      axisLabel: { color: '#6b7280' }
    },
    series: [
      {
        type: 'bar',
        data: distribution.map((item) => item.value),
        barWidth: 28,
        itemStyle: { color: '#2f6bff', borderRadius: [4, 4, 0, 0] }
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
  renderChart(data.cityDistribution)
}

function handleResize() {
  chart?.resize()
}

onMounted(() => {
  loadData()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  chart?.dispose()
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
  background: #fff;
  border-radius: 8px;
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
</style>