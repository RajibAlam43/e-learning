import { useQuery } from '@tanstack/react-query'
import { useLocale } from 'next-intl'
import { collectionService } from '@/services/collection.service'
import { QUERY_KEYS } from '@/constants/queryKeys'
import type { CollectionDetails } from '@/types'

export function useProgram(slug: string, initialData?: CollectionDetails) {
  const locale = useLocale()
  return useQuery({
    queryKey: [...QUERY_KEYS.program(slug), locale],
    queryFn: ({ signal }) => collectionService.getCollectionBySlug(slug, signal, locale),
    initialData,
    enabled: !!slug,
  })
}
