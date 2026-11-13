<template>
  <div class="page-card">
    <div class="page-header">
      <div>
        <h3 class="page-title">用户管理</h3>
        <p class="page-subtitle">共 {{ total }} 个用户</p>
      </div>
    </div>

    <el-table v-loading="loading" :data="records" stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="username" label="账号" min-width="120" />
      <el-table-column prop="nickname" label="昵称" min-width="120" />
      <el-table-column prop="phone" label="手机号" width="140" />
      <el-table-column prop="email" label="邮箱" min-width="160" />
      <el-table-column prop="lastLoginTime" label="最后登录" width="180" />
      <el-table-column label="状态" width="120">
        <template #default="scope">
          <el-switch
            :model-value="scope.row.status === 1"
            :disabled="scope.row.username === 'admin'"
            @change="toggle(scope.row)"
          />
        </template>
      </el-table-column>
    </el-table>

    <div class="pager">
      <el-pagination
        v-model:current-page="page"
        v-model:page-size="size"
        background
        layout="total, prev, pager, next, sizes"
        :page-sizes="[10, 20, 50]"
        :total="total"
        @current-change="load"
        @size-change="load"
      />
    </div>
  </div>
</template>

<script setup lang="ts">
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import request from '@/utils/request'
import type { ApiResult } from '@/utils/request'
import type { UserInfo } from '@/api/auth'
import type { PageResult } from '@/api/attraction'

const loading = ref(false)
const records = ref<UserInfo[]>([])
const total = ref(0)
const page = ref(1)
const size = ref(10)

async function load() {
  loading.value = true
  try {
    const result = await request.get<unknown, ApiResult<PageResult<UserInfo>>>('/users', {
      params: { page: page.value, size: size.value }
    })
    records.value = result.data.records
    total.value = result.data.total
  } finally {
    loading.value = false
  }
}

async function toggle(row: UserInfo) {
  const next = row.status === 1 ? 0 : 1
  await request.put<unknown, ApiResult<null>>(`/users/${row.id}/status`, null, {
    params: { status: next }
  })
  ElMessage.success(next === 1 ? '账号已启用' : '账号已禁用')
  await load()
}

onMounted(load)
</script>

<style scoped>
.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 16px;
}
</style>