'use client'

import Link from 'next/link'
import { usePathname } from 'next/navigation'
import { ArrowLeft } from 'lucide-react'

export function StudentAdminNav({ userId }: { userId: string }) {
  const pathname = usePathname()
  const base = `/admin/students/${userId}`
  const pages = [
    ['semester-enrollment', 'Semester enrollment'],
    ['enrollments', 'Manual enrollment'],
    ['registrations', 'Program registrations'],
    ['academics', 'Academic record'],
  ]
  return <nav aria-label="Student administration" className="grid gap-4">
    <Link href="/admin/students" className="inline-flex min-h-10 w-fit items-center gap-2 rounded-lg px-2 text-sm font-medium text-[#1c3873] hover:bg-blue-50 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-600"><ArrowLeft aria-hidden className="h-4 w-4" />Students</Link>
    <div className="grid grid-cols-2 gap-2 rounded-xl bg-white p-2 shadow-[0_2px_6px_rgba(16,24,40,0.06)] sm:flex sm:flex-wrap">{pages.map(([path, label]) => {
      const href = `${base}/${path}`
      const active = pathname === href
      return <Link key={path} href={href} aria-current={active ? 'page' : undefined} className={`inline-flex min-h-11 items-center justify-center rounded-lg px-3 py-2 text-center text-sm font-medium transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-600 ${active ? 'bg-[#1c3873] text-white' : 'text-[#1c3873] hover:bg-[#f4f9ff]'}`}>{label}</Link>
    })}</div>
  </nav>
}
