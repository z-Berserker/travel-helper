<template>
  <div class="register-page">
    <div class="theme-corner">
      <ThemeSwitcher compact />
    </div>
    <div class="register-card">
      <div class="brand-block">
        <img class="logo" src="/images/icon-app.png" alt="觅行云小游" />
        <h1>注册账号</h1>
        <p>创建账号后即可浏览景区与使用 AI 伴游</p>
      </div>
      <el-form ref="formRef" :model="form" :rules="rules" class="register-form" @keyup.enter="submit">
        <el-form-item prop="username">
          <el-input v-model="form.username" placeholder="账号：4-20 位，字母开头" size="large" />
        </el-form-item>
        <el-form-item prop="nickname">
          <el-input v-model="form.nickname" placeholder="昵称（可选）" size="large" />
        </el-form-item>
        <el-form-item prop="password">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            placeholder="密码：6-32 位"
            size="large"
          />
        </el-form-item>
        <el-form-item prop="confirmPassword">
          <el-input
            v-model="form.confirmPassword"
            type="password"
            show-password
            placeholder="请再次输入密码"
            size="large"
          />
        </el-form-item>
        <el-form-item prop="inviteCode">
          <el-input
            v-model="form.inviteCode"
            placeholder="邀请码（管理员要求时填写，可选）"
            size="large"
          />
        </el-form-item>
        <el-button type="primary" size="large" class="submit" :loading="loading" @click="submit">
          注册并登录
        </el-button>
      </el-form>
      <p class="login-hint">
        已有账号？<router-link to="/login">返回登录</router-link>
      </p>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { ElMessage } from 'element-plus'
import { useRouter } from 'vue-router'
import { useAuthStore } from '@/stores/auth'
import ThemeSwitcher from '@/components/common/ThemeSwitcher.vue'

const router = useRouter()
const auth = useAuthStore()
const formRef = ref<FormInstance>()
const loading = ref(false)

const form = reactive({
  username: '',
  nickname: '',
  password: '',
  confirmPassword: '',
  inviteCode: ''
})

const rules: FormRules = {
  username: [
    { required: true, message: '请输入账号', trigger: 'blur' },
    {
      pattern: /^[a-zA-Z][a-zA-Z0-9_]{3,19}$/,
      message: '账号需为 4-20 位，字母开头，可包含数字和下划线',
      trigger: 'blur'
    }
  ],
  password: [
    { required: true, message: '请输入密码', trigger: 'blur' },
    { min: 6, max: 32, message: '密码长度需为 6~32 位', trigger: 'blur' }
  ],
  confirmPassword: [
    { required: true, message: '请再次输入密码', trigger: 'blur' },
    {
      validator: (_rule, value, callback) => {
        if (value !== form.password) {
          callback(new Error('两次输入的密码不一致'))
        } else {
          callback()
        }
      },
      trigger: 'blur'
    }
  ]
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
    await auth.register({
      username: form.username.trim(),
      password: form.password,
      confirmPassword: form.confirmPassword,
      nickname: form.nickname.trim() || undefined,
      inviteCode: form.inviteCode.trim() || undefined
    })
    ElMessage.success('注册成功，已自动登录')
    router.push('/dashboard')
  } catch {
    // 错误提示由请求拦截器统一处理
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.register-page {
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

.register-card {
  width: 420px;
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

.login-hint {
  margin: 18px 0 0;
  text-align: center;
  color: var(--wenlv-muted);
  font-size: 13px;
}
</style>