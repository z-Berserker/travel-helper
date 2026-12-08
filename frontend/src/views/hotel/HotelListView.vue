<template>
  <div class="hotel-page">
    <!-- 顶部入口 -->
    <div class="top-bar">
      <span class="tip">酒店性价比排行 + 携程预订，一站式觅行云小游服务</span>
    </div>

    <!-- 筛选栏 -->
    <div class="filter-bar">
      <el-cascader
        v-model="regionValue"
        :options="regionOptions"
        :props="{ checkStrictly: true }"
        placeholder="选择省份 / 城市"
        clearable
        filterable
        style="width: 220px"
        @change="reload"
      />
      <el-autocomplete
        v-model="keyword"
        :fetch-suggestions="fetchHotelSuggs"
        value-key="value"
        placeholder="搜索酒店名/地址/标签"
        clearable
        style="width: 220px"
        @keyup.enter="reload"
        @clear="reload"
        @select="onHotelPick"
      >
        <template #default="{ item }">
          <div class="kw-sugg"><span class="kw-name">{{ item.value }}</span><span v-if="item.sub" class="kw-sub">{{ item.sub }}</span></div>
        </template>
      </el-autocomplete>
      <el-select v-model="priceRange" placeholder="价格区间" clearable style="width: 140px" @change="reload">
        <el-option label="不限" value="" />
        <el-option label="¥300以下" value="0-300" />
        <el-option label="¥300-600" value="300-600" />
        <el-option label="¥600-1000" value="600-1000" />
        <el-option label="¥1000以上" value="1000-99999" />
      </el-select>
      <el-button type="primary" @click="reload">查询</el-button>
      <el-button @click="resetFilter">重置</el-button>
    </div>

    <!-- 性价比推荐排行 -->
    <div class="section">
      <h3 class="section-title">🏆 性价比推荐排行</h3>
      <div v-loading="loadingRecommend" class="rank-list">
        <div v-for="(item, idx) in recommendList" :key="item.id" class="rank-card" @click="goDetail(item.id)">
          <div class="rank-no" :class="rankClass(idx)">{{ idx + 1 }}</div>
          <el-image class="cover" :src="coverUrl(item)" fit="cover" lazy>
            <template #error><div class="cover-fallback">🏨</div></template>
          </el-image>
          <div class="card-body">
            <div class="card-head">
              <span class="hotel-name">{{ item.name }}</span>
              <el-rate :model-value="item.rating || 0" disabled size="small" />
              <span class="star-tag" v-if="item.star">{{ '★'.repeat(item.star) }}</span>
            </div>
            <div class="card-meta">
              <span class="meta-item"><el-icon><Location /></el-icon>{{ item.city }} · {{ item.address }}</span>
              <span class="meta-item" v-if="item.distance != null">距景区 {{ item.distance }}km</span>
              <span class="meta-item">月销 {{ item.sales || 0 }}</span>
              <span class="meta-item" v-if="item.commentCount">{{ item.commentCount }}条评论</span>
            </div>
            <div class="card-tags" v-if="item.tags">
              <el-tag v-for="t in item.tags.split(',').slice(0,4)" :key="t" size="small" effect="plain">{{ t }}</el-tag>
            </div>
            <div class="card-foot">
              <div class="price-box">
                <span class="price">¥{{ item.price }}</span>
                <span class="origin" v-if="item.originalPrice && item.originalPrice > item.price">¥{{ item.originalPrice }}</span>
                <span class="discount" v-if="item.originalPrice && item.originalPrice > item.price">
                  {{ Math.round((item.price / item.originalPrice) * 100) }}折
                </span>
              </div>
              <div class="score-box"><span class="score-label">性价比</span><span class="score-val">{{ item.score }}</span></div>
              <el-button type="warning" size="small" @click.stop="goCtrip(item)">携程预订</el-button>
              <el-button size="small" @click.stop="goDetail(item.id)">详情</el-button>
            </div>
          </div>
        </div>
        <el-empty v-if="!loadingRecommend && recommendList.length === 0" description="暂无推荐数据" />
      </div>
    </div>

    <!-- 全部酒店分页 -->
    <div class="section">
      <h3 class="section-title">📋 全部酒店</h3>
      <div v-loading="loadingPage" class="hotel-grid">
        <div v-for="item in pageList" :key="item.id" class="hotel-card" @click="goDetail(item.id)">
          <el-image class="cover" :src="coverUrl(item)" fit="cover" lazy>
            <template #error><div class="cover-fallback">🏨</div></template>
          </el-image>
          <div class="hc-content">
            <div class="hc-name">{{ item.name }}</div>
            <div class="hc-meta">{{ item.city }} · {{ item.star }}★ · 评分 {{ item.rating }}</div>
            <div class="hc-price">¥{{ item.price }} <span class="hc-sales">月销{{ item.sales || 0 }}</span></div>
          </div>
        </div>
      </div>
      <el-pagination
        v-model:current-page="pageNum" v-model:page-size="pageSize"
        :total="total" layout="prev, pager, next, total"
        @current-change="loadPage" class="pager" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Location } from '@element-plus/icons-vue'
import { listHotels, recommend, type Hotel } from '@/api/hotel'
import { FULL_REGIONS } from '@/utils/regions-full'
import { buildCtripUrl } from '@/utils/ctrip'

const router = useRouter()
/** 级联选中值：['山西'] = 全省；['山西','太原'] = 城市；[] = 不筛选 */
const regionValue = ref<string[]>([])
const keyword = ref('')

/** 级联选项：省份为一级节点（checkStrictly 可直接选省），城市收进其下二级展开 */
const regionOptions = computed(() =>
  FULL_REGIONS.map(g => ({
    value: g.province,
    label: g.province,
    children: g.cities.length ? g.cities.map(c => ({ value: c, label: c })) : undefined
  }))
)

/** 城市筛选参数：选省份时自动展开为全省城市集合（后端 cities IN 查询） */
const cityParam = computed(() => {
  const v = regionValue.value
  if (!v.length) return { city: undefined as string | undefined, cities: undefined as string | undefined }
  if (v.length === 1) {
    // 选省份：cities 拼出空串时回退为该省市本身的 city 精确查询，否则会丢失过滤条件变成全库推荐
    // （直辖市/港澳台在 FULL_REGIONS 里 cities 为空数组）
    const cities = FULL_REGIONS.find(g => g.province === v[0])?.cities.filter(c => c && c.trim()).join(',') || ''
    if (cities) return { city: undefined as string | undefined, cities }
    return { city: v[0], cities: undefined as string | undefined }
  }
  // 选具体城市
  return { city: v[v.length - 1], cities: undefined as string | undefined }
})
const priceRange = ref('')
const recommendList = ref<Hotel[]>([])
const pageList = ref<Hotel[]>([])
const loadingRecommend = ref(false)
const loadingPage = ref(false)
const pageNum = ref(1)
const pageSize = ref(12)
const total = ref(0)

function coverUrl(h: Hotel): string {
  return h.coverImageSigned || h.coverImage || ''
}

async function loadRecommend() {
  loadingRecommend.value = true
  try {
    const res = await recommend({ city: cityParam.value.city, cities: cityParam.value.cities, keyword: keyword.value || undefined, limit: 10 })
    let list = res.data || []
    if (priceRange.value) {
      const [a, b] = priceRange.value.split('-').map(Number)
      list = list.filter((h) => h.price >= a && h.price <= b)
    }
    recommendList.value = list
  } catch { ElMessage.error('加载推荐失败') } finally { loadingRecommend.value = false }
}

async function loadPage() {
  loadingPage.value = true
  try {
    let minP: number | undefined, maxP: number | undefined
    if (priceRange.value) { const [a, b] = priceRange.value.split('-').map(Number); minP = a; maxP = b }
    const res = await listHotels({ page: pageNum.value, size: pageSize.value, city: cityParam.value.city, cities: cityParam.value.cities, keyword: keyword.value || undefined, minPrice: minP, maxPrice: maxP })
    pageList.value = res.data.records || []
    total.value = res.data.total || 0
  } catch { ElMessage.error('加载列表失败') } finally { loadingPage.value = false }
}

function reload() { loadRecommend(); pageNum.value = 1; loadPage() }

// ---- 关键字下拉补齐：按关键字查酒店名 ----
async function fetchHotelSuggs(qs: string, cb: (arr: { value: string; sub?: string }[]) => void) {
  const k = (qs || '').trim()
  if (!k) { cb([]); return }
  try {
    const res = await listHotels({ page: 1, size: 6, keyword: k })
    cb((res.data?.records || []).map((h: Hotel) => ({ value: h.name, sub: h.city })))
  } catch { cb([]) }
}
function onHotelPick(item: { value: string }) { keyword.value = item.value; reload() }
function resetFilter() { regionValue.value = []; keyword.value = ''; priceRange.value = ''; reload() }
function rankClass(idx: number) { return idx === 0 ? 'gold' : idx === 1 ? 'silver' : idx === 2 ? 'bronze' : '' }
function goCtrip(h: Hotel) {
  const url = buildCtripUrl(h)
  // 注意：window.open 带 'noopener' 特性串时返回值恒为 null，不能用来判断是否被拦截
  const win = window.open(url, '_blank')
  if (win) {
    win.opener = null // 手动断开 opener 引用，等效 noopener
  } else {
    // 浏览器真正拦截弹窗时直接当前页跳转兜底
    window.location.href = url
  }
}
function goDetail(id: number) { router.push(`/hotels/${id}`) }

onMounted(() => { reload() })
</script>

<style scoped>
.hotel-page { display: flex; flex-direction: column; gap: 16px; }

/* 关键字下拉补齐 */
.kw-sugg { display: flex; align-items: center; gap: 8px; }
.kw-name { flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.kw-sub { flex-shrink: 0; font-size: 11px; color: var(--wenlv-muted); max-width: 120px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.top-bar { background: var(--wenlv-card-bg); border-radius: 8px; padding: 12px 16px; display: flex; align-items: center; gap: 12px; }
.tip { font-size: 13px; color: var(--wenlv-muted); }
.filter-bar { background: var(--wenlv-card-bg); border-radius: 8px; padding: 16px; display: flex; gap: 12px; flex-wrap: wrap; }
.section { background: var(--wenlv-card-bg); border-radius: 8px; padding: 16px 20px; }
.section-title { margin: 0 0 12px; font-size: 16px; }
.rank-list { display: flex; flex-direction: column; gap: 12px; }
.rank-card { display: flex; gap: 14px; align-items: stretch; padding: 12px; border-radius: 8px; border: 1px solid #f0f0f0; cursor: pointer; transition: box-shadow .2s; }
.rank-card:hover { box-shadow: 0 4px 12px rgba(0,0,0,.08); }
.rank-no { width: 32px; display: flex; align-items: center; justify-content: center; font-size: 18px; font-weight: 700; color: var(--wenlv-muted); border-radius: 6px; background: var(--wenlv-soft-bg); flex-shrink: 0; }
.rank-no.gold { background: linear-gradient(135deg,#ffd700,#ffb700); color: #fff; }
.rank-no.silver { background: linear-gradient(135deg,#c0c0c0,#a8a8a8); color: #fff; }
.rank-no.bronze { background: linear-gradient(135deg,#cd7f32,#b8732a); color: #fff; }
.cover { width: 120px; height: 90px; border-radius: 6px; flex-shrink: 0; }
.cover-fallback { width: 100%; height: 100%; display: flex; align-items: center; justify-content: center; font-size: 32px; background: var(--wenlv-soft-bg); }
.card-body { flex: 1; display: flex; flex-direction: column; gap: 6px; min-width: 0; }
.card-head { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.hotel-name { font-size: 15px; font-weight: 600; }
.star-tag { color: #ffb400; font-size: 12px; }
.card-meta { display: flex; gap: 14px; font-size: 12px; color: var(--wenlv-muted); flex-wrap: wrap; }
.meta-item { display: flex; align-items: center; gap: 3px; }
.card-tags { display: flex; gap: 5px; flex-wrap: wrap; }
.card-foot { display: flex; align-items: center; gap: 16px; margin-top: 2px; }
.price-box { display: flex; align-items: baseline; gap: 6px; }
.price { font-size: 20px; font-weight: 700; color: #ff4d4f; }
.origin { font-size: 12px; color: var(--wenlv-muted); text-decoration: line-through; }
.discount { font-size: 11px; color: #ff4d4f; background: #fff1f0; padding: 1px 5px; border-radius: 3px; }
.score-box { display: flex; align-items: baseline; gap: 3px; }
.score-label { font-size: 11px; color: var(--wenlv-muted); }
.score-val { font-size: 16px; font-weight: 700; color: #52c41a; }
.hotel-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(240px, 1fr)); gap: 14px; }
.hotel-card { border: 1px solid #f0f0f0; border-radius: 8px; overflow: hidden; cursor: pointer; transition: box-shadow .2s; }
.hotel-card:hover { box-shadow: 0 4px 12px rgba(0,0,0,.08); }
.hotel-card .cover { width: 100%; height: 140px; border-radius: 0; }
.hc-content { padding: 10px 12px; }
.hc-name { font-size: 14px; font-weight: 600; margin-bottom: 4px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
.hc-meta { font-size: 12px; color: var(--wenlv-muted); margin-bottom: 6px; }
.hc-price { font-size: 16px; font-weight: 700; color: #ff4d4f; }
.hc-sales { font-size: 11px; color: var(--wenlv-muted); font-weight: 400; margin-left: 6px; }
.pager { margin-top: 16px; justify-content: center; }
</style>
