import { defineStore } from 'pinia'
import { computed, ref } from 'vue'
import {
  login as loginApi,
  logout as logoutApi,
  register as registerApi,
  type RegisterPayload,
  type UserInfo
} from '@/api/auth'

const TOKEN_KEY = 'wenlv_token'
const USER_KEY = 'wenlv_user'

function readUser(): UserInfo | null {
  const raw = localStorage.getItem(USER_KEY)
  if (!raw) {
    return null
  }
  try {
    return JSON.parse(raw) as UserInfo
  } catch {
    return null
  }
}

export const useAuthStore = defineStore('auth', () => {
  const token = ref(localStorage.getItem(TOKEN_KEY) || '')
  const user = ref<UserInfo | null>(readUser())
  const isLoggedIn = computed(() => Boolean(token.value))
  const firstLogin = computed(() => Boolean(user.value?.firstLogin === 1))

  async function login(username: string, password: string) {
    const result = await loginApi({ username, password })
    token.value = result.data.token
    user.value = result.data.user
    localStorage.setItem(TOKEN_KEY, result.data.token)
    localStorage.setItem(USER_KEY, JSON.stringify(result.data.user))
    return result.data
  }

  async function logout() {
    try {
      await logoutApi()
    } finally {
      token.value = ''
      user.value = null
      localStorage.removeItem(TOKEN_KEY)
      localStorage.removeItem(USER_KEY)
    }
  }

  async function register(payload: RegisterPayload) {
    const result = await registerApi(payload)
    token.value = result.data.token
    user.value = result.data.user
    localStorage.setItem(TOKEN_KEY, result.data.token)
    localStorage.setItem(USER_KEY, JSON.stringify(result.data.user))
    return result.data
  }

  return { token, user, isLoggedIn, firstLogin, login, register, logout }
})