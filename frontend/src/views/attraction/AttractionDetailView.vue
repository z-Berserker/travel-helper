<template>
  <div v-loading="loading">
    <div class="page-card" v-if="attraction">
      <div class="page-header">
        <div>
          <h3 class="page-title">{{ attraction.name }}</h3>
          <p class="page-subtitle">{{ attraction.city }} · {{ attraction.level }} · {{ attraction.category }}</p>
        </div>
        <el-button @click="router.back()">返回</el-button>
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
        <el-descriptions-item label="评分">{{ attraction.rating ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="热度">{{ attraction.heat ?? '-' }}</el-descriptions-item>
        <el-descriptions-item label="地址">{{ attraction.address || '-' }}</el-descriptions-item>
        <el-descriptions-item label="经纬度" :span="2">
          {{ attraction.longitude || '-' }}, {{ attraction.latitude || '-' }}
        </el-descriptions-item>
        <el-descriptions-item label="简介" :span="2">
          {{ attraction.description || '暂无简介' }}
        </el-descriptions-item>
      </el-descriptions>

      <!-- 实时人流量面板 -->
      <CrowdPanel :attraction-id="Number(route.params.id)" />
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getAttraction, type Attraction } from '@/api/attraction'
import CrowdPanel from './CrowdPanel.vue'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const attraction = ref<Attraction | null>(null)

const previewImages = computed(() => {
  const url = attraction.value?.coverImageSigned || attraction.value?.coverImage
  return url ? [url] : []
})

onMounted(async () => {
  loading.value = true
  try {
    const result = await getAttraction(route.params.id as string)
    attraction.value = result.data
  } finally {
    loading.value = false
  }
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
  background: #f1f5f9;
  color: #94a3b8;
  font-size: 14px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.info {
  margin-top: 8px;
}
</style>