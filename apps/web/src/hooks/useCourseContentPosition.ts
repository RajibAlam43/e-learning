'use client'

import { useEffect, useRef, type RefObject, type UIEvent } from 'react'

export interface CourseContentPosition { positioned: boolean; top: number }

/** Move only the curriculum scroller, once; never override the student's browsing. */
export function useCourseContentPosition(activeId: string | null, position?: RefObject<CourseContentPosition>) {
  const ref = useRef<HTMLElement>(null)
  const local = useRef({ positioned: false, top: 0 })
  const savedRef = position ?? local
  useEffect(() => {
    const nav = ref.current
    if (!nav) return
    let restored = false
    const restore = () => {
      if (restored || !nav.clientHeight) return
      const active = nav.querySelector<HTMLElement>('[aria-current="step"]')
      const saved = savedRef.current
      if (!saved.positioned && !active) return
      nav.scrollTop = saved.positioned ? saved.top : Math.max(0,
        nav.scrollTop + active!.getBoundingClientRect().top - nav.getBoundingClientRect().top - (nav.clientHeight - active!.offsetHeight) / 2)
      saved.positioned = true
      saved.top = nav.scrollTop
      restored = true
    }
    restore()
    const observer = new ResizeObserver(restore)
    observer.observe(nav)
    return () => observer.disconnect()
  }, [activeId, savedRef])
  const moved = () => { savedRef.current.positioned = true }
  return { ref, onScroll: (event: UIEvent<HTMLElement>) => { savedRef.current.top = event.currentTarget.scrollTop }, onWheel: moved, onTouchStart: moved, onPointerDown: moved, onKeyDown: moved }
}
