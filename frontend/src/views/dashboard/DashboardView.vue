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
        <div class="stat-label">平均票价</div>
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
import { pageAttractions, type Attraction } from '@/api/attraction'

const chartRef = ref<HTMLDivElement>()
let chart: echarts.ECharts | null = null

const stats = reactive({
  total: 0,
  cities: 0,
  fiveA: 0,
  avgPrice: '0.00'
})

function renderChart(records: Attraction[]) {
  if (!chartRef.value) {
    return
  }
  const cityCount = new Map<string, number>()
  records.forEach((item) => {
    cityCount.set(item.city, (cityCount.get(item.city) || 0) + 1)
  })
  const sorted = [...cityCount.entries()].sort((a, b) => b[1] - a[1]).slice(0, 8)
  chart = echarts.init(chartRef.value)
  chart.setOption({
    grid: { left: 40, right: 20, top: 20, bottom: 30 },
    tooltip: { trigger: 'axis' },
    xAxis: {
      type: 'category',
      data: sorted.map((item) => item[0]),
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
        data: sorted.map((item) => item[1]),
        barWidth: 28,
        itemStyle: { color: '#2f6bff', borderRadius: [4, 4, 0, 0] }
      }
    ]
  })
}

async function loadData() {
  const result = await pageAttractions({ page: 1, size: 100 })
  const records = result.data.records
  stats.total = result.data.total
  stats.cities = new Set(records.map((item) => item.city)).size
  stats.fiveA = records.filter((item) => item.level === '5A').length
  const prices = records.map((item) => Number(item.ticketPrice || 0))
  const avg = prices.length ? prices.reduce((a, b) => a + b, 0) / prices.length : 0
  stats.avgPrice = avg.toFixed(2)
  renderChart(records)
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