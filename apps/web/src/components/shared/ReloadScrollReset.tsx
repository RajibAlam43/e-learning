'use client'

import { useEffect } from 'react'

export function ReloadScrollReset() {
  useEffect(() => {
    const navigation = performance.getEntriesByType('navigation')[0] as PerformanceNavigationTiming | undefined
    if (navigation?.type !== 'reload' || window.location.hash) return
    const reset = () => window.scrollTo({ top: 0, left: 0, behavior: 'instant' })
    reset()
    window.addEventListener('pageshow', reset, { once: true })
    return () => window.removeEventListener('pageshow', reset)
  }, [])

  return null
}
