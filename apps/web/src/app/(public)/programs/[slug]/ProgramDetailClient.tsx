'use client'

import { useState } from 'react'
import Image from 'next/image'
import Link from 'next/link'
import { useTranslations } from 'next-intl'
import { ChevronLeft, ChevronDown, Award, ShoppingCart, Check } from 'lucide-react'
import { useProgram } from '@/hooks/usePrograms'
import { useCourse } from '@/hooks/useCourses'
import { useCartStore } from '@/store/cart.store'
import type { CartItem } from '@/store/cart.store'
import { ErrorState } from '@/components/shared/ErrorState'
import { ProgramHighlights, PROGRAM_HIGHLIGHT_ICONS, type ProgramHighlightItem } from '@/components/public/ProgramHighlights'
import { RequirementsBand } from '@/components/public/RequirementsBand'
import { ProgramFormat } from '@/components/public/ProgramFormat'
import { ProgramInstructorsSection } from '@/components/public/ProgramInstructorsSection'
import { CourseOutcomes } from '@/components/public/CourseOutcomes'
import type { components } from '@/types/api'
import type { CollectionDetails } from '@/types'

type CollectionCourse = components['schemas']['CollectionCourseSummaryResponse']
type CourseSection = components['schemas']['CourseSectionResponse']

function sectionLessonCount(section: CourseSection): number {
  return section.items?.length
    ? section.items.filter((item) => (item.lesson || item.liveClass) && item.itemType !== 'QUIZ').length
    : (section.lessons ?? []).filter((lesson) => lesson.lessonType !== 'QUIZ').length
}

interface ProgramDetailClientProps {
  slug: string
  initialData: CollectionDetails
}

export default function ProgramDetailClient({ slug, initialData }: ProgramDetailClientProps) {
  const t = useTranslations('programDetail')
  const tc = useTranslations('courses')
  const { data: program, isLoading, isError, error, refetch } = useProgram(slug, initialData)
  const cart = useCartStore()
  // Deviates from Figma: defaults to "Semester" for programs longer than a year and
  // "Full" otherwise. Uses initialData (always present, SSR-fetched) rather than the
  // query's `program` so the default is correct on the very first render.
  const [paymentMode, setPaymentMode] = useState<'full' | 'semester'>(() =>
    (initialData?.programRequirements?.expectedDurationMonths ?? 0) > 12 ? 'semester' : 'full',
  )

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
  const distinctTerms = termOrder.filter(Boolean).length

  // Deviates from Figma: Figma's hero shows a "Full" vs "Term" price toggle; this is
  // "Full" vs "Semester" instead. There's no dedicated per-semester price field on the
  // program, so the semester price is derived by splitting the total price evenly across
  // the curriculum's distinct terms, and the toggle itself only appears when there's more
  // than one term to split across.
  const hasMultipleTerms = distinctTerms > 1
  const semesterPriceBdt = hasMultipleTerms && program.priceBdt != null ? Math.round(program.priceBdt / distinctTerms) : null
  const effectivePaymentMode = hasMultipleTerms ? paymentMode : 'full'
  const displayedPriceBdt = effectivePaymentMode === 'semester' && semesterPriceBdt != null ? semesterPriceBdt : program.priceBdt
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

  function addToCart() {
    if (!program?.id || inCart) return
    cart.addItem({ itemType: 'COLLECTION', id: program.id, title: program.title ?? '', slug: program.slug ?? slug, priceBdt: program.priceBdt ?? null, thumbnailUrl: program.thumbnailUrl })
  }

  // Only the highlights a program actually has data for are rendered, mirroring
  // seatHighlights above. "Payment" is derived from whether the curriculum spans
  // more than one distinct term label (term-wise payment) or just one (full only).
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
      value: distinctTerms > 1 ? t('highlights.paymentTermWise') : t('highlights.paymentFull'),
      label: t('highlights.paymentLabel'),
    },
  ].filter((item): item is ProgramHighlightItem => Boolean(item))

  const formatItems = [t('format.item1'), t('format.item2'), t('format.item3'), t('format.item4'), t('format.item5')]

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
          {/* Mirrors CourseDetailClient's hero card: on narrow screens it
              collapses to a compact horizontal strip (small thumbnail + price
              + button) instead of stacking every block full-width, which hid
              the card content below the fold. */}
          <div
            className={`flex w-full h-[220px] items-start flex-wrap overflow-hidden rounded-xl border-2 border-white gap-y-5 max-lg:h-[84px] max-lg:flex-nowrap max-lg:items-stretch mb-[-105px] mt-10 ${
              hasMultipleTerms ? 'lg:h-[268px] lg:mb-[-218px]' : 'lg:mb-[-170px]'
            }`}
          >
            <div
              className={`relative h-[220px] w-[220px] shrink-0 bg-[#e8ebf1] max-lg:h-[84px] max-lg:w-[118px] ${hasMultipleTerms ? 'lg:h-[268px]' : ''}`}
            >
              {program.thumbnailUrl && (
                <Image src={program.thumbnailUrl} alt={program.title ?? ''} fill className="object-cover" sizes="220px" />
              )}
            </div>
            <div className="flex flex-1 flex-col items-start gap-5 bg-white p-8 min-w-[419px] max-[750px]:min-w-full max-[450px]:p-5 h-full max-lg:hidden">
              <h3 className="m-0 w-full text-2xl font-medium leading-8 text-[#1c3873] font-heading max-[450px]:text-[19px] max-[450px]:leading-[26px]">{t('secureYourSeat')}</h3>
              {seatHighlights.length > 0 && (
                <div className="grid w-full grid-cols-2 gap-x-[11.5px] gap-y-3 opacity-[0.9] text-base text-[#5e5f5c] font-sans">
                  {seatHighlights.map((item) => (
                    <div key={item.key} className="flex min-w-[195px] items-center gap-2">
                      <Check className="h-[18px] w-[18px] shrink-0 text-[#af840b]" />
                      <span className="flex-1 leading-6 font-medium">{item.text}</span>
                    </div>
                  ))}
                </div>
              )}
            </div>
            <div className="flex w-[319px] flex-col items-center justify-center gap-5 bg-[#ffefcc] p-8 text-center max-lg:w-auto max-lg:flex-1 max-lg:flex-row max-lg:items-center max-lg:justify-between max-lg:gap-3 max-lg:p-3">
              {hasMultipleTerms && (
                <div className="flex w-full rounded-[6px] bg-white/60 p-1 max-lg:hidden">
                  {(['full', 'semester'] as const).map((mode) => (
                    <button
                      key={mode}
                      type="button"
                      onClick={() => setPaymentMode(mode)}
                      aria-pressed={effectivePaymentMode === mode}
                      className={`flex-1 rounded-[4px] py-1.5 font-sans text-sm font-semibold transition-colors ${
                        effectivePaymentMode === mode ? 'bg-[#1c3873] text-white' : 'text-[#5e5f5c] hover:text-[#1c3873]'
                      }`}
                    >
                      {t(`paymentMode.${mode}`)}
                    </button>
                  ))}
                </div>
              )}
              <div className="flex w-full flex-col items-center justify-center gap-1 max-lg:w-auto">
                <span className="text-sm leading-6 font-medium text-[#5e5f5c] font-sans opacity-[0.7] max-lg:hidden">
                  {effectivePaymentMode === 'semester' ? t('semesterFee') : t('programFee')}
                </span>
                <h2 className="m-0 text-[18px] leading-[26px] lg:text-[29px] lg:leading-[35px] tracking-[-1px] font-semibold text-[#1b1c1a]">{priceDisplay}</h2>
              </div>
              {inCart ? (
                <Link href="/cart" className="flex h-11 w-full items-center justify-center gap-2 rounded-[6px] px-5 py-2.5 text-base font-semibold text-[#1c3873] no-underline border border-[#1c3873] transition-all duration-200 hover:bg-[#f4f9ff] max-lg:w-auto max-lg:shrink-0 max-lg:px-4 max-lg:text-sm">{t('viewCart')}</Link>
              ) : (
                <button type="button" onClick={addToCart} className="flex h-11 w-full items-center justify-center gap-2 rounded-[6px] px-5 py-2.5 text-base font-semibold text-white transition-all duration-200 hover:opacity-90 hover:shadow-lg hover:scale-[1.02] cursor-pointer bg-[linear-gradient(20deg,#4f67d8_0%,#3a4fc2_46.8%,#2e3fa8_78%)] max-lg:w-auto max-lg:shrink-0 max-lg:px-4 max-lg:text-sm">
                  <ShoppingCart className="h-5 w-5" />{t('enroll')}
                </button>
              )}
            </div>
          </div>
        </section>
      </section>

      {/* This offset clears the hero's overlapping "secure your seat" box (see its
          negative margin above). It lives here, not on the first child, because
          either section below can render null depending on program content. */}
      <div className={`pt-10 mt-10 ${hasMultipleTerms ? 'lg:mt-[188px]' : 'lg:mt-35'}`}>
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
                    {byTerm.get(term)!.map((course) => <CurriculumRow key={course.id} course={course} isInCart={course.id ? cart.has('COURSE', course.id) : false} onAddToCart={cart.addItem} />)}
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

function CurriculumRow({ course, isInCart, onAddToCart }: { course: CollectionCourse; isInCart: boolean; onAddToCart: (item: CartItem) => void }) {
  const t = useTranslations('programDetail')
  const tLessons = useTranslations('courses.detail.curriculumTitle')
  const [open, setOpen] = useState(false)
  const prerequisiteCourses = course.prerequisiteCourses ?? []
  const hasPrereqs = prerequisiteCourses.length > 0 || (course.prerequisiteTitles && course.prerequisiteTitles.length > 0)
  // Fetched lazily, only once the row is expanded, so collapsed rows cost nothing.
  const canLoadCurriculum = open && course.available === true && !!course.slug
  const { data: courseDetails, isLoading: isLoadingCurriculum } = useCourse(canLoadCurriculum ? course.slug! : '__skip__')
  const sections = canLoadCurriculum ? (courseDetails?.sections ?? []) : []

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
        {course.id && (
          <button
            type="button"
            disabled={!course.enrollable}
            onClick={() => course.enrollable && !isInCart && onAddToCart({ itemType: 'COURSE', id: course.id!, title: course.title ?? '', slug: course.slug ?? '', priceBdt: null, thumbnailUrl: course.thumbnailUrl })}
            aria-label={`${t('addToCart')}: ${course.title}`}
            className={`shrink-0 flex h-10 w-10 items-center justify-center rounded-full border transition-colors ${
              !course.enrollable
                ? 'cursor-not-allowed border-[#e5e5e5] text-[#c7cad1]'
                : isInCart
                  ? 'border-[#2563eb] bg-[#2563eb] text-white'
                  : 'border-[#e5e5e5] text-[#1c3873] hover:bg-[#f4f9ff]'
            }`}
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
                <span className="font-sans text-sm text-[#5e5f5c]">
                  {t('prerequisite')}:{' '}
                  {prerequisiteCourses.length > 0
                    ? prerequisiteCourses.map((prereq, i) => (
                        <span key={prereq.id ?? prereq.title}>
                          {i > 0 && ', '}
                          {prereq.slug ? (
                            <Link href={`/courses/${prereq.slug}`} className="font-semibold text-[#1c3873] underline decoration-[#d6d3cb] underline-offset-4 hover:decoration-[#1c3873]">
                              {prereq.title}
                            </Link>
                          ) : (
                            <span className="font-semibold text-[#1c3873]">{prereq.title}</span>
                          )}
                        </span>
                      ))
                    : <span className="font-semibold text-[#1c3873]">{course.prerequisiteTitles!.join(', ')}</span>}
                </span>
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

          {canLoadCurriculum && (
            <div className="mt-5 border-t border-[#f0eee7] pt-4">
              {isLoadingCurriculum ? (
                <div className="animate-pulse space-y-3">
                  <div className="h-4 w-1/2 rounded bg-[var(--color-neutral-100)]" />
                  <div className="h-4 w-1/3 rounded bg-[var(--color-neutral-100)]" />
                </div>
              ) : sections.length > 0 ? (
                <ol className="m-0 flex w-full list-none flex-col items-start gap-3 p-0">
                  {sections.map((section, idx) => (
                    <li key={section.id ?? `${section.title}-${idx}`} className="flex w-full items-baseline gap-3">
                      <span className="font-sans text-sm text-[#a3a3a3] tabular-nums">{String(idx + 1).padStart(2, '0')}</span>
                      <span className="font-sans text-sm font-medium text-[#1c3873]">{section.title}</span>
                      <span className="font-sans text-xs text-[#999]">{sectionLessonCount(section)} {tLessons('lessons')}</span>
                    </li>
                  ))}
                </ol>
              ) : (
                <p className="font-sans text-sm text-[#5e5f5c]">{t('noCurriculumYet')}</p>
              )}
            </div>
          )}
        </div>
      )}
    </div>
  )
}
