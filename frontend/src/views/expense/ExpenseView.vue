<template>
  <div class="expense-page">
    <!-- 顶部统计卡片 -->
    <div class="stats-row" v-if="summary">
      <el-card class="stat-card"><div class="stat-val">¥{{ summary.total.toFixed(2) }}</div><div class="stat-label">总消费</div></el-card>
      <el-card class="stat-card"><div class="stat-val">{{ summary.personCount }}</div><div class="stat-label">参与人数</div></el-card>
      <el-card class="stat-card"><div class="stat-val">¥{{ summary.perPerson.toFixed(2) }}</div><div class="stat-label">人均消费</div></el-card>
      <el-card class="stat-card"><div class="stat-val">{{ summary.expenseCount }}</div><div class="stat-label">消费笔数</div></el-card>
      <el-card class="stat-card stat-action"><el-button type="danger" plain @click="doReset">重置账单</el-button></el-card>
    </div>

    <div class="main-row">
      <!-- 左侧：图表 -->
      <div class="charts-col" v-if="summary">
        <el-card>
          <template #header><span class="card-title">📊 分类占比</span></template>
          <div ref="pieChartRef" class="chart-box"></div>
        </el-card>
        <el-card style="margin-top:12px">
          <template #header><span class="card-title">💰 各人付款</span></template>
          <div ref="barChartRef" class="chart-box"></div>
        </el-card>
      </div>

      <!-- 右侧：消费列表+添加 -->
      <div class="list-col">
        <el-card>
          <template #header>
            <div class="card-header">
              <span class="card-title">📝 消费记录</span>
              <div class="header-actions">
                <el-button type="danger" size="small" :disabled="!selectedRows.length" @click="doBatchDelete">删除选中({{ selectedRows.length }})</el-button>
                <el-button type="primary" size="small" @click="showAdd = true">+ 记一笔</el-button>
              </div>
            </div>
          </template>
          <el-table :data="expenseList" stripe @selection-change="onSelectionChange">
            <el-table-column type="selection" width="40" />
            <el-table-column prop="payDate" label="日期" width="110" show-overflow-tooltip />
            <el-table-column prop="title" label="项目" />
            <el-table-column label="分类" width="80">
              <template #default="{ row }"><el-tag size="small">{{ categoryLabel(row.category) }}</el-tag></template>
            </el-table-column>
            <el-table-column label="金额" width="100"><template #default="{ row }">¥{{ row.amount.toFixed(2) }}</template></el-table-column>
            <el-table-column prop="payer" label="付款人" width="80" />
            <el-table-column label="操作" width="80">
              <template #default="{ row }"><el-button type="danger" size="small" text @click="doDelete(row.id)">删除</el-button></template>
            </el-table-column>
          </el-table>
        </el-card>

        <!-- AA结算：按付款人分组的最终付款方案 -->
        <el-card style="margin-top:12px">
          <template #header>
            <span class="card-title">🧾 AA结算建议 <span class="settle-sub">人均应摊 ¥{{ perPersonText }} · 实时计算</span></span>
          </template>
          <div v-if="settleGroups.length" class="settle-groups">
            <div v-for="g in settleGroups" :key="g.from" class="settle-person">
              <div class="sp-head">
                <span class="sp-name">{{ g.from }}</span>
                <span class="sp-total">需付款 <b>¥{{ g.total.toFixed(2) }}</b></span>
              </div>
              <div v-for="(r, j) in g.rows" :key="j" class="sp-row">
                <span class="sp-arrow">→</span>
                <span class="sp-to">{{ r.to }}</span>
                <span class="sp-amt">¥{{ r.amount.toFixed(2) }}</span>
              </div>
            </div>
            <div class="settle-receivers" v-if="receiversText">
              <span class="sr-label">💰 应收款：</span>
              <span class="sr-text">{{ receiversText }}</span>
            </div>
          </div>
          <div v-else class="settle-even">
            ✅ 所有人已与人均应摊（¥{{ perPersonText }}）持平，无需互相转账
          </div>
        </el-card>
      </div>
    </div>

    <!-- 添加消费对话框 -->
    <el-dialog v-model="showAdd" title="记一笔消费" width="500px">
      <el-form label-width="80px">
        <el-form-item label="项目"><el-input v-model="addForm.title" /></el-form-item>
        <el-form-item label="分类">
          <el-select v-model="addForm.category">
            <el-option label="门票" value="ticket" /><el-option label="住宿" value="hotel" />
            <el-option label="餐饮" value="food" /><el-option label="交通" value="transport" />
            <el-option label="购物" value="shopping" /><el-option label="其他" value="other" />
          </el-select>
        </el-form-item>
        <el-form-item label="金额"><el-input-number v-model="addForm.amount" :min="0" :precision="2" /></el-form-item>
        <el-form-item label="日期"><el-date-picker v-model="addForm.payDate" type="date" value-format="YYYY-MM-DD" /></el-form-item>
        <el-form-item label="城市">
          <el-select v-model="addForm.city" filterable placeholder="选择省份 / 城市" style="width:100%">
            <el-option-group v-for="g in fullRegions" :key="g.province" :label="g.province">
              <el-option :label="g.province + '（全省）'" :value="g.province" />
              <el-option v-for="c in g.cities" :key="c" :label="c" :value="c" />
            </el-option-group>
          </el-select>
        </el-form-item>
        <el-form-item label="付款人"><el-input v-model="addForm.payer" /></el-form-item>
        <el-form-item label="参与人"><el-input v-model="addForm.participants" placeholder="逗号分隔，如:张三,李四,王五" /></el-form-item>
        <el-form-item label="备注"><el-input v-model="addForm.note" type="textarea" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="showAdd = false">取消</el-button>
        <el-button @click="resetAddForm">重置</el-button>
        <el-button type="primary" @click="doAdd">记录</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, onMounted, onUnmounted, nextTick, watch } from 'vue'
import echarts from '@/utils/echarts'
import { themeChangeBus } from '@/theme'
import { themeChartColors } from '@/utils/theme-colors'
import { ElMessage, ElMessageBox } from 'element-plus'
import { addExpense, listExpenses, getSummary, getSettlements, deleteExpense, resetExpenses, type Expense, type ExpenseSummary, type Settlement } from '@/api/expense'
import { FULL_REGIONS } from '@/utils/regions-full'

const props = defineProps<{ tripId?: number }>()

const summary = ref<ExpenseSummary | null>(null)
const expenseList = ref<Expense[]>([])
const settlements = ref<Settlement[]>([])
const showAdd = ref(false)
const tripId = ref(props.tripId || 1)

const addForm = ref({ title: '', category: 'food', amount: 0, payDate: new Date().toISOString().slice(0, 10), payer: '', participants: '', note: '', city: '' })

// 城市下拉选项
// 全国省份-城市数据集：省份可选「全省」，城市按省分组，filterable 输入即筛选
const fullRegions = FULL_REGIONS

const pieChartRef = ref<HTMLElement>()
const barChartRef = ref<HTMLElement>()
let pieChart: echarts.ECharts | null = null
let barChart: echarts.ECharts | null = null

const categoryLabels: Record<string, string> = { ticket: '门票', hotel: '住宿', food: '餐饮', transport: '交通', shopping: '购物', other: '其他' }
const categoryColors: Record<string, string> = { ticket: '#409eff', hotel: '#67c23a', food: '#e6a23c', transport: '#f56c6c', shopping: '#909399', other: '#c0c4cc' }

function categoryLabel(cat: string) { return categoryLabels[cat] || cat }

// ============ AA结算：按付款人分组，实时算出每人最终需要付给谁多少钱 ============
// 按付款人(from)分组结算明细，并汇总每人应付总额
const settleGroups = computed(() => {
  const map = new Map<string, { to: string; amount: number }[]>()
  for (const s of settlements.value) {
    if (!s.from || s.from === s.to) continue
    if (!map.has(s.from)) map.set(s.from, [])
    map.get(s.from)!.push({ to: s.to, amount: Number(s.amount) || 0 })
  }
  return Array.from(map.entries()).map(([from, rows]) => ({
    from,
    total: rows.reduce((sum, r) => sum + r.amount, 0),
    rows,
  }))
})

// 每人收支摘要：balance = 已付 - 应摊，正=应收，负=应付，0=持平
const balanceList = computed(() => {
  const bal = summary.value?.balance || {}
  return Object.entries(bal)
    .map(([name, v]) => {
      const b = Number(v) || 0
      return { name, pay: b < 0 ? -b : 0, receive: b > 0 ? b : 0, even: Math.abs(b) < 0.005 }
    })
    .sort((x, y) => y.pay - x.pay || y.receive - x.receive || x.name.localeCompare(y.name))
})

const receiversText = computed(() =>
  balanceList.value.filter(p => p.receive > 0).map(p => `${p.name} 收款 ¥${p.receive.toFixed(2)}`).join('、')
)

const perPersonText = computed(() => {
  const pp = Number(summary.value?.perPerson) || 0
  return pp.toFixed(2)
})

function renderPie() {
  if (!pieChartRef.value || !summary.value) return
  if (!pieChart) pieChart = echarts.init(pieChartRef.value)
  const colors = themeChartColors()
  const data = Object.entries(summary.value.byCategory).map(([k, v]) => ({ name: categoryLabels[k] || k, value: v, itemStyle: { color: categoryColors[k] } }))
  pieChart.setOption({
    tooltip: { trigger: 'item', formatter: '{b}: ¥{c} ({d}%)' },
    series: [{
      type: 'pie',
      radius: ['40%', '70%'],
      data,
      label: { formatter: '{b}\n{d}%', color: colors.textStrong }
    }]
  })
}

function renderBar() {
  if (!barChartRef.value || !summary.value) return
  if (!barChart) barChart = echarts.init(barChartRef.value)
  const colors = themeChartColors()
  const entries = Object.entries(summary.value.byPayer)
  barChart.setOption({
    tooltip: { trigger: 'axis' },
    xAxis: {
      type: 'category',
      data: entries.map(e => e[0]),
      axisLabel: { color: colors.text },
      axisLine: { lineStyle: { color: colors.line } }
    },
    yAxis: {
      type: 'value',
      name: '元',
      axisLabel: { color: colors.text },
      splitLine: { lineStyle: { color: colors.split } }
    },
    series: [{ type: 'bar', data: entries.map(e => e[1]), itemStyle: { color: colors.primary }, barWidth: '50%' }],
    grid: { left: 50, right: 20, top: 30, bottom: 30 }
  })
}

async function loadData() {
  const [listRes, sumRes, setRes] = await Promise.all([
    listExpenses({ tripId: tripId.value }),
    getSummary(tripId.value),
    getSettlements(tripId.value)
  ])
  expenseList.value = listRes.data || []
  summary.value = sumRes.data
  settlements.value = setRes.data || []
  await nextTick()
  renderPie()
  renderBar()
}

async function doAdd() {
  if (!addForm.value.title || addForm.value.amount <= 0) { ElMessage.warning('请填写项目和金额'); return }
  await addExpense({ ...addForm.value, tripId: tripId.value })
  ElMessage.success('已记录')
  showAdd.value = false
  addForm.value = { title: '', category: 'food', amount: 0, payDate: new Date().toISOString().slice(0, 10), payer: addForm.value.payer, participants: '', note: '', city: '' }
  await loadData()
}

async function doDelete(id: number) {
  await deleteExpense(id)
  ElMessage.success('已删除')
  await loadData()
}

const selectedRows = ref<Expense[]>([])

function onSelectionChange(rows: Expense[]) {
  selectedRows.value = rows
}

async function doBatchDelete() {
  if (!selectedRows.value.length) return
  try {
    await ElMessageBox.confirm(`确定删除选中的 ${selectedRows.value.length} 条记录？`, '提示', { type: 'warning' })
  } catch { return }
  for (const row of selectedRows.value) {
    await deleteExpense(row.id)
  }
  ElMessage.success('已删除选中记录')
  await loadData()
}

async function doReset() {
  try {
    await ElMessageBox.confirm('确定清空当前行程的全部消费记录？此操作不可恢复。', '重置账单', { type: 'warning' })
  } catch { return }
  await resetExpenses(tripId.value)
  ElMessage.success('账单已重置')
  await loadData()
}

function resetAddForm() {
  addForm.value = { title: '', category: 'food', amount: 0, payDate: new Date().toISOString().slice(0, 10), payer: addForm.value.payer, participants: '', note: '', city: '' }
}

let unsubscribeTheme: (() => void) | null = null

onMounted(() => {
  loadData()
  unsubscribeTheme = themeChangeBus.subscribe(() => {
    if (summary.value) {
      renderPie()
      renderBar()
    }
  })
})
onUnmounted(() => {
  if (unsubscribeTheme) {
    unsubscribeTheme()
    unsubscribeTheme = null
  }
  pieChart?.dispose()
  pieChart = null
  barChart?.dispose()
  barChart = null
})
watch(() => props.tripId, () => { if (props.tripId) { tripId.value = props.tripId; loadData() } })
</script>

<style scoped>
.expense-page { padding: 0; }
.stats-row { display: flex; gap: 12px; margin-bottom: 12px; }
.stat-card { flex: 1; text-align: center; }
.stat-action { flex: 0 0 auto; display: flex; align-items: center; justify-content: center; }
.header-actions { display: flex; gap: 8px; }
.stat-val { font-size: 24px; font-weight: bold; color: var(--wenlv-primary); }
.stat-label { font-size: 13px; color: var(--wenlv-muted); margin-top: 4px; }
.main-row { display: flex; gap: 12px; }
.charts-col { width: 400px; flex-shrink: 0; }
.list-col { flex: 1; }
.card-title { font-weight: bold; }
.card-header { display: flex; justify-content: space-between; align-items: center; }
.chart-box { height: 250px; }
.settle-sub { font-size: 12px; font-weight: normal; color: #909399; margin-left: 6px; }
.settle-groups { display: flex; flex-direction: column; gap: 10px; }
.settle-person { background: var(--wenlv-soft-bg); border-radius: 6px; padding: 8px 12px; }
.sp-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 4px; }
.sp-name { font-weight: 600; color: #f56c6c; font-size: 15px; }
.sp-total { font-size: 13px; color: var(--wenlv-text); }
.sp-total b { color: var(--wenlv-primary); font-size: 15px; }
.sp-row { display: flex; align-items: center; gap: 8px; padding: 3px 0 3px 14px; }
.sp-arrow { color: var(--wenlv-muted); }
.sp-to { font-weight: 500; color: #67c23a; }
.sp-amt { margin-left: auto; font-weight: bold; color: var(--wenlv-primary); }
.settle-receivers { margin-top: 4px; font-size: 13px; }
.sr-label { color: #909399; }
.sr-text { color: #67c23a; font-weight: 500; }
.settle-even { color: #67c23a; font-size: 14px; padding: 8px 0; text-align: center; }
</style>
