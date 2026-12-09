<template>
  <el-container class="layout">
    <!-- 桌面端侧栏 -->
    <el-aside width="216px" class="sidebar" :class="{ mobileHidden: isMobile }">
      <div class="brand">
        <img class="brand-mark" src="/images/icon-app.png" alt="CloudTour" />
        <span class="brand-text">{{ t('brand.name') }}</span>
      </div>
      <el-menu :default-active="activeMenu" router class="menu" @select="onMenuSelect">
        <el-menu-item index="/dashboard">{{ t('menu.dashboard') }}</el-menu-item>
        <el-menu-item index="/attractions">{{ isAdmin ? t('menu.attractionsAdmin') : t('menu.attractions') }}</el-menu-item>
        <el-menu-item index="/ai">{{ t('menu.ai') }}</el-menu-item>
        <el-menu-item index="/hotels">{{ t('menu.hotels') }}</el-menu-item>
        <el-menu-item index="/trips">{{ t('menu.trips') }}</el-menu-item>
        <el-menu-item index="/reminders">{{ t('menu.reminders') }}</el-menu-item>
        <el-menu-item index="/footprint">{{ t('menu.footprint') }}</el-menu-item>
        <el-menu-item index="/expenses">{{ t('menu.expenses') }}</el-menu-item>
        <el-menu-item v-if="isAdmin" index="/users">{{ t('menu.users') }}</el-menu-item>
        <el-menu-item index="/profile">{{ t('menu.profile') }}</el-menu-item>
      </el-menu>
      <div class="build-tag" :title="buildTime">build {{ buildTime.slice(5, 16) }}</div>
    </el-aside>

    <!-- 手机端抽屉侧栏 -->
    <el-drawer v-model="drawerOpen" direction="ltr" size="220px" :with-header="false" class="mobile-drawer">
      <div class="brand">
        <img class="brand-mark" src="/images/icon-app.png" alt="CloudTour" />
        <span class="brand-text">{{ t('brand.name') }}</span>
      </div>
      <el-menu :default-active="activeMenu" router class="menu" @select="onMenuSelect">
        <el-menu-item index="/dashboard">{{ t('menu.dashboard') }}</el-menu-item>
        <el-menu-item index="/attractions">{{ isAdmin ? t('menu.attractionsAdmin') : t('menu.attractions') }}</el-menu-item>
        <el-menu-item index="/ai">{{ t('menu.ai') }}</el-menu-item>
        <el-menu-item index="/hotels">{{ t('menu.hotels') }}</el-menu-item>
        <el-menu-item index="/trips">{{ t('menu.trips') }}</el-menu-item>
        <el-menu-item index="/reminders">{{ t('menu.reminders') }}</el-menu-item>
        <el-menu-item index="/footprint">{{ t('menu.footprint') }}</el-menu-item>
        <el-menu-item index="/expenses">{{ t('menu.expenses') }}</el-menu-item>
        <el-menu-item v-if="isAdmin" index="/users">{{ t('menu.users') }}</el-menu-item>
        <el-menu-item index="/profile">{{ t('menu.profile') }}</el-menu-item>
      </el-menu>
    </el-drawer>

    <el-container>
      <el-header class="header">
        <div class="header-left">
          <button v-if="isMobile" type="button" class="hamburger" @click="drawerOpen = true" aria-label="menu">☰</button>
          <div class="crumb">{{ currentTitle }}</div>
        </div>
        <div class="header-right">
          <button
            type="button"
            class="lang-switch"
            :title="t('common.language')"
            @click="toggleLocale"
          >
            {{ locale === 'en-US' ? '中文' : 'EN' }}
          </button>
          <ThemeSwitcher />
          <ReminderBell />
          <el-dropdown @command="handleCommand">
            <span class="user-trigger">
              {{ auth.user?.nickname || auth.user?.username || t('header.notLoggedIn') }}
              <span class="role-tag" :class="{ admin: isAdmin }">{{ isAdmin ? t('header.admin') : t('header.normalUser') }}</span>
              <span class="caret">▾</span>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">{{ t('header.profile') }}</el-dropdown-item>
                <el-dropdown-item command="logout" divided>{{ t('header.logout') }}</el-dropdown-item>
              </el-dropdown-menu>
            </template>
          </el-dropdown>
        </div>
      </el-header>
      <el-main class="main">
        <router-view v-slot="{ Component }">
          <keep-alive :include="['TripView']">
            <component :is="Component" />
          </keep-alive>
        </router-view>
      </el-main>
    </el-container>
  </el-container>
</template>

<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useI18n } from 'vue-i18n'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import ReminderBell from '@/components/trip/ReminderBell.vue'
import ThemeSwitcher from '@/components/common/ThemeSwitcher.vue'
import { persistLocale } from '@/i18n'

const { t, locale } = useI18n()
const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const isAdmin = computed(() => (auth.user?.roles || []).includes('ADMIN'))
const buildTime = __BUILD_TIME__

const activeMenu = computed(() => {
  if (route.path.startsWith('/attractions')) {
    return '/attractions'
  }
  return route.path
})

const currentTitle = computed(() => {
  const key = route.meta.i18nKey as string | undefined
  return (key ? t(key) : '') || (route.meta.title as string) || t('menu.dashboard')
})

function toggleLocale() {
  locale.value = locale.value === 'en-US' ? 'zh-CN' : 'en-US'
  persistLocale(locale.value as import('@/i18n').AppLocale)
}

// 手机端：≤768px 隐藏侧栏，用抽屉
const isMobile = ref(false)
const drawerOpen = ref(false)
let mediaQuery: MediaQueryList | null = null
function syncMobile(e: MediaQueryList | MediaQueryListEvent) {
  isMobile.value = e.matches
  if (!isMobile.value) {
    drawerOpen.value = false
  }
}
onMounted(() => {
  mediaQuery = window.matchMedia('(max-width: 768px)')
  syncMobile(mediaQuery)
  mediaQuery.addEventListener('change', syncMobile)
})
onBeforeUnmount(() => mediaQuery?.removeEventListener('change', syncMobile))

function onMenuSelect() {
  if (isMobile.value) {
    drawerOpen.value = false
  }
}

async function handleCommand(command: string) {
  if (command === 'profile') {
    router.push('/profile')
    return
  }
  if (command === 'logout') {
    await auth.logout()
    ElMessage.success(t('header.logoutSuccess'))
    router.push('/login')
  }
}

// 语言切换时同步路由 meta 标题
watch(locale, () => { /* currentTitle 由 computed 自动重算 */ })
</script>

<style scoped>
.layout {
  height: 100vh;
}

.sidebar {
  background: var(--wenlv-sidebar-bg);
  border-right: 1px solid var(--wenlv-border);
  display: flex;
  flex-direction: column;
  transition: background-color 0.26s ease, border-color 0.26s ease;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 12px;
}

.hamburger {
  border: none;
  background: transparent;
  font-size: 20px;
  cursor: pointer;
  color: var(--wenlv-text);
  padding: 4px 8px;
  border-radius: 6px;
}
.hamburger:hover { background: var(--wenlv-active-bg); }

.lang-switch {
  border: 1px solid var(--wenlv-border);
  background: var(--wenlv-card-bg);
  color: var(--wenlv-text);
  font-size: 12px;
  font-weight: 600;
  padding: 4px 10px;
  border-radius: 8px;
  cursor: pointer;
  transition: border-color .15s, color .15s;
}
.lang-switch:hover {
  border-color: var(--wenlv-primary);
  color: var(--wenlv-primary);
}

.mobile-drawer :deep(.el-drawer__body) {
  padding: 0;
  background: var(--wenlv-sidebar-bg);
}

.brand {
  height: 64px;
  display: flex;
  align-items: center;
  gap: 10px;
  padding: 0 20px;
  border-bottom: 1px solid var(--wenlv-border);
}

.brand-mark {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  object-fit: cover;
  background: var(--wenlv-primary);
  color: #fff;
  font-size: 12px;
  display: flex;
  align-items: center;
  justify-content: center;
}

.brand-text {
  font-weight: 600;
  font-size: 15px;
  white-space: nowrap;
}

.menu {
  border-right: none;
  padding: 8px;
}

.menu :deep(.el-menu-item) {
  border-radius: 6px;
  margin-bottom: 4px;
  height: 44px;
}

.menu :deep(.el-menu-item.is-active) {
  background: var(--wenlv-active-bg);
  color: var(--wenlv-primary);
  font-weight: 600;
}

.build-tag {
  margin-top: auto;
  padding: 10px 20px;
  font-size: 10px;
  color: var(--wenlv-muted);
  opacity: 0.7;
  border-top: 1px dashed var(--wenlv-border);
}

.header {
  height: 64px;
  background: var(--wenlv-header-bg);
  border-bottom: 1px solid var(--wenlv-border);
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 0 24px;
  transition: background-color 0.26s ease, border-color 0.26s ease;
}

.crumb {
  font-size: 15px;
  font-weight: 600;
}

.user-trigger {
  cursor: pointer;
  color: var(--wenlv-text);
  font-size: 14px;
}

.header-right {
  display: flex;
  align-items: center;
  gap: 14px;
}

.caret {
  color: var(--wenlv-muted);
  margin-left: 4px;
}

.role-tag {
  margin-left: 6px;
  font-size: 11px;
  padding: 1px 8px;
  border-radius: 10px;
  background: var(--wenlv-tag-bg);
  color: var(--wenlv-muted);
}
.role-tag.admin {
  background: var(--wenlv-primary-soft);
  color: var(--wenlv-primary);
  font-weight: 600;
}

.main {
  padding: 24px;
  overflow-y: auto;
}

/* 手机端适配：≤768px 隐藏侧栏、收紧留白 */
@media (max-width: 768px) {
  .mobileHidden { display: none; }
  .header { padding: 0 12px; }
  .header-right { gap: 8px; }
  .main { padding: 12px; }
  .role-tag { display: none; }
}
</style>
