import request, { type ApiResult } from '@/utils/request'

export interface UserInfo {
  id: number
  username: string
  nickname: string
  avatar?: string
  phone?: string
  email?: string
  status: number
  lastLoginTime?: string
  firstLogin: number
  roles?: string[]
}

export interface LoginResponse {
  token: string
  user: UserInfo
  firstLogin: boolean
}

export interface RegisterPayload {
  username: string
  password: string
  confirmPassword: string
  nickname?: string
  /** 邀请码：后端开启注册限制时必填 */
  inviteCode?: string
}

export function login(data: { username: string; password: string }) {
  return request.post<unknown, ApiResult<LoginResponse>>('/auth/login', data)
}

export function register(data: RegisterPayload) {
  return request.post<unknown, ApiResult<LoginResponse>>('/auth/register', data)
}

export function getMe() {
  return request.get<unknown, ApiResult<UserInfo>>('/auth/me')
}

export function changePassword(data: { oldPassword: string; newPassword: string }) {
  return request.post<unknown, ApiResult<null>>('/auth/change-password', data)
}

export function logout() {
  return request.post<unknown, ApiResult<null>>('/auth/logout')
}

/** 账户注销：普通用户可自行注销，管理员后端会拒绝 */
export function deactivateAccount() {
  return request.post<unknown, ApiResult<null>>('/auth/deactivate')
}