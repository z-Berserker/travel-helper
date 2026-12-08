<template>
  <div class="footprint-page" v-loading="loading">
    <div class="page-card head-card">
      <div class="page-header">
        <div>
          <h3 class="page-title">🗺️ 我的足迹</h3>
          <p class="page-subtitle">已打卡 {{ visits.length }} 个景区 · 去景区详情页点「打卡」收集更多足迹吧</p>
        </div>
      </div>
    </div>

    <div class="footprint-grid">
      <!-- 左：足迹地图 -->
      <div class="map-card">
        <BaiduMap :markers="markers" :zoom="5" />
      </div>

      <!-- 右：打卡列表 -->
      <div class="page-card list-card">
        <div class="list-head">📍 打卡记录</div>
        <div v-if="!visits.length" class="list-empty">还没有打卡记录，先去景区详情页打卡吧~</div>
        <div v-for="v in visits" :key="v.attractionId" class="visit-row" @click="goDetail(v.attractionId)">
          <img v-if="coverUrl(v)" :src="coverUrl(v)" class="visit-cover" alt="" />
          <div v-else class="visit-cover visit-cover-fallback">🏞️</div>
          <div class="visit-info">
            <div class="visit-name">{{ v.name }}</div>
            <div class="visit-meta">{{ v.city }} {{ v.level ? '· ' + v.level : '' }} · 打卡于 {{ v.visitDate || '-' }}</div>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import { myVisits, type VisitItem } from '@/api/attraction'
import BaiduMap, { type MapMarker } from '@/components/trip/BaiduMap.vue'

const router = useRouter()
const loading = ref(false)
const visits = ref<VisitItem[]>([])

const markers = computed<MapMarker[]>(() =>
  visits.value
    .filter((v) => v.latitude && v.longitude)
    .map((v) => ({ name: v.name, lng: v.longitude!, lat: v.latitude!, city: v.city, color: '#52c41a' }))
)

function coverUrl(v: VisitItem): string {
  if (!v.coverImage) return ''
  return v.coverImage.startsWith('http') ? v.coverImage : v.coverImage
}

function goDetail(id: number) {
  router.push(`/attractions/${id}`)
}

onMounted(async () => {
  loading.value = true
  try {
    const res = await myVisits()
    visits.value = res.data?.visits || []
  } catch { visits.value = [] } finally { loading.value = false }
})
</script>

<style scoped>
.footprint-page { display: flex; flex-direction: column; gap: 16px; }

.head-card { padding-bottom: 4px; }

.footprint-grid {
  display: grid;
  grid-template-columns: 1.6fr 1fr;
  gap: 16px;
  align-items: stretch;
}

.map-card {
  background: var(--wenlv-card-bg);
  border-radius: 8px;
  overflow: hidden;
  min-height: 480px;
}

.list-card { padding-bottom: 8px; }
.list-head { font-size: 14px; font-weight: 600; color: var(--wenlv-text); margin-bottom: 10px; }
.list-empty { color: var(--wenlv-muted); font-size: 13px; text-align: center; padding: 40px 0; }

.visit-row {
  display: flex;
  align-items: center;
  gap: 12px;
  padding: 10px 8px;
  border-radius: 8px;
  cursor: pointer;
}
.visit-row:hover { background: var(--wenlv-primary-soft); }

.visit-cover {
  width: 56px;
  height: 56px;
  border-radius: 10px;
  object-fit: cover;
  flex-shrink: 0;
}
.visit-cover-fallback {
  display: flex;
  align-items: center;
  justify-content: center;
  background: #eef6ff;
  font-size: 24px;
}

.visit-info { min-width: 0; }
.visit-name { font-size: 14px; font-weight: 500; color: var(--wenlv-text); overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.visit-meta { font-size: 12px; color: var(--wenlv-muted); margin-top: 3px; }

@media (max-width: 960px) {
  .footprint-grid { grid-template-columns: 1fr; }
}
</style>
