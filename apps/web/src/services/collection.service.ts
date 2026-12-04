import { apiClient } from '@/lib/api-client'
import type { CertificateVerification, CollectionDetails, CollectionSummary } from '@/types'

export type CollectionType = 'PACK' | 'TRACK' | 'DIPLOMA' | 'DEGREE'

export const collectionService = {
  getPublicCollections: async (params?: { page?: number; size?: number; type?: CollectionType; sort?: string[] }) =>
    (await apiClient.get<{ content?: CollectionSummary[]; totalPages?: number; totalElements?: number }>('/public/collections', { params, paramsSerializer: { indexes: null } })).data,
  getPublicCollection: async (slug: string) => (await apiClient.get<CollectionDetails>(`/public/collections/${slug}`)).data,
  getCollectionBySlug: async (slug: string, signal?: AbortSignal, locale?: string): Promise<CollectionDetails> =>
    (await apiClient.get<CollectionDetails>(`/public/collections/${encodeURIComponent(slug)}`, { signal, ...(locale ? { headers: { 'Accept-Language': locale } } : {}) })).data,
  verifyCertificate: async (code: string) => (await apiClient.get<CertificateVerification>(`/public/certificates/verify/${encodeURIComponent(code)}`)).data,
  createSupportTicket: async (data: import('@/types').CreateSupportTicketRequest) => (await apiClient.post('/public/support/tickets', data)).data,
}
