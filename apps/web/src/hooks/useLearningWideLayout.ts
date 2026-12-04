'use client'
import { useSyncExternalStore } from 'react'
import { LEARNING_CONTENT_MEDIA_QUERY as query } from '@/lib/course-learning-layout'
function subscribe(callback: () => void) {
  const media = window.matchMedia(query)
  media.addEventListener('change', callback)
  return () => media.removeEventListener('change', callback)
}
export function useLearningWideLayout() {
  return useSyncExternalStore(subscribe, () => window.matchMedia(query).matches, () => false)
}
