import request, { type ApiResult } from '@/utils/request'

export type ReminderType = 'TRIP_START' | 'ITINERARY' | 'CUSTOM'
export type ReminderStatus = 'pending' | 'sent' | 'cancelled'

export interface TripReminder {
  id?: number
  tripId?: number | null
  userId?: number
  userName?: string
  type: ReminderType
  title: string
  content?: string
  remindTime?: string
  advanceMinutes?: number
  tripDay?: number | null
  status?: ReminderStatus
  createTime?: string
  tripTitle?: string
}

export interface UserNotification {
  id: number
  reminderId?: number
  type: string
  title: string
  content?: string
  tripId?: number
  readFlag: number
  popupFlag: number
  createTime?: string
  readTime?: string
  tripTitle?: string
}

export function listReminders(params?: { status?: string; type?: string }) {
  return request.get<unknown, ApiResult<TripReminder[]>>('/reminders', { params })
}

export function createReminder(data: Partial<TripReminder>) {
  return request.post<unknown, ApiResult<TripReminder>>('/reminders', data)
}

export function updateReminder(id: number, data: Partial<TripReminder>) {
  return request.put<unknown, ApiResult<TripReminder>>(`/reminders/${id}`, data)
}

export function cancelReminder(id: number) {
  return request.post<unknown, ApiResult<void>>(`/reminders/${id}/cancel`)
}

export function reactivateReminder(id: number) {
  return request.post<unknown, ApiResult<TripReminder>>(`/reminders/${id}/reactivate`)
}

export function deleteReminder(id: number) {
  return request.delete<unknown, ApiResult<void>>(`/reminders/${id}`)
}

export function listNotifications(params?: { unreadOnly?: boolean }) {
  return request.get<unknown, ApiResult<UserNotification[]>>('/notifications', { params })
}

export function unreadNotificationCount() {
  return request.get<unknown, ApiResult<number>>('/notifications/unread-count')
}

export function pendingPopupNotifications() {
  return request.get<unknown, ApiResult<UserNotification[]>>('/notifications/pending')
}

export function markPopupDone(ids: number[]) {
  return request.post<unknown, ApiResult<void>>('/notifications/popup-done', ids)
}

export function markNotificationRead(id: number) {
  return request.post<unknown, ApiResult<void>>(`/notifications/${id}/read`)
}

export function markAllNotificationsRead() {
  return request.post<unknown, ApiResult<void>>('/notifications/read-all')
}

export interface ReminderSyncResult {
  created: number
  updated: number
  removed: number
  skipped?: string
}

/** AI 重新规划完成后同步行程提醒：按规划天数生成/更新每日行程提醒 + 补建出发提醒 */
export function syncTripReminders(tripId: number) {
  return request.post<unknown, ApiResult<ReminderSyncResult>>(`/reminders/sync/${tripId}`)
}