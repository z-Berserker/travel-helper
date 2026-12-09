<template>
  <div v-loading="loading" class="detail-page">
    <template v-if="hotel">
      <!-- 基本信息 -->
      <div class="info-card">
        <el-image class="cover" :src="coverUrl" fit="cover">
          <template #error><div class="cover-fallback">🏨</div></template>
        </el-image>
        <div class="info-body">
          <div class="info-name">
            <h2>{{ hotel.name }}</h2>
            <span class="star" v-if="hotel.star">{{ '★'.repeat(hotel.star) }}</span>
            <el-rate :model-value="hotel.rating || 0" disabled show-score />
          </div>
          <div class="info-meta">
            <span><el-icon><Location /></el-icon> {{ hotel.city }} · {{ hotel.address }}</span>
            <span v-if="hotel.phone">📞 {{ hotel.phone }}</span>
            <span v-if="hotel.distance != null">距景区 {{ hotel.distance }}km</span>
            <span>月销 {{ hotel.sales || 0 }}</span>
            <span v-if="hotel.commentCount">{{ hotel.commentCount }}条评论</span>
          </div>
          <div class="info-tags" v-if="hotel.tags">
            <el-tag v-for="t in hotel.tags.split(',')" :key="t" size="small" effect="plain">{{ t }}</el-tag>
          </div>
          <div class="info-facilities" v-if="hotel.facilities">
            <span class="fac-label">设施：</span>
            <el-tag v-for="f in hotel.facilities.split(',')" :key="f" size="small" type="info" effect="plain">{{ f }}</el-tag>
          </div>
          <div class="info-desc" v-if="hotel.description">{{ hotel.description }}</div>
          <div class="info-action">
            <div class="price-box">
              <span class="price">¥{{ hotel.price }}</span>
              <span class="origin" v-if="hotel.originalPrice && hotel.originalPrice > hotel.price">¥{{ hotel.originalPrice }}</span>
            </div>
            <el-button type="warning" size="large" @click="goCtrip">
              <el-icon><ShoppingCart /></el-icon> 携程预订
            </el-button>
          </div>
          <div class="booking-tip">
            预订在携程完成（本 Demo 跳到携程酒店搜索页，不代下单）；如未自动打开，请允许弹窗或
            <a :href="ctripUrl" target="_blank" rel="noopener">点此手动打开</a>。
          </div>
        </div>
      </div>

      <!-- 价格日历 -->
      <div class="section">
        <h3>📅 价格日历（未来30天，周末上浮）</h3>
        <div class="price-calendar">
          <div v-for="day in priceCalendar" :key="day.priceDate" class="cal-day" :class="{ weekend: day.isWeekend, low: day.stock < 5 }">
            <div class="cal-date">{{ formatDate(day.priceDate) }}</div>
            <div class="cal-week">{{ formatWeek(day.priceDate) }}</div>
            <div class="cal-price">¥{{ day.price }}</div>
            <div class="cal-stock">余{{ day.stock }}</div>
          </div>
        </div>
      </div>

      <!-- 评论 -->
      <div class="section">
        <h3>💬 用户评论（{{ reviews.length }}条）</h3>
        <div class="review-form">
          <el-input v-model="reviewForm.userName" placeholder="你的昵称" style="width: 140px" />
          <el-rate v-model="reviewForm.rating" />
          <el-input v-model="reviewForm.content" placeholder="写下你的评价..." style="flex:1" />
          <el-button type="primary" @click="submitReview">发表</el-button>
        </div>
        <div class="review-list">
          <div v-for="r in reviews" :key="r.id" class="review-item">
            <div class="rv-head">
              <span class="rv-user">{{ r.userName }}</span>
              <el-rate :model-value="r.rating" disabled size="small" />
              <span class="rv-time">{{ r.createTime?.slice(0, 10) }}</span>
            </div>
            <div class="rv-content">{{ r.content }}</div>
          </div>
          <el-empty v-if="reviews.length === 0" description="暂无评论，快来发表第一条" :image-size="60" />
        </div>
      </div>
    </template>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref, computed } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Location, ShoppingCart } from '@element-plus/icons-vue'
import { addReview, getHotelDetail, type Hotel, type HotelPriceCalendar, type HotelReview } from '@/api/hotel'
import { buildCtripUrl } from '@/utils/ctrip'

const route = useRoute()
const loading = ref(false)
const hotel = ref<Hotel | null>(null)
const priceCalendar = ref<HotelPriceCalendar[]>([])
const reviews = ref<HotelReview[]>([])
const reviewForm = ref({ userName: '', rating: 5, content: '' })

const coverUrl = computed(() => hotel.value?.coverImageSigned || hotel.value?.coverImage || '')
const ctripUrl = computed(() => hotel.value ? buildCtripUrl(hotel.value) : 'https://hotels.ctrip.com/')

async function load() {
  const id = Number(route.params.id)
  if (!id) return
  loading.value = true
  try {
    const res = await getHotelDetail(id)
    hotel.value = res.data.hotel
    priceCalendar.value = res.data.priceCalendar || []
    reviews.value = res.data.reviews || []
  } catch { ElMessage.error('加载详情失败') } finally { loading.value = false }
}

function formatDate(d: string) { return d.slice(5) }
function formatWeek(d: string) {
  const days = ['日', '一', '二', '三', '四', '五', '六']
  return '周' + days[new Date(d).getDay()]
}

function goCtrip() {
  const url = ctripUrl.value
  // 注意：window.open 带 'noopener' 特性串时返回值恒为 null，不能用来判断是否被拦截
  const win = window.open(url, '_blank')
  if (win) {
    win.opener = null // 手动断开 opener 引用，等效 noopener
    ElMessage.info('已在新窗口打开携程预订页')
  } else {
    // 浏览器真正拦截弹窗时直接当前页跳转兜底，不让用户卡住
    window.location.href = url
  }
}

async function submitReview() {
  if (!reviewForm.value.userName.trim() || !reviewForm.value.content.trim()) {
    ElMessage.warning('请填写昵称和评论内容')
    return
  }
  try {
    const res = await addReview(Number(route.params.id), reviewForm.value)
    reviews.value.unshift(res.data)
    reviewForm.value.content = ''
    ElMessage.success('评论发表成功')
  } catch { ElMessage.error('发表失败') }
}

onMounted(load)
</script>

<style scoped>
.detail-page { display: flex; flex-direction: column; gap: 16px; }
.info-card { background: var(--wenlv-card-bg); border-radius: 8px; padding: 20px; display: flex; gap: 24px; }
.cover { width: 320px; height: 200px; border-radius: 8px; flex-shrink: 0; }
.cover-fallback { width: 100%; height: 100%; display: flex; align-items: center; justify-content: center; font-size: 48px; background: var(--wenlv-soft-bg); border-radius: 8px; }
.info-body { flex: 1; display: flex; flex-direction: column; gap: 10px; }
.info-name { display: flex; align-items: center; gap: 12px; }
.info-name h2 { margin: 0; font-size: 22px; }
.star { color: #ffb400; font-size: 16px; }
.info-meta { display: flex; gap: 18px; font-size: 13px; color: var(--wenlv-muted); flex-wrap: wrap; }
.info-meta span { display: flex; align-items: center; gap: 4px; }
.info-tags, .info-facilities { display: flex; gap: 6px; flex-wrap: wrap; align-items: center; }
.fac-label { font-size: 13px; color: var(--wenlv-muted); }
.info-desc { font-size: 14px; line-height: 1.6; color: var(--wenlv-muted); }
.info-action { display: flex; align-items: center; gap: 16px; margin-top: 8px; }
.booking-tip { font-size: 12px; color: var(--wenlv-muted); margin-top: 4px; }
.booking-tip a { color: var(--wenlv-primary); }
.price-box { display: flex; align-items: baseline; gap: 8px; }
.price { font-size: 28px; font-weight: 700; color: #ff4d4f; }
.origin { font-size: 14px; color: var(--wenlv-muted); text-decoration: line-through; }
.section { background: var(--wenlv-card-bg); border-radius: 8px; padding: 20px; }
.section h3 { margin: 0 0 16px; font-size: 16px; }
.price-calendar { display: grid; grid-template-columns: repeat(auto-fill, minmax(90px, 1fr)); gap: 8px; }
.cal-day { border: 1px solid var(--wenlv-border); border-radius: 6px; padding: 8px; text-align: center; }
.cal-day.weekend { background: color-mix(in srgb, #ff7a45 12%, var(--wenlv-card-bg)); border-color: color-mix(in srgb, #ff7a45 30%, var(--wenlv-card-bg)); }
.cal-day.low { background: color-mix(in srgb, #52c41a 10%, var(--wenlv-card-bg)); }
.cal-date { font-size: 13px; font-weight: 600; }
.cal-week { font-size: 11px; color: var(--wenlv-muted); }
.cal-day.weekend .cal-week { color: #ff7a45; }
.cal-price { font-size: 15px; font-weight: 700; color: #ff4d4f; margin-top: 4px; }
.cal-stock { font-size: 11px; color: var(--wenlv-muted); }
.review-form { display: flex; gap: 10px; align-items: center; margin-bottom: 16px; }
.review-list { display: flex; flex-direction: column; gap: 12px; }
.review-item { padding: 12px; border-radius: 6px; background: var(--wenlv-soft-bg); }
.rv-head { display: flex; align-items: center; gap: 10px; margin-bottom: 6px; }
.rv-user { font-weight: 600; font-size: 14px; }
.rv-time { font-size: 12px; color: var(--wenlv-muted); margin-left: auto; }
.rv-content { font-size: 14px; line-height: 1.6; }
</style>
