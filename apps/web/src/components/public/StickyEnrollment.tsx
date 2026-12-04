'use client'

import { useEffect, useRef, useState, type ReactNode } from 'react'
import { createPortal } from 'react-dom'

/** Preserve the hero card's space while its compact controls follow the reader. */
export function StickyEnrollment({ children, compact, className = '' }: {
  children: ReactNode; compact: ReactNode; className?: string
}) {
  const anchorRef = useRef<HTMLDivElement>(null)
  const [layout, setLayout] = useState<{ left: number; width: number; top: number; height: number; offset: number; active: boolean } | null>(null)

  useEffect(() => {
    const anchor = anchorRef.current
    const header = document.querySelector('[data-public-header]')
    const main = anchor?.closest('main')
    if (!anchor || !header || !main) return
    const measure = () => {
      const rect = anchor.getBoundingClientRect()
      const headerBottom = Math.max(0, header.getBoundingClientRect().bottom)
      const offset = headerBottom + (window.innerWidth < 640 ? 8 : 12)
      const mainBottom = main.getBoundingClientRect().bottom
      // The track stays in document coordinates. CSS handles every scroll frame
      // and its footer boundary; React only switches the visible controls.
      const next = {
        left: rect.left + window.scrollX,
        width: rect.width,
        top: rect.top + window.scrollY,
        height: Math.max(0, mainBottom - rect.top),
        offset,
        active: rect.top <= offset,
      }
      setLayout(current => current && Object.keys(next).every(key => current[key as keyof typeof next] === next[key as keyof typeof next]) ? current : next)
    }
    const observer = new ResizeObserver(measure)
    observer.observe(anchor)
    observer.observe(header)
    observer.observe(main)
    window.addEventListener('scroll', measure, { passive: true })
    window.addEventListener('resize', measure)
    measure()
    return () => {
      observer.disconnect()
      window.removeEventListener('scroll', measure)
      window.removeEventListener('resize', measure)
    }
  }, [])

  const active = layout?.active ?? false
  return <div ref={anchorRef} className={`${className} [overflow-anchor:none]`}>
    <div className={`transition-opacity duration-150 motion-reduce:transition-none ${active ? 'opacity-0' : 'opacity-100'}`} inert={active} aria-hidden={active ? true : undefined}>{children}</div>
    {layout && createPortal(<div data-enrollment-track style={{ left: layout.left, width: layout.width, top: layout.top, height: layout.height }} className="pointer-events-none absolute z-40">
      <div data-sticky-enrollment style={{ top: layout.offset }} inert={!active} aria-hidden={!active ? true : undefined} className={`sticky overflow-hidden rounded-xl bg-[#ffefcc] shadow-[0_8px_24px_-8px_rgba(28,56,115,0.22)] transition-opacity duration-150 motion-reduce:transition-none supports-backdrop-filter:bg-[#ffefcc]/75 supports-backdrop-filter:backdrop-blur-md [&>div]:p-1 [&_a]:self-center [&_button]:self-center [&_img]:rounded-lg ${active ? 'pointer-events-auto opacity-100' : 'opacity-0'}`}>
        {compact}
      </div>
    </div>, document.body)}
  </div>
}
