<template>
  <div class="hotel-page">
    <!-- 筛选栏 -->
    <div class="filter-bar">
      <el-select v-model="city" placeholder="选择城市" clearable style="width: 140px" @change="loadRecommend">
        <el-option v-for="c in cities" :key="c" :label="c" :value="c" />
      </el-select>
      <el-input v-model="keyword" placeholder="搜索酒店名/地址/标签" clearable style="width: 220px"
        @keyup.enter="loadRecommend" @clear="loadRecommend" />
      <el-select v-model="priceRange" placeholder="价格区间" clearable style="width: 140px" @change="loadRecommend">
        <el-option label="不限" value="" />
        <el-option label="¥300以下" value="0-300" />
        <el-option label="¥300-600" value="300-600" />
        <el-option label="¥600-1000" value="600-1000" />
        <el-option label="¥1000以上" value="1000-99999" />
      </el-select>
      <el-button type="primary" @click="loadRecommend">查询排行</el-button>
      <el-button @click="resetFilter">重置</el-button>
      <div class="filter-tip">
        <el-icon><InfoFilled /></el-icon>
        性价比 = 评分(60%) + 销量(20%) + 价格优势(20%)，点击「去美团预订」跳转美团酒店
      </div>
    </div>

    <!-- 排行榜 -->
    <div v-loading="loading" class="rank-list">
      <div v-for="(item, idx) in hotels" :key="item.id" class="rank-card">
        <div class="rank-no" :class="rankClass(idx)">{{ idx + 1 }}</div>
        <div class="card-body">
          <div class="card-head">
            <span class="hotel-name">{{ item.name }}</span>
            <el-rate :model-value="item.rating || 0" disabled size="small" show-score score-template="{value}" />
            <span class="star-tag" v-if="item.star">{{ '★'.repeat(item.star) }}</span>
          </div>
          <div class="card-meta">
            <span class="meta-item"><el-icon><Location /></el-icon>{{ item.city }} · {{ item.address }}</span>
            <span class="meta-item" v-if="item.distance != null">距景区 {{ item.distance }}km</span>
            <span class="meta-item">月销 {{ item.sales || 0 }}</span>
          </div>
          <div class="card-tags" v-if="item.tags">
            <el-tag v-for="t in item.tags.split(',')" :key="t" size="small" effect="plain" class="tag">{{ t }}</el-tag>
          </div>
          <div class="card-foot">
            <div class="price-box">
              <span class="price">¥{{ item.price }}</span>
              <span class="origin" v-if="item.originalPrice && item.originalPrice > item.price">¥{{ item.originalPrice }}</span>
              <span class="discount" v-if="item.originalPrice && item.originalPrice > item.price">
                {{ Math.round((item.price / item.originalPrice) * 100) }}折
              </span>
            </div>
            <div class="score-box">
              <span class="score-label">性价比</span>
              <span class="score-val">{{ item.score }}</span>
            </div>
            <el-button type="warning" class="meituan-btn" @click="goMeituan(item)">
              <el-icon><ShoppingCart /></el-icon>去美团预订
            </el-button>
          </div>
        </div>
      </div>
      <el-empty v-if="!loading && hotels.length === 0" description="暂无酒店数据，请先执行 sql/03_hotel_extend.sql 导入种子数据" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import { InfoFilled, Location, ShoppingCart } from '@element-plus/icons-vue'
import { listCities, recommend, type Hotel } from '@/api/hotel'

const cities = ref<string[]>([])
const city = ref('')
const keyword = ref('')
const priceRange = ref('')
const hotels = ref<Hotel[]>([])
const loading = ref(false)

async function loadCities() {
  try {
    const res = await listCities()
    cities.value = res.data || []
  } catch {
    // 忽略
  }
}

async function loadRecommend() {
  loading.value = true
  try {
    let minPrice: number | undefined
    let maxPrice: number | undefined
    if (priceRange.value) {
      const [a, b] = priceRange.value.split('-')
      minPrice = Number(a)
      maxPrice = Number(b)
    }
    // 性价比推荐接口暂不支持价格区间，先取全部再前端过滤
    const res = await recommend({ city: city.value || undefined, keyword: keyword.value || undefined, limit: 50 })
    let list = res.data || []
    if (minPrice != null) {
      list = list.filter((h) => h.price >= minPrice! && h.price <= maxPrice!)
    }
    hotels.value = list
  } catch (e) {
    ElMessage.error('加载酒店排行失败')
  } finally {
    loading.value = false
  }
}

function resetFilter() {
  city.value = ''
  keyword.value = ''
  priceRange.value = ''
  loadRecommend()
}

function rankClass(idx: number) {
  if (idx === 0) return 'gold'
  if (idx === 1) return 'silver'
  if (idx === 2) return 'bronze'
  return ''
}

function goMeituan(hotel: Hotel) {
  const url = hotel.meituanUrl || 'https://hotel.meituan.com/'
  window.open(url, '_blank')
}

onMounted(async () => {
  await loadCities()
  await loadRecommend()
})
</script>

<style scoped>
.hotel-page {
  display: flex;
  flex-direction: column;
  gap: 16px;
}

.filter-bar {
  background: #fff;
  border-radius: 8px;
  padding: 16px;
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.filter-tip {
  width: 100%;
  font-size: 12px;
  color: var(--wenlv-muted);
  display: flex;
  align-items: center;
  gap: 4px;
  margin-top: 4px;
}

.rank-list {
  display: flex;
  flex-direction: column;
  gap: 12px;
}

.rank-card {
  background: #fff;
  border-radius: 8px;
  padding: 16px 20px;
  display: flex;
  gap: 16px;
  align-items: stretch;
  box-shadow: 0 1px 3px rgba(0, 0, 0, 0.04);
  transition: box-shadow 0.2s;
}

.rank-card:hover {
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.08);
}

.rank-no {
  width: 36px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 20px;
  font-weight: 700;
  color: var(--wenlv-muted);
  border-radius: 6px;
  background: #f5f7fa;
  flex-shrink: 0;
}

.rank-no.gold {
  background: linear-gradient(135deg, #ffd700, #ffb700);
  color: #fff;
}

.rank-no.silver {
  background: linear-gradient(135deg, #c0c0c0, #a8a8a8);
  color: #fff;
}

.rank-no.bronze {
  background: linear-gradient(135deg, #cd7f32, #b8732a);
  color: #fff;
}

.card-body {
  flex: 1;
  display: flex;
  flex-direction: column;
  gap: 8px;
  min-width: 0;
}

.card-head {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
}

.hotel-name {
  font-size: 16px;
  font-weight: 600;
}

.star-tag {
  color: #ffb400;
  font-size: 13px;
}

.card-meta {
  display: flex;
  gap: 16px;
  font-size: 13px;
  color: var(--wenlv-muted);
  flex-wrap: wrap;
}

.meta-item {
  display: flex;
  align-items: center;
  gap: 4px;
}

.card-tags {
  display: flex;
  gap: 6px;
  flex-wrap: wrap;
}

.tag {
  border-radius: 4px;
}

.card-foot {
  display: flex;
  align-items: center;
  gap: 20px;
  margin-top: 4px;
}

.price-box {
  display: flex;
  align-items: baseline;
  gap: 8px;
}

.price {
  font-size: 22px;
  font-weight: 700;
  color: #ff4d4f;
}

.origin {
  font-size: 13px;
  color: var(--wenlv-muted);
  text-decoration: line-through;
}

.discount {
  font-size: 12px;
  color: #ff4d4f;
  background: #fff1f0;
  padding: 1px 6px;
  border-radius: 4px;
}

.score-box {
  display: flex;
  align-items: baseline;
  gap: 4px;
}

.score-label {
  font-size: 12px;
  color: var(--wenlv-muted);
}

.score-val {
  font-size: 18px;
  font-weight: 700;
  color: #52c41a;
}

.meituan-btn {
  margin-left: auto;
}
</style>
