'use client'

import { useState } from 'react'
import Image from 'next/image'
import Link from 'next/link'
import { useTranslations } from 'next-intl'
import { ChevronLeft, ChevronDown, Award, Users, ShoppingCart, Check } from 'lucide-react'
import { useProgram } from '@/hooks/usePrograms'
import { useCartStore } from '@/store/cart.store'
import type { CartItem } from '@/store/cart.store'
import { ErrorState } from '@/components/shared/ErrorState'
import type { components } from '@/types/api'
import type { CollectionDetails } from '@/types'

type CollectionCourse = components['schemas']['CollectionCourseSummaryResponse']

interface ProgramDetailClientProps {
  slug: string
  initialData: CollectionDetails
}

export default function ProgramDetailClient({ slug, initialData }: ProgramDetailClientProps) {
  const t = useTranslations('programDetail')
  const { data: program, isLoading, isError, error, refetch } = useProgram(slug, initialData)
  const cart = useCartStore()

  if (isLoading && !program) {
    return (
      <main className="min-h-screen bg-white">
        <div className="container mx-auto px-5 py-12">
          <div className="animate-pulse space-y-6">
            <div className="h-10 w-80 rounded bg-[var(--color-neutral-100)]" />
            <div className="h-5 w-96 rounded bg-[var(--color-neutral-100)]" />
          </div>
        </div>
      </main>
    )
  }

  if (isError && !program) {
    return (
      <main className="min-h-screen bg-white">
        <div className="container mx-auto px-5 py-12">
          <ErrorState message={error?.message ?? t('notFound')} onRetry={() => refetch()} />
        </div>
      </main>
    )
  }

  if (!program) return null

  const req = program.programRequirements
  const inCart = cart.has('COLLECTION', program.id ?? '')
  const priceDisplay = program.priceBdt != null ? `${program.priceBdt.toLocaleString()} BDT` : t('tba')

  function addToCart() {
    if (!program?.id || inCart) return
    cart.addItem({ itemType: 'COLLECTION', id: program.id, title: program.title ?? '', slug: program.slug ?? slug, priceBdt: program.priceBdt ?? null, thumbnailUrl: program.thumbnailUrl })
  }

  // Group curriculum courses by their term label, preserving first-seen order.
  // Courses without a term label fall back to a single ungrouped list.
  const courses = program.courses ?? []
  const termOrder: string[] = []
  const byTerm = new Map<string, CollectionCourse[]>()
  for (const course of courses) {
    const key = course.termLabel ?? ''
    if (!byTerm.has(key)) { byTerm.set(key, []); termOrder.push(key) }
    byTerm.get(key)!.push(course)
  }

  return (
    <main className="min-h-screen bg-white">
      <section className="relative pt-[48px] pb-16 bg-cover bg-center" style={{ backgroundImage: "url('/images/programs-header-bg.png')" }}>
        <div className="container relative z-10 mx-auto flex flex-col items-start gap-10 px-5">
          <Link href="/programs" className="group flex items-center gap-2 no-underline hover:opacity-80 transition-all duration-200">
            <ChevronLeft className="h-6 w-6 text-white transition-transform duration-200 group-hover:-translate-x-1" />
            <span className="underline leading-6 font-medium text-white font-sans">{t('allPrograms')}</span>
          </Link>
          <div className="flex w-full flex-col items-start gap-4">
            <span className="font-sans text-sm font-semibold text-[#c7d2fe]">{t('eyebrow')}</span>
            <h1 className="m-0 w-full text-[52px] font-medium leading-[56px] tracking-[-1px] text-white font-heading max-[750px]:text-[42px] max-[750px]:leading-[45px] max-[450px]:text-[31px] max-[450px]:leading-[34px]">
              {program.title}
            </h1>
            {program.shortDescription && (
              <p className="text-lg leading-7 text-[#d4d4d4] font-sans max-w-[640px]">{program.shortDescription}</p>
            )}
          </div>
        </div>

        <section className="container mx-auto px-5 relative z-10">
          <div className="flex w-full items-start flex-wrap overflow-hidden rounded-xl border-2 border-white gap-y-5 max-lg:flex-col mb-[-120px] lg:mb-[-170px] mt-10">
            <div className="relative h-[260px] w-[260px] shrink-0 overflow-hidden bg-[#e8ebf1] max-lg:h-[180px] max-lg:w-full">
              {program.thumbnailUrl ? (
                <Image src={program.thumbnailUrl} alt={program.title ?? ''} fill className="object-cover" sizes="260px" />
              ) : null}
            </div>
            <div className="flex flex-1 flex-col items-start justify-between gap-5 bg-white p-8 min-w-[419px] max-[750px]:min-w-full max-[450px]:p-5 h-full max-lg:h-auto">
              <h3 className="m-0 w-full text-2xl font-medium leading-8 text-[#1c3873] font-heading max-[450px]:text-[19px] max-[450px]:leading-[26px]">{t('secureYourSeat')}</h3>
              <div className="flex w-full items-start gap-[11.5px] opacity-[0.9] text-base text-[#5e5f5c] font-sans max-lg:flex-row max-lg:flex-wrap">
                <div className="flex flex-1 flex-col gap-3 min-w-[195px]">
                  {req?.requiredCredits != null && <div className="flex w-full items-center gap-2"><Check className="h-[18px] w-[18px] shrink-0 text-[#af840b]" /><span className="flex-1 leading-6 font-medium">{t('creditsToGraduate', { count: req.requiredCredits })}</span></div>}
                  {req?.expectedDurationMonths != null && <div className="flex w-full items-center gap-2"><Check className="h-[18px] w-[18px] shrink-0 text-[#af840b]" /><span className="flex-1 leading-6 font-medium">{t('expectedDuration', { count: req.expectedDurationMonths })}</span></div>}
                </div>
                <div className="flex flex-1 flex-col gap-3 min-w-[195px]">
                  {program.courseCount != null && <div className="flex w-full items-center gap-2"><Check className="h-[18px] w-[18px] shrink-0 text-[#af840b]" /><span className="flex-1 leading-6 font-medium">{t('courseCount', { count: program.courseCount })}</span></div>}
                  {req?.electiveCreditLimit != null && req.electiveCreditLimit > 0 && <div className="flex w-full items-center gap-2"><Check className="h-[18px] w-[18px] shrink-0 text-[#af840b]" /><span className="flex-1 leading-6 font-medium">{t('electiveCredits', { count: req.electiveCreditLimit })}</span></div>}
                </div>
              </div>
            </div>
            <div className="flex w-[319px] flex-col items-center justify-center gap-5 bg-[#ffefcc] p-8 text-center max-lg:w-full max-lg:p-5">
              <div className="flex w-full flex-col items-center justify-center gap-1">
                <span className="text-sm leading-6 font-medium text-[#5e5f5c] font-sans opacity-[0.7]">{t('programFee')}</span>
                <h2 className="m-0 text-[29px] leading-[35px] tracking-[-1px] font-semibold text-[#1b1c1a]">{priceDisplay}</h2>
              </div>
              {inCart ? (
                <Link href="/cart" className="flex h-11 w-full items-center justify-center gap-2 rounded-[6px] px-5 py-2.5 text-base font-semibold text-[#1c3873] no-underline border border-[#1c3873] transition-all duration-200 hover:bg-[#f4f9ff]">{t('viewCart')}</Link>
              ) : (
                <button type="button" onClick={addToCart} className="flex h-11 w-full items-center justify-center gap-2 rounded-[6px] px-5 py-2.5 text-base font-semibold text-white transition-all duration-200 hover:opacity-90 hover:shadow-lg hover:scale-[1.02] cursor-pointer bg-[linear-gradient(20deg,#4f67d8_0%,#3a4fc2_46.8%,#2e3fa8_78%)]">
                  <ShoppingCart className="h-5 w-5" />{t('addToCart')}
                </button>
              )}
            </div>
          </div>
        </section>
      </section>

      {program.description && (
        <section className="container mx-auto px-5 pt-[150px] lg:pt-[200px] pb-12">
          <h2 className="mb-4 font-heading text-2xl font-semibold text-[#1c3873]">{t('about')}</h2>
          <p className="max-w-[800px] font-sans text-base leading-7 text-[#5e5f5c] whitespace-pre-line">{program.description}</p>
        </section>
      )}

      {program.instructorNames && program.instructorNames.length > 0 && (
        <section className="container mx-auto px-5 pb-4">
          <p className="flex items-center gap-2 font-sans text-sm text-[#5e5f5c]"><Users className="h-4 w-4" />{t('taughtBy', { names: program.instructorNames.join(', ') })}</p>
        </section>
      )}

      {courses.length > 0 && (
        <section className="bg-[#f5f5f5] py-12">
          <div className="container mx-auto px-5 flex flex-col gap-6">
            <h2 className="font-heading text-[28px] md:text-[36px] font-semibold text-[#1c3873]">{t('curriculum')}</h2>
            <div className="flex flex-col gap-10">
              {termOrder.map((term) => (
                <div key={term || '__none__'} className="flex flex-col gap-5">
                  {term && (
                    <div className="flex items-center gap-3">
                      <span className="font-sans text-sm font-medium text-[#5e5f5c] whitespace-nowrap">{term}</span>
                      <span className="h-px flex-1 border-t border-dashed border-[#d6d3cb]" />
                    </div>
                  )}
                  <div className="flex flex-col gap-4">
                    {byTerm.get(term)!.map((course) => <CurriculumRow key={course.id} course={course} isInCart={course.id ? cart.has('COURSE', course.id) : false} onAddToCart={cart.addItem} />)}
                  </div>
                </div>
              ))}
            </div>
          </div>
        </section>
      )}
    </main>
  )
}

function CurriculumRow({ course, isInCart, onAddToCart }: { course: CollectionCourse; isInCart: boolean; onAddToCart: (item: CartItem) => void }) {
  const t = useTranslations('programDetail')
  const [open, setOpen] = useState(false)
  const hasPrereqs = course.prerequisiteTitles && course.prerequisiteTitles.length > 0

  return (
    <div className="rounded-xl bg-white shadow-[0px_2px_6px_0px_rgba(16,24,40,0.06)] overflow-hidden">
      <div className="flex items-center gap-4 p-6">
        <span className="font-heading text-2xl text-[#c7cad1] w-8 shrink-0">{String(course.position ?? 0).padStart(2, '0')}</span>
        <div className="min-w-0 flex-1">
          <h3 className="font-sans text-base font-bold text-[#1c3873] truncate">{course.title}</h3>
          <p className="font-sans text-sm text-[#5e5f5c]">{course.isMandatory === false ? t('elective') : t('mandatory')}{!course.available && ` · ${t('comingSoon')}`}</p>
        </div>
        {course.credits != null && (
          <span className="hidden sm:inline-flex items-center gap-1 rounded-full bg-[#f4f9ff] px-3 py-1 font-sans text-xs font-semibold text-[#2563eb] shrink-0">
            <Award className="h-3.5 w-3.5" />{t('credits', { count: course.credits })}
          </span>
        )}
        {course.available && course.id && (
          <button
            type="button"
            onClick={() => !isInCart && onAddToCart({ itemType: 'COURSE', id: course.id!, title: course.title ?? '', slug: course.slug ?? '', priceBdt: null, thumbnailUrl: course.thumbnailUrl })}
            aria-label={`${t('addToCart')}: ${course.title}`}
            className={`shrink-0 flex h-10 w-10 items-center justify-center rounded-full border transition-colors ${isInCart ? 'border-[#2563eb] bg-[#2563eb] text-white' : 'border-[#e5e5e5] text-[#1c3873] hover:bg-[#f4f9ff]'}`}
          >
            <ShoppingCart className="h-[18px] w-[18px]" />
          </button>
        )}
        <button type="button" onClick={() => setOpen(!open)} aria-label={`${open ? 'Collapse' : 'Expand'}: ${course.title}`} className="shrink-0 flex h-10 w-10 items-center justify-center rounded-full text-[#1c3873] transition-colors hover:bg-[#f4f9ff]">
          <ChevronDown className={`h-5 w-5 transition-transform duration-200 ${open ? 'rotate-180' : ''}`} />
        </button>
      </div>
      {open && (
        <div className="border-t border-[#f0eee7] px-6 py-5 bg-[#fafaf9]">
          <div className="flex flex-wrap items-center justify-between gap-4">
            <div className="flex flex-col gap-2">
              {hasPrereqs ? (
                <span className="font-sans text-sm text-[#5e5f5c]">{t('prerequisite')}: <span className="font-semibold text-[#1c3873]">{course.prerequisiteTitles!.join(', ')}</span></span>
              ) : (
                <span className="font-sans text-sm text-[#5e5f5c]">{t('noPrerequisite')}</span>
              )}
            </div>
            {course.available && course.slug && (
              <Link href={`/courses/${course.slug}`} className="inline-flex h-10 items-center justify-center gap-2 rounded-[6px] px-4 font-sans text-sm font-semibold text-white no-underline bg-[linear-gradient(20deg,#4f67d8_0%,#3a4fc2_46.8%,#2e3fa8_78%)]">
                {t('courseDetails')}
              </Link>
            )}
          </div>
        </div>
      )}
    </div>
  )
}
