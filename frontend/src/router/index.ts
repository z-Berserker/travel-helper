import { createRouter, createWebHistory } from 'vue-router'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/login',
      name: 'login',
      component: () => import('@/views/login/LoginView.vue'),
      meta: { public: true, title: '登录' }
    },
    {
      path: '/register',
      name: 'register',
      component: () => import('@/views/register/RegisterView.vue'),
      meta: { public: true, title: '注册' }
    },
    {
      path: '/',
      component: () => import('@/layout/MainLayout.vue'),
      redirect: '/dashboard',
      children: [
        {
          path: 'dashboard',
          name: 'dashboard',
          component: () => import('@/views/dashboard/DashboardView.vue'),
          meta: { title: '工作台' }
        },
        {
          path: 'attractions',
          name: 'attractions',
          component: () => import('@/views/attraction/AttractionListView.vue'),
          meta: { title: '景区管理' }
        },
        {
          path: 'attractions/:id',
          name: 'attraction-detail',
          component: () => import('@/views/attraction/AttractionDetailView.vue'),
          meta: { title: '景区详情' }
        },
        {
          path: 'footprint',
          name: 'footprint',
          component: () => import('@/views/attraction/FootprintView.vue'),
          meta: { title: '我的足迹' }
        },
        {
          path: 'ai',
          name: 'ai',
          component: () => import('@/views/ai/AiChatView.vue'),
          meta: { title: 'AI 伴游' }
        },
        {

          path: 'hotels',
          name: 'hotels',
          component: () => import('@/views/hotel/HotelListView.vue'),
          meta: { title: '酒店排行' }
        },
        {
          path: 'hotels/:id',
          name: 'hotel-detail',
          component: () => import('@/views/hotel/HotelDetailView.vue'),
          meta: { title: '酒店详情' }
        },
        {
          path: 'trips',
          name: 'trips',
          component: () => import('@/views/trip/TripView.vue'),
          meta: { title: '协作行程' }
        },
        {
          path: 'reminders',
          name: 'reminders',
          component: () => import('@/views/trip/ReminderView.vue'),
          meta: { title: '行程提醒' }
        },
        {
          path: 'expenses',
          name: 'expenses',
          component: () => import('@/views/expense/ExpenseView.vue'),
          meta: { title: '消费账单' }
        },
        {
          path: 'users',
          name: 'users',
          component: () => import('@/views/user/UserListView.vue'),
          meta: { title: '用户管理', roles: ['ADMIN'] }
        },
        {
          path: 'profile',
          name: 'profile',
          component: () => import('@/views/profile/ProfileView.vue'),
          meta: { title: '个人中心' }
        }
      ]
    },
    {
      path: '/:pathMatch(.*)*',
      redirect: '/dashboard'
    }
  ]
})

router.beforeEach((to) => {
  const token = localStorage.getItem('wenlv_token')
  if (!to.meta.public && !token) {
    return { path: '/login', query: { redirect: to.fullPath } }
  }
  if ((to.path === '/login' || to.path === '/register') && token) {
    return { path: '/dashboard' }
  }
  let roles: string[] = []
  try {
    const stored = JSON.parse(localStorage.getItem('wenlv_user') || 'null') as { roles?: string[] } | null
    roles = stored?.roles || []
  } catch {
    roles = []
  }
  const requiredRoles = (to.meta.roles as string[] | undefined) || []
  if (requiredRoles.length > 0 && !requiredRoles.some((role) => roles.includes(role))) {
    return { path: '/dashboard' }
  }
  return true
})

export default router