<template>
  <div v-loading="loading">
    <div class="page-card" v-if="attraction">
      <div class="page-header">
        <div>
          <h3 class="page-title">{{ attraction.name }}</h3>
          <p class="page-subtitle">{{ attraction.city }} · {{ attraction.level }} · {{ attraction.category }} · 评分 {{ attraction.rating }}</p>
        </div>
        <div class="head-actions">
          <el-button
            :type="checkedIn ? 'success' : 'warning'"
            @click="toggleCheckin"
          >
            {{ checkedIn ? '✅ 已打卡' : '📍 打卡' }}
          </el-button>
          <el-button @click="router.back()">返回</el-button>
        </div>
      </div>

      <el-image
        v-if="attraction.coverImageSigned || attraction.coverImage"
        :src="attraction.coverImageSigned || attraction.coverImage"
        :preview-src-list="previewImages"
        :initial-index="0"
        preview-teleported
        hide-on-click-modal
        fit="cover"
        class="hero clickable"
      >
        <template #error>
          <div class="hero-fallback">暂无封面</div>
        </template>
      </el-image>
      <p v-if="previewImages.length" class="image-tip">点击图片查看大图</p>

      <el-descriptions :column="2" border class="info">
        <el-descriptions-item label="所在城市">{{ attraction.city }}</el-descriptions-item>
        <el-descriptions-item label="等级">{{ attraction.level || '-' }}</el-descriptions-item>
        <el-descriptions-item label="分类">{{ attraction.category || '-' }}</el-descriptions-item>
        <el-descriptions-item label="开放时间">{{ attraction.openTime || '-' }}</el-descriptions-item>
        <el-descriptions-item label="门票价格">
          ￥{{ Number(attraction.ticketPrice || 0).toFixed(2) }}
        </el-descriptions-item>
        <el-descriptions-item label="评分">{{ attraction.rating }}</el-descriptions-item>
        <el-descriptions-item label="热度">{{ attraction.heat }}</el-descriptions-item>
        <el-descriptions-item label="地址">{{ attraction.address || '-' }}</el-descriptions-item>
        <el-descriptions-item label="经纬度" :span="2">
          {{ attraction.longitude || '-' }}, {{ attraction.latitude || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="简介" :span="2">
          {{ attraction.description || '暂无简介' }}
        </el-descriptions-item>
      </el-descriptions>

      <!-- 评论区 -->
      <div class="review-section">
        <div class="review-head">
          <h4>💬 游客评价（{{ reviews.length }}）</h4>
        </div>
        <div class="review-form">
          <div class="review-form-row">
            <span class="review-form-label">评分</span>
            <el-rate v-model="formRating" allow-half />
            <span class="review-form-score">{{ formRating.toFixed(1) }}</span>
          </div>
          <el-input
            v-model="formContent"
            type="textarea"
            :rows="3"
            maxlength="500"
            show-word-limit
            placeholder="分享你的游玩体验：人流量、拍照机位、避坑建议…"
          />
          <div class="review-form-actions">
            <el-button type="primary" size="small" :loading="posting" :disabled="!formContent.trim()" @click="submitReview">
              发表评价
            </el-button>
          </div>
        </div>
        <div v-if="!reviews.length" class="review-empty">还没有评价，来写下第一条吧~</div>
        <div v-for="r in reviews" :key="r.id" class="review-item">
          <div class="review-meta">
            <span class="review-user">{{ r.userName }}</span>
            <el-rate :model-value="Number(r.rating)" disabled size="small" />
            <span class="review-time">{{ (r.createTime || '').slice(0, 10) }}</span>
          </div>
          <p class="review-content">{{ r.content }}</p>
        </div>
      </div>

      <!-- 实时人流量面板 -->
      <CrowdPanel :attraction-id="Number(route.params.id)" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { getAttraction, type Attraction } from '@/api/attraction'
import {
  listAttractionReviews, addAttractionReview, hasCheckedIn, checkinAttraction, cancelCheckin,
  type AttractionReview
} from '@/api/attraction'
import CrowdPanel from './CrowdPanel.vue'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const attraction = ref<Attraction | null>(null)

const previewImages = computed(() => {
  const url = attraction.value?.coverImageSigned || attraction.value?.coverImage
  return url ? [url] : []
})

// ---- 评论区 ----
const reviews = ref<AttractionReview[]>([])
const formRating = ref(5)
const formContent = ref('')
const posting = ref(false)

async function loadReviews() {
  try {
    const res = await listAttractionReviews(route.params.id as string)
    reviews.value = res.data || []
  } catch { reviews.value = [] }
}

async function submitReview() {
  if (!formContent.value.trim()) return
  posting.value = true
  try {
    await addAttractionReview(route.params.id as string, {
      rating: formRating.value,
      content: formContent.value.trim()
    })
    ElMessage.success('评价已发表')
    formContent.value = ''
    formRating.value = 5
    await loadReviews()
    // 刷新均分
    const res = await getAttraction(route.params.id as string)
    attraction.value = res.data
  } catch { /* 拦截器已提示 */ } finally { posting.value = false }
}

// ---- 打卡 ----
const checkedIn = ref(false)

async function loadCheckinState() {
  try {
    const res = await hasCheckedIn(route.params.id as string)
    checkedIn.value = Boolean(res.data)
  } catch { checkedIn.value = false }
}

async function toggleCheckin() {
  const id = route.params.id as string
  try {
    if (checkedIn.value) {
      await cancelCheckin(id)
      checkedIn.value = false
      ElMessage.success('已取消打卡')
    } else {
      await checkinAttraction(id)
      checkedIn.value = true
      ElMessage.success('打卡成功！可在「我的足迹」查看足迹地图')
    }
  } catch { /* 拦截器已提示 */ }
}

onMounted(async () => {
  loading.value = true
  try {
    const result = await getAttraction(route.params.id as string)
    attraction.value = result.data
  } finally {
    loading.value = false
  }
  loadReviews()
  loadCheckinState()
})
</script>

<style scoped>
.hero {
  width: 100%;
  height: 280px;
  border-radius: 8px;
  margin-bottom: 8px;
}

.clickable {
  cursor: zoom-in;
}

.image-tip {
  margin: 0 0 20px;
  text-align: center;
  color: var(--wenlv-muted);
  font-size: 12px;
}

.hero-fallback {
  width: 100%;
  height: 280px;
  border-radius: 8px;
  margin-bottom: 20px;
  background: var(--wenlv-soft-bg);
  color: var(--wenlv-muted);
  font-size: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.info {
  margin-top: 8px;
}

.head-actions { display: flex; gap: 10px; }

/* ---- 评论区 ---- */
.review-section { margin-top: 24px; border-top: 1px solid var(--wenlv-border, #e5e7eb); padding-top: 16px; }
.review-head h4 { margin: 0 0 12px; color: var(--wenlv-text, #1f2329); }
.review-form { background: var(--wenlv-soft-bg); border-radius: 10px; padding: 14px; margin-bottom: 16px; }
.review-form-row { display: flex; align-items: center; gap: 10px; margin-bottom: 10px; }
.review-form-label { font-size: 13px; color: var(--wenlv-muted); }
.review-form-score { font-size: 13px; color: #fa8c16; font-weight: 600; }
.review-form-actions { margin-top: 10px; text-align: right; }
.review-empty { color: var(--wenlv-muted); font-size: 13px; padding: 16px 0; text-align: center; }
.review-item { padding: 12px 0; border-bottom: 1px dashed #f0f2f6; }
.review-item:last-child { border-bottom: none; }
.review-meta { display: flex; align-items: center; gap: 10px; margin-bottom: 6px; }
.review-user { font-size: 13px; font-weight: 600; color: var(--wenlv-text); }
.review-time { font-size: 12px; color: var(--wenlv-muted); }
.review-content { margin: 0; font-size: 13.5px; color: var(--wenlv-text); line-height: 1.7; }
</style>
