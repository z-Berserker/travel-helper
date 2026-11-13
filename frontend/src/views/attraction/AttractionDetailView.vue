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
        fit="cover"
        class="hero"
      >
        <template #error>
          <div class="hero-fallback">暂无封面</div>
        </template>
      </el-image>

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
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getAttraction, type Attraction } from '@/api/attraction'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const attraction = ref<Attraction | null>(null)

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
  margin-bottom: 20px;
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