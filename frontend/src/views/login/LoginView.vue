<template>
  <div class="login-page">
    <div class="corner-actions">
      <button
        type="button"
        class="lang-switch"
        :title="t('common.language')"
        @click="toggleLocale"
      >
        {{ locale === 'en-US' ? '中文' : 'EN' }}
      </button>
      <ThemeSwitcher compact />
    </div>
    <div class="login-card">
      <div class="brand-block">
        <img class="logo" src="/images/icon-app.png" alt="CloudTour" />
        <h1>{{ t('brand.appTitle') }}</h1>
        <p>{{ t('brand.appSubtitle') }}</p>
      </div>
      <el-form ref="formRef" :model="form" :rules="rules" class="login-form" @keyup.enter="submit">
        <el-form-item prop="username">
          <el-input v-model="form.username" :placeholder="t('login.usernamePlaceholder')" size="large" />
        </el-form-item>
        <el-form-item prop="password">
          <el-input
            v-model="form.password"
            type="password"
            show-password
            :placeholder="t('login.passwordPlaceholder')"
            size="large"
          />
        </el-form-item>
        <el-button type="primary" size="large" class="submit" :loading="loading" @click="submit">
          {{ t('login.submit') }}
        </el-button>
      </el-form>
      <p class="register-hint">
        {{ t('login.toRegister') }}<router-link to="/register">{{ t('login.register') }}</router-link>
      </p>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, reactive, ref } from 'vue'
import type { FormInstance, FormRules } from 'element-plus'
import { ElMessage } from 'element-plus'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { useAuthStore } from '@/stores/auth'
import ThemeSwitcher from '@/components/common/ThemeSwitcher.vue'
import { persistLocale, type AppLocale } from '@/i18n'

const { t, locale } = useI18n()
const router = useRouter()
const route = useRoute()
const auth = useAuthStore()

function toggleLocale() {
  locale.value = locale.value === 'en-US' ? 'zh-CN' : 'en-US'
  persistLocale(locale.value as AppLocale)
}

const formRef = ref<FormInstance>()
const loading = ref(false)
const form = reactive({
  username: '',
  password: ''
})

const rules = computed<FormRules>(() => ({
  username: [{ required: true, message: t('login.usernamePlaceholder'), trigger: 'blur' }],
  password: [{ required: true, message: t('login.passwordPlaceholder'), trigger: 'blur' }]
}))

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
      ElMessage.warning(t('common.networkError'))
    } else {
      ElMessage.success(t('login.loginSuccess'))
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
  padding: 16px;
}

.corner-actions {
  position: fixed;
  top: 22px;
  right: 26px;
  z-index: 10;
  display: flex;
  align-items: center;
  gap: 10px;
}

.lang-switch {
  border: 1px solid var(--wenlv-border, #dcdfe6);
  background: var(--wenlv-card-bg, #fff);
  color: var(--wenlv-text, #303133);
  font-size: 12px;
  font-weight: 600;
  padding: 4px 10px;
  border-radius: 8px;
  cursor: pointer;
  transition: border-color .15s, color .15s;
}
.lang-switch:hover {
  border-color: var(--wenlv-primary, #0f9d8c);
  color: var(--wenlv-primary, #0f9d8c);
}

.login-card {
  width: min(400px, 100%);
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
</style>
