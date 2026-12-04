import { create } from 'zustand'
import type { ApiError } from '@/types'

export type StaffError = ApiError & { id: string; timestamp: string; page?: string }
export const useStaffErrors = create<{ errors: StaffError[]; add: (error: StaffError) => void; dismiss: (id: string) => void; clear: () => void; resolve: (method: string, path: string) => void }>(set => ({
  errors: [],
  add: error => set(state => ({ errors: [error, ...state.errors.filter(item => item.id !== error.id)].slice(0, 8) })),
  dismiss: id => set(state => ({ errors: state.errors.filter(error => error.id !== id) })),
  clear: () => set({ errors: [] }),
  resolve: (method, path) => set(state => ({ errors: state.errors.filter(error => error.method !== method || error.path !== path) })),
}))

export function reportStaffError(error: ApiError) {
  if (typeof window === 'undefined' || !/^\/(admin|instructor)(\/|$)/.test(window.location.pathname)) return
  useStaffErrors.getState().add({ ...error, message: error.message, page: window.location.pathname, id: error.requestId ?? `${error.method}:${error.path}:${error.code}:${error.message}`, timestamp: error.timestamp ?? new Date().toISOString() })
}

export function staffErrorMessage(cause: unknown, fallback = 'The action could not be completed.') {
  const error = cause && typeof cause === 'object' && 'message' in cause && typeof cause.message === 'string' ? cause as ApiError : null
  const message = error?.message || fallback
  reportStaffError({ ...error, message, code: error?.code ?? 'BROWSER_ERROR', status: error?.status ?? 0 })
  return message
}
