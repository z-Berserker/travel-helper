import request, { type ApiResult } from '@/utils/request'

export interface Expense {
  id: number; tripId?: number; title: string; category: string; amount: number
  currency?: string; payDate: string; payer: string; participants?: string
  splitType?: string; note?: string; city?: string; createTime?: string
}

export interface ExpenseSummary {
  total: number; personCount: number; perPerson: number
  byCategory: Record<string, number>; byPayer: Record<string, number>
  participants: string[]; balance: Record<string, number>; expenseCount: number
}

export interface Settlement {
  from: string; to: string; amount: number
}

export function addExpense(data: Partial<Expense>) {
  return request.post<unknown, ApiResult<Expense>>('/expenses', data)
}

export function listExpenses(params: { tripId?: number; payer?: string; category?: string }) {
  return request.get<unknown, ApiResult<Expense[]>>('/expenses', { params })
}

export function getSummary(tripId: number) {
  return request.get<unknown, ApiResult<ExpenseSummary>>('/expenses/summary', { params: { tripId } })
}

export function getSettlements(tripId: number) {
  return request.get<unknown, ApiResult<Settlement[]>>('/expenses/settlements', { params: { tripId } })
}

export function updateExpense(id: number, data: Partial<Expense>) {
  return request.put<unknown, ApiResult<Expense>>(`/expenses/${id}`, data)
}

export function deleteExpense(id: number) {
  return request.delete<unknown, ApiResult<void>>(`/expenses/${id}`)
}

export function resetExpenses(tripId: number) {
  return request.delete<unknown, ApiResult<void>>('/expenses/reset', { params: { tripId } })
}
