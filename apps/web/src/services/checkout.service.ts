import { apiClient, authClient } from '@/lib/api-client'
import type { EnrollmentCoverage } from '@/components/academic/EnrollmentCoverageNote'
import type { CheckoutOrderResponse } from '@/types'

export interface PurchaseItem { itemType: 'COURSE' | 'COLLECTION'; courseId?: string; collectionId?: string }
export interface Purchase { items?: PurchaseItem[]; semesterId?: string; programId?: string }
export interface QuoteItem {
  itemType: 'COURSE' | 'COLLECTION' | 'SEMESTER'; id: string; title: string; slug?: string
  thumbnailUrl?: string; originalPrice: number; discountAmount: number; finalPrice: number
  discountReason?: string; error?: string; accessUrl?: string; creditLimit?: number; coverage?: EnrollmentCoverage
}
export interface CheckoutQuote {
  items: QuoteItem[]; subtotal: number; totalDiscount: number; totalAmount: number
  currency: string; personalized: boolean; errors: string[]
}
export interface AccountEntry { nextStep: 'PASSWORD' | 'VERIFY'; channel: 'EMAIL' | 'PHONE'; identifier: string; purpose: string }
export interface AccountSetup { fullName: string; needsPassword: boolean; complete: boolean }

export const checkoutService = {
  quote: async (purchase: Purchase, personalized = false) => (await apiClient.post<CheckoutQuote>(personalized ? '/checkout/quote' : '/public/checkout/quote', purchase)).data,
  create: async (purchase: Purchase, expectedTotal: number) => (await apiClient.post<CheckoutOrderResponse>('/checkout/confirm', { ...purchase, expectedTotal, agreedToTerms: true })).data,
  start: async (identifier: string) => (await authClient.post<AccountEntry>('/api/auth/continue', { identifier })).data,
  setup: async () => (await apiClient.get<AccountSetup>('/me/account-setup')).data,
  complete: async (fullName: string, password?: string) => (await apiClient.post<AccountSetup>('/me/account-setup', { fullName, password })).data,
}
