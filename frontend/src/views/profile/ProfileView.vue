<template>
  <div class="profile-grid">
    <div class="page-card">
      <div class="page-header">
        <div>
          <h3 class="page-title">个人信息</h3>
          <p class="page-subtitle">当前登录账号信息</p>
        </div>
      </div>
      <el-descriptions :column="1" border>
        <el-descriptions-item label="账号">{{ auth.user?.username }}</el-descriptions-item>
        <el-descriptions-item label="昵称">{{ auth.user?.nickname || '-' }}</el-descriptions-item>
        <el-descriptions-item label="手机号">{{ auth.user?.phone || '-' }}</el-descriptions-item>
        <el-descriptions-item label="邮箱">{{ auth.user?.email || '-' }}</el-descriptions-item>
        <el-descriptions-item label="最后登录">{{ auth.user?.lastLoginTime || '-' }}</el-descriptions-item>
      </el-descriptions>
    </div>

    <div class="page-card">
      <div class="page-header">
        <div>
          <h3 class="page-title">修改密码</h3>
          <p class="page-subtitle">首次登录请修改初始密码</p>
        </div>
      </div>
      <el-form :model="form" label-width="90px">
        <el-form-item label="原密码" required>
          <el-input v-model="form.oldPassword" type="password" show-password />
        </el-form-item>
        <el-form-item label="新密码" required>
          <el-input v-model="form.newPassword" type="password" show-password />
        </el-form-item>
        <el-form-item label="确认密码" required>
          <el-input v-model="form.confirmPassword" type="password" show-password />
        </el-form-item>
        <el-form-item>
          <el-button type="primary" :loading="saving" @click="submit">保存新密码</el-button>
        </el-form-item>
      </el-form>
    </div>
    <div class="page-card" v-if="!isAdmin">
      <div class="page-header">
        <div>
          <h3 class="page-title">账户注销</h3>
          <p class="page-subtitle">注销后账号将无法登录且不可恢复，账号名下数据将被清除</p>
        </div>
      </div>
      <el-alert
        type="warning"
        :closable="false"
        show-icon
        title="注销后该账号在系统中不再显示，用户名将被释放，可重新注册同名账号"
        class="danger-tip"
      />
      <el-button type="danger" plain :loading="deactivating" @click="deactivate">注销账户</el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { changePassword, deactivateAccount, getMe } from '@/api/auth'
import { useAuthStore } from '@/stores/auth'

const router = useRouter()
const auth = useAuthStore()
const saving = ref(false)
const deactivating = ref(false)
const isAdmin = computed(() => Boolean(auth.user?.roles?.includes('ADMIN')))
const form = reactive({
  oldPassword: '',
  newPassword: '',
  confirmPassword: ''
})

async function submit() {
  if (form.newPassword.length < 6) {
    ElMessage.warning('新密码至少 6 位')
    return
  }
  if (form.newPassword !== form.confirmPassword) {
    ElMessage.warning('两次输入的新密码不一致')
    return
  }
  saving.value = true
  try {
    await changePassword({ oldPassword: form.oldPassword, newPassword: form.newPassword })
    const me = await getMe()
    auth.user = me.data
    localStorage.setItem('wenlv_user', JSON.stringify(me.data))
    ElMessage.success('密码修改成功')
    form.oldPassword = ''
    form.newPassword = ''
    form.confirmPassword = ''
  } finally {
    saving.value = false
  }
}

async function deactivate() {
  try {
    await ElMessageBox.confirm(
      '注销后账号将立即失效、无法登录，名下收藏、行程等数据将被清除，且不可恢复。确定注销吗？',
      '账户注销',
      { type: 'warning', confirmButtonText: '确认注销', cancelButtonText: '再想想' }
    )
  } catch {
    return // 用户取消
  }
  deactivating.value = true
  try {
    await deactivateAccount()
    // 后端已拉黑当前 token，本地凭据直接清空
    auth.token = ''
    auth.user = null
    localStorage.removeItem('wenlv_token')
    localStorage.removeItem('wenlv_user')
    ElMessage.success('账户已注销')
    await router.push('/login')
  } finally {
    deactivating.value = false
  }
}
</script>

<style scoped>
.profile-grid {
  display: grid;
  grid-template-columns: 1fr 1fr;
  gap: 16px;
}

.danger-tip {
  margin-bottom: 16px;
}
</style>