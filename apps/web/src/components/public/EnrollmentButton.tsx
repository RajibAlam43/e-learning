'use client'

import Link from 'next/link'
import type { ReactNode } from 'react'
import { cn } from '@/lib/utils'

export function EnrollmentButton({ href, onClick, disabled, compact = false, children }: {
  href?: string
  onClick?: () => void
  disabled?: boolean
  compact?: boolean
  children: ReactNode
}) {
  const className = cn(
    'flex h-11 w-full items-center justify-center rounded-[6px] font-semibold text-white no-underline transition-all duration-200 hover:opacity-90 hover:shadow-lg disabled:cursor-not-allowed disabled:opacity-50',
    compact ? 'w-auto min-w-0 shrink-0 self-end gap-2 px-4 py-2.5 text-sm' : 'gap-2 px-5 py-2.5 text-base hover:scale-[1.02] max-lg:w-auto max-lg:shrink-0 max-lg:px-4 max-lg:text-sm',
  )
  const style = {
    background: 'linear-gradient(19.99deg, #4f67d8, #3a4fc2 60%, #2e3fa8)',
    boxShadow: '0 -1px 0 0 rgba(0,0,0,0.18) inset, 0 1px 0 0 rgba(255,255,255,0.12) inset',
  }
  return href && !disabled ? <Link href={href} className={className} style={style}>{children}</Link>
    : <button type="button" disabled={disabled} onClick={onClick} className={className} style={style}>{children}</button>
}
