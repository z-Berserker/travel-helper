<template>
  <el-container class="layout">
    <el-aside width="216px" class="sidebar">
      <div class="brand">
        <img class="brand-mark" src="/images/icon-app.png" alt="觅行云小游" />
        <span class="brand-text">云小游 · AI 伴游</span>
      </div>
      <el-menu :default-active="activeMenu" router class="menu">
        <el-menu-item index="/dashboard">工作台</el-menu-item>
        <el-menu-item index="/attractions">{{ isAdmin ? '景区管理' : '景区浏览' }}</el-menu-item>
        <el-menu-item index="/ai">AI 伴游</el-menu-item>

        <el-menu-item index="/hotels">酒店排行</el-menu-item>
        <el-menu-item index="/trips">协作行程</el-menu-item>
        <el-menu-item index="/reminders">行程提醒</el-menu-item>
        <el-menu-item index="/footprint">我的足迹</el-menu-item>
        <el-menu-item index="/expenses">消费账单</el-menu-item>
        <el-menu-item v-if="isAdmin" index="/users">用户管理</el-menu-item>
        <el-menu-item index="/profile">个人中心</el-menu-item>
      </el-menu>
    </el-aside>
    <el-container>
      <el-header class="header">
        <div class="crumb">{{ currentTitle }}</div>
        <div class="header-right">
          <ThemeSwitcher />
          <ReminderBell />
          <el-dropdown @command="handleCommand">
            <span class="user-trigger">
              {{ auth.user?.nickname || auth.user?.username || '未登录' }}
              <span class="role-tag" :class="{ admin: isAdmin }">{{ isAdmin ? '管理员' : '普通用户' }}</span>
              <span class="caret">▾</span>
            </span>
            <template #dropdown>
              <el-dropdown-menu>
                <el-dropdown-item command="profile">个人中心</el-dropdown-item>
                <el-dropdown-item command="logout" divided>退出登录</el-dropdown-item>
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
import { computed } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useAuthStore } from '@/stores/auth'
import ReminderBell from '@/components/trip/ReminderBell.vue'
import ThemeSwitcher from '@/components/common/ThemeSwitcher.vue'

const route = useRoute()
const router = useRouter()
const auth = useAuthStore()
const isAdmin = computed(() => (auth.user?.roles || []).includes('ADMIN'))

const activeMenu = computed(() => {
  if (route.path.startsWith('/attractions')) {
    return '/attractions'
  }
  return route.path
})

const currentTitle = computed(() => (route.meta.title as string) || '工作台')

async function handleCommand(command: string) {
  if (command === 'profile') {
    router.push('/profile')
    return
  }
  if (command === 'logout') {
    await auth.logout()
    ElMessage.success('已退出登录')
    router.push('/login')
  }
}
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
  gap: 18px;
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
</style>