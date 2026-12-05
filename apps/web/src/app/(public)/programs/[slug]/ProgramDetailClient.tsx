'use client'

import { useState } from 'react'
import Image from 'next/image'
import Link from 'next/link'
import { useTranslations } from 'next-intl'
import { ChevronLeft } from 'lucide-react'
import { useProgram } from '@/hooks/usePrograms'
import { EnrollmentButton } from '@/components/public/EnrollmentButton'
import { ProgramCurriculumRow } from '@/components/public/ProgramCurriculumRow'
import { usePublicSemesters } from '@/services/semester-enrollment.service'
import { useCartStore } from '@/store/cart.store'
import { ErrorState } from '@/components/shared/ErrorState'
import { ProgramHighlights, PROGRAM_HIGHLIGHT_ICONS, type ProgramHighlightItem } from '@/components/public/ProgramHighlights'
import { RequirementsBand } from '@/components/public/RequirementsBand'
import { ProgramFormat } from '@/components/public/ProgramFormat'
import { ProgramInstructorsSection } from '@/components/public/ProgramInstructorsSection'
import { CourseOutcomes } from '@/components/public/CourseOutcomes'
import type { components } from '@/types/api'
import type { CollectionDetails } from '@/types'

type CollectionCourse = components['schemas']['CollectionCourseSummaryResponse']

interface ProgramDetailClientProps {
  slug: string
  initialData: CollectionDetails
}

export default function ProgramDetailClient({ slug, initialData }: ProgramDetailClientProps) {
  const t = useTranslations('programDetail')
  const tc = useTranslations('courses')
  const { data: program, isLoading, isError, error, refetch } = useProgram(slug, initialData)
  const cart = useCartStore()
  const te = useTranslations('enrollment')
  const semesters = usePublicSemesters()
  const [paymentMode, setPaymentMode] = useState<'full' | 'semester'>('semester')
  const selectedSemester = semesters.data?.find(s => s.registrationOpen) ?? semesters.data?.[0]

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

  const fullProgramAvailable = program.priceBdt != null && program.priceBdt > 0
  const purchaseMode = fullProgramAvailable ? paymentMode : 'semester'
  const req = program.programRequirements
  const inCart = cart.items.some(item => item.itemType === 'COLLECTION' && item.id === program.id)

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
  const displayedPriceBdt = purchaseMode === 'semester' ? selectedSemester?.enrollmentPriceBdt ?? 7500 : program.priceBdt
  const priceDisplay = displayedPriceBdt != null ? `${displayedPriceBdt.toLocaleString()} BDT` : t('tba')

  // Only the highlights a program actually has data for are rendered, so a
  // program missing most of these fields doesn't leave a half-empty column
  // floating under the "secure your seat" heading.
  const seatHighlights = [
    req?.requiredCredits != null && { key: 'credits', text: t('creditsToGraduate', { count: req.requiredCredits }) },
    req?.expectedDurationMonths != null && { key: 'duration', text: t('expectedDuration', { count: req.expectedDurationMonths }) },
    program.courseCount != null && { key: 'courseCount', text: t('courseCount', { count: program.courseCount }) },
    req?.electiveCreditLimit != null && req.electiveCreditLimit > 0 && { key: 'elective', text: t('electiveCredits', { count: req.electiveCreditLimit }) },
  ].filter((item): item is { key: string; text: string } => Boolean(item))


  function paymentToggle(compact: boolean) {
    if (!fullProgramAvailable) return null
    return <div role="group" aria-label={te('price')} className={compact
      ? 'inline-flex h-4 w-[104px] max-w-full shrink-0 items-center rounded bg-[#fff5eb] lg:hidden'
      : 'hidden w-[240px] max-w-full shrink-0 items-center justify-center gap-3 rounded-lg bg-[#fff5eb] p-1 lg:inline-flex'}>
      {(['full', 'semester'] as const).map(mode => <button key={mode} type="button" onClick={() => setPaymentMode(mode)} aria-pressed={purchaseMode === mode} aria-label={mode === 'full' ? te('fullProgram') : te('semester')} title={mode === 'full' ? te('fullProgram') : te('semester')} className={`${compact ? `h-4 px-1 ${mode === 'semester' ? 'text-[9px]' : 'text-[10px]'} leading-4` : 'px-3 py-1 text-sm leading-[21px]'} min-w-0 flex-1 whitespace-nowrap rounded font-sans font-normal transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#8c7355] ${purchaseMode === mode ? 'bg-[#8c7355] text-white' : 'text-[#8c7355] hover:bg-[#8c7355]/10'}`}>
        {mode === 'full' ? te(compact ? 'fullShort' : 'fullProgram') : te('semester')}
      </button>)}
    </div>
  }

  // Full-program purchases retain the program's advertised fee.
  const highlightItems = [
    program.collectionType && {
      key: 'degreeType',
      icon: PROGRAM_HIGHLIGHT_ICONS.degreeType,
      value: tc(`programs.types.${program.collectionType}`),
      label: t('highlights.degreeType'),
    },
    req?.requiredCredits != null && {
      key: 'totalCredits',
      icon: PROGRAM_HIGHLIGHT_ICONS.totalCredits,
      value: String(req.requiredCredits),
      label: t('highlights.totalCredits'),
    },
    program.title && {
      key: 'degreeTitle',
      icon: PROGRAM_HIGHLIGHT_ICONS.degreeTitle,
      value: program.title,
      label: t('highlights.degreeTitle'),
    },
    req?.expectedDurationMonths != null && {
      key: 'duration',
      icon: PROGRAM_HIGHLIGHT_ICONS.duration,
      value: t('highlights.duration', { count: req.expectedDurationMonths }),
      label: t('highlights.durationLabel'),
    },
    courses.length > 0 && {
      key: 'payment',
      icon: PROGRAM_HIGHLIGHT_ICONS.payment,
      value: te(purchaseMode === 'semester' ? 'semester' : 'fullProgram'),
      label: t('highlights.paymentLabel'),
    },
  ].filter((item): item is ProgramHighlightItem => Boolean(item))

  const formatItems = [t('format.item1'), t('format.item2'), t('format.item3'), t('format.item4'), t('format.item5')]

  return (
    <main className="min-h-screen bg-white">
      <section className="relative pt-6 sm:pt-8 pb-16 bg-cover bg-center" style={{ backgroundImage: "url('/images/programs-header-bg.png')" }}>
        <div className="container relative z-10 mx-auto flex flex-col items-start gap-6 px-5">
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
          <div className="mt-10 mb-[-105px] lg:mb-[-190px] w-full">
          <div className="relative flex w-full items-stretch overflow-hidden rounded-xl after:pointer-events-none after:absolute after:inset-0 after:rounded-[inherit] after:border-2 after:border-white lg:h-[265px] max-lg:min-h-[84px]">
            <div className="relative w-[81px] shrink-0 bg-[#e8ebf1] max-[360px]:w-14 lg:w-[220px]">
              {program.thumbnailUrl && (
                <Image src={program.thumbnailUrl} alt={program.title ?? ''} fill className="object-cover" sizes="220px" />
              )}
            </div>
            <div className="flex flex-1 flex-col items-start justify-between gap-5 bg-white p-8 min-w-[360px] max-[750px]:min-w-full max-[450px]:p-5 h-full max-lg:hidden">
              <h3 className="m-0 w-full text-2xl font-medium leading-8 text-[#1c3873] font-heading max-[450px]:text-[19px] max-[450px]:leading-[26px]">{t('secureYourSeat')}</h3>
              {seatHighlights.length > 0 && (
                <div className="grid w-full grid-cols-2 gap-x-[11.5px] gap-y-3 opacity-[0.9] text-base text-[#5e5f5c] font-sans">
                  {seatHighlights.map((item) => (
                    <div key={item.key} className="flex min-w-0 items-center gap-2">
                      <Image src="/images/program-hero-check.svg" alt="" width={18} height={18} className="shrink-0" />
                      <span className="flex-1 leading-6 font-medium">{item.text}</span>
                    </div>
                  ))}
                </div>
              )}
            </div>
            <div className="flex w-[319px] shrink-0 flex-col items-center justify-center gap-5 bg-[#ffeedd] p-8 text-center max-lg:bg-[#ffefcc] max-lg:w-auto max-lg:min-w-0 max-lg:flex-1 max-lg:flex-row max-lg:flex-wrap max-lg:justify-between max-lg:gap-2 max-lg:px-3 max-lg:py-2">
              {paymentToggle(false)}
              <div className="flex w-full flex-col items-center justify-center gap-2 max-lg:w-auto max-lg:shrink-0 max-lg:items-start max-lg:gap-1">
                <span className="font-sans text-lg font-medium leading-7 text-[#5e5f5c] opacity-60 max-lg:hidden">{purchaseMode === 'semester' ? te('semesterFee') : te('programFee')}</span>
                {paymentToggle(true)}
                <h2 className="m-0 whitespace-nowrap font-sans text-[18px] font-semibold leading-6 tracking-[-1px] text-[#1b1c1a] min-[390px]:text-2xl lg:text-[36px] lg:leading-[44px]">{priceDisplay}</h2>
                {purchaseMode === 'semester' && !selectedSemester?.registrationOpen && <span role="status" className="text-sm text-[#5e5f5c]">{semesters.isLoading ? te('loading') : semesters.isError ? te('loadError') : tc('detail.closed')}</span>}
              </div>
              {purchaseMode === 'semester' ? selectedSemester?.registrationOpen && <EnrollmentButton href={selectedSemester?.registrationOpen ? `/checkout?semesterId=${selectedSemester.semesterId}&programId=${program.id}` : undefined}>
                <span className="max-lg:hidden">{tc('detail.enroll')}</span><span className="lg:hidden">{tc('detail.enrollShort')}</span><Image src="/images/program-enroll-chevron.svg" alt="" width={16} height={16} className="shrink-0" />
              </EnrollmentButton> : inCart ? <EnrollmentButton href="/cart">{t('viewCart')}<Image src="/images/program-enroll-chevron.svg" alt="" width={16} height={16} className="shrink-0" /></EnrollmentButton>
              : <EnrollmentButton href={`/checkout?collectionId=${program.id}`}><span className="max-lg:hidden">{tc('detail.enroll')}</span><span className="lg:hidden">{tc('detail.enrollShort')}</span><Image src="/images/program-enroll-chevron.svg" alt="" width={16} height={16} className="shrink-0" /></EnrollmentButton>}
            </div>
          </div>
          </div>
        </section>
      </section>

      {/* This offset clears the hero's overlapping "secure your seat" box (see its
          negative margin above). It lives here, not on the first child, because
          either section below can render null depending on program content. */}
      <div className="pt-10 mt-10 lg:mt-[160px]">
        {program.description && (
          <section className="container mx-auto px-5 pb-12">
            <h2 className="mb-4 font-heading text-2xl font-semibold text-[#1c3873]">{t('about')}</h2>
            <p className="max-w-[800px] font-sans text-base leading-7 text-[#5e5f5c] whitespace-pre-line">{program.description}</p>
          </section>
        )}

      </div>

      <ProgramHighlights title={t('highlightsTitle')} items={highlightItems} />
      <CourseOutcomes outcomes={program.outcomes} title={t('outcomesTitle')} />
      <RequirementsBand title={t('requirementsTitle')} requirements={program.requirements} />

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
                    {byTerm.get(term)!.map((course) => <ProgramCurriculumRow key={course.id} course={course} />)}
                  </div>
                </div>
              ))}
            </div>
          </div>
        </section>
      )}

      <ProgramFormat title={t('format.title')} items={formatItems} />
      <ProgramInstructorsSection instructors={program.featuredInstructors ?? []} />
    </main>
  )
}
