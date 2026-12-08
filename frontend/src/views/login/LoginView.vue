<template>
  <div class="login-page">
    <div class="theme-corner">
      <ThemeSwitcher compact />
    </div>
    <div class="login-card">
      <div class="brand-block">
        <img class="logo" src="/images/icon-app.png" alt="觅行云小游" />
        <h1>觅行云小游</h1>
        <p>AI 伴游 · 景区管理 · 数据看板</p>
      </div>
      <el-form ref="formRef" :model="form" :rules="rules" class="login-form" @keyup.enter="submit">
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="请输入账号" size="large" />
        </el-form-item>
        <el-form-item prop="password">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            placeholder="请输入密码"
            size="large"
          />
        </el-form-item>
        <el-button type="primary" size="large" class="submit" :loading="loading" @click="submit">
          登录
        </el-button>
      </el-form>
      <p class="register-hint">
        还没有账号？<router-link to="/register">立即注册</router-link>
      </p>
      <p class="hint">默认账号 admin / 123456，首次登录建议修改密码</p>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { ElMessage } from 'element-plus'
import { useRoute, useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import ThemeSwitcher from '@/components/common/ThemeSwitcher.vue'

const router = useRouter()
const route = useRoute()
const auth = useAuthStore()

const formRef = ref<FormInstance>()
const loading = ref(false)
const form = reactive({
  username: 'admin',
  password: '123456'
})

const rules: FormRules = {
  username: [{ required: true, message: '请输入账号', trigger: 'blur' }],
  password: [{ required: true, message: '请输入密码', trigger: 'blur' }]
}

async function submit() {
  if (!formRef.value) {
    return
  }
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) {
    return
  }
  loading.value = true
  try {
    const result = await auth.login(form.username, form.password)
    if (result.firstLogin) {
      ElMessage.warning('首次登录，请在个人中心修改初始密码')
    } else {
      ElMessage.success('登录成功')
    }
    const redirect = (route.query.redirect as string) || '/dashboard'
    router.push(redirect)
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-page {
  min-height: 100vh;
  display: flex;
  align-items: center;
  justify-content: center;
  background: var(--wenlv-login-bg);
  position: relative;
  transition: background 0.26s ease;
}

.theme-corner {
  position: fixed;
  top: 22px;
  right: 26px;
  z-index: 10;
}

.login-card {
  width: 400px;
  background: var(--wenlv-card-bg);
  border-radius: var(--wenlv-radius, 12px);
  padding: 40px 36px 28px;
  box-shadow: var(--wenlv-shadow);
  transition: background-color 0.26s ease, box-shadow 0.26s ease;
}

.brand-block {
  text-align: center;
  margin-bottom: 28px;
}

.logo {
  width: 48px;
  height: 48px;
  margin: 0 auto 12px;
  border-radius: var(--wenlv-radius, 12px);
  object-fit: cover;
  background: var(--wenlv-primary);
  color: #fff;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 16px;
  font-weight: 600;
}

h1 {
  margin: 0;
  font-size: 20px;
  font-weight: 600;
}

.brand-block p {
  margin: 6px 0 0;
  color: var(--wenlv-muted);
  font-size: 12px;
}

.submit {
  width: 100%;
  margin-top: 4px;
}

.register-hint {
  margin: 16px 0 0;
  text-align: center;
  font-size: 13px;
}

.hint {
  margin: 18px 0 0;
  text-align: center;
  color: var(--wenlv-muted);
  font-size: 12px;
}
</style>