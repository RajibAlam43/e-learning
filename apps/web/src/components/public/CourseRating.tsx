'use client'

import { Star } from 'lucide-react'
import { useTranslations } from 'next-intl'

export function CourseRating({ averageRating, totalReviews }: { averageRating?: number | null; totalReviews?: number | null }) {
  const t = useTranslations('courses.card')
  if (averageRating == null || !Number.isFinite(averageRating) || !totalReviews || totalReviews < 1) return null
  return (
    <span role="img" aria-label={t('ratingLabel', { rating: averageRating.toFixed(1), count: totalReviews })} className="inline-flex shrink-0 items-center gap-1 font-sans text-sm leading-[150%] text-[#1c3873]">
      <Star aria-hidden="true" className="h-4 w-4 fill-amber-500 text-amber-500" />
      <span aria-hidden="true">{averageRating.toFixed(1)} ({totalReviews})</span>
    </span>
  )
}
