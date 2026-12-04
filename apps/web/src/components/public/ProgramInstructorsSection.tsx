'use client'

import { useRef, useCallback } from 'react'
import Image from 'next/image'
import { useTranslations } from 'next-intl'
import { ChevronLeft, ChevronRight } from 'lucide-react'
import type { InstructorSummary } from '@/types'

function InstructorCard({ instructor, subtitle }: { instructor: InstructorSummary; subtitle: string | null }) {
  return (
    <article className="flex w-full shrink-0 snap-center flex-col gap-6 rounded-xl bg-white p-6 shadow-[0px_2px_6px_0px_rgba(16,24,40,0.06)] sm:flex-row sm:items-start sm:gap-8 md:w-[814px]">
      <div className="relative h-[220px] w-full shrink-0 overflow-hidden rounded-xl shadow-md sm:h-[280px] sm:w-[240px]">
        <Image
          src={instructor.avatarUrl || '/images/instructor.png'}
          alt={instructor.fullName ?? ''}
          fill
          className="object-cover"
          sizes="240px"
        />
      </div>
      <div className="flex min-w-0 flex-col items-start gap-2">
        <h3 className="m-0 font-heading text-2xl font-semibold leading-8 text-[#1c3873]">{instructor.fullName}</h3>
        {subtitle && <p className="m-0 font-sans text-sm font-semibold leading-5 text-[#af8d11]">{subtitle}</p>}
        {instructor.shortBio && <p className="m-0 font-sans text-base leading-7 text-[#5e5f5c]">{instructor.shortBio}</p>}
      </div>
    </article>
  )
}

export function ProgramInstructorsSection({ instructors }: { instructors: InstructorSummary[] }) {
  const t = useTranslations('programDetail')
  const scrollRef = useRef<HTMLDivElement>(null)

  const scrollBy = useCallback((dir: 'left' | 'right') => {
    const el = scrollRef.current
    if (!el) return
    const card = el.children[0] as HTMLElement | undefined
    const amount = (card?.offsetWidth ?? el.clientWidth) + 24
    el.scrollBy({ left: dir === 'left' ? -amount : amount, behavior: 'smooth' })
  }, [])

  if (instructors.length === 0) return null

  return (
    <section aria-labelledby="program-instructors-heading" className="w-full bg-[#f5f5f5] py-16 max-[450px]:py-10">
      <div className="container mx-auto px-5">
        <h2 id="program-instructors-heading" className="m-0 mb-6 font-heading text-[28px] font-semibold leading-9 text-[#1c3873] md:text-[36px]">
          {t('instructorsTitle')}
        </h2>
        <div className="relative">
          <div
            ref={scrollRef}
            role="region"
            aria-label={t('instructorsTitle')}
            className="flex snap-x snap-mandatory gap-6 overflow-x-auto scroll-smooth"
            style={{ scrollbarWidth: 'none', msOverflowStyle: 'none' }}
          >
            {instructors.map((instructor) => {
              const subtitle = [instructor.credentials, instructor.yearsExperience != null ? t('yearsExperience', { count: instructor.yearsExperience }) : null]
                .filter(Boolean)
                .join(' • ')
              return <InstructorCard key={instructor.id} instructor={instructor} subtitle={subtitle || null} />
            })}
          </div>
          {instructors.length > 1 && (
            <>
              <button
                type="button"
                onClick={() => scrollBy('left')}
                className="absolute left-2 top-1/2 z-10 -translate-y-1/2 flex items-center justify-center rounded-xl bg-white/80 p-3 transition-all duration-200 hover:bg-white hover:shadow-md hover:scale-105 max-sm:hidden"
                aria-label="Previous"
              >
                <ChevronLeft className="h-6 w-6 text-[#1c3873]" />
              </button>
              <button
                type="button"
                onClick={() => scrollBy('right')}
                className="absolute right-2 top-1/2 z-10 -translate-y-1/2 flex items-center justify-center rounded-xl bg-white/80 p-3 transition-all duration-200 hover:bg-white hover:shadow-md hover:scale-105 max-sm:hidden"
                aria-label="Next"
              >
                <ChevronRight className="h-6 w-6 text-[#1c3873]" />
              </button>
            </>
          )}
        </div>
      </div>
    </section>
  )
}
