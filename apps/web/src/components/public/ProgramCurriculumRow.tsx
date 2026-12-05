'use client'

import { useId, useState, type ReactNode } from 'react'
import Link from 'next/link'
import { useLocale, useTranslations } from 'next-intl'
import { ArrowRight, Award, Check, CheckCircle2, ChevronDown, Loader2, Plus, ShoppingCart } from 'lucide-react'
import { useCartStore } from '@/store/cart.store'
import { CourseContentCounts } from './CourseContentCounts'
import type { components } from '@/types/api'
type CollectionCourse = components['schemas']['CollectionCourseSummaryResponse']

export function ProgramCurriculumRow({ course, completed = false, mode = 'cart', enrolledCourseId, onEnroll, enrolling = false, enrollDisabled = false, selected = false, children }: { course: CollectionCourse; completed?: boolean; mode?: 'cart' | 'program'; enrolledCourseId?: string; onEnroll?: () => boolean; enrolling?: boolean; enrollDisabled?: boolean; selected?: boolean; children?: ReactNode }) {
  const t = useTranslations('programDetail')
  const m = useTranslations('courseManagement')
  const locale = useLocale()
  const cart = useCartStore()
  const [open, setOpen] = useState(false)
  const contentId = useId()
  const offerings = course.offerings ?? []
  const selfPacedCourse = offerings.find(offering => offering.studyMode === 'SELF_PACED')
  const isSelfPaced = course.studyMode === 'SELF_PACED' || (offerings.length === 1 && !!selfPacedCourse)
  const enrollableOfferings = offerings.filter(offering => offering.courseId && offering.enrollable)
  const singleOffering = enrollableOfferings.length === 1 ? enrollableOfferings[0] : undefined
  const courseTemplateId = course.courseTemplateId ?? course.id
  const offeringIds = offerings.flatMap(offering => offering.courseId ? [offering.courseId] : [])
  const selectedItem = cart.items.find(item => item.itemType === 'COURSE' && (offeringIds.includes(item.id) || courseTemplateId && item.courseTemplateId === courseTemplateId))
  const courseInCart = !!selectedItem
  const rowCartLabel = courseInCart ? t('removeFromCart') : offerings.length === 0 ? m('notRunning') : enrollableOfferings.length === 0 ? m('notOpen') : t('addToCart')
  const prerequisites = course.prerequisiteCourses ?? []

  function handleRowCart() {
    if (selectedItem) {
      cart.toggleCourse({ ...selectedItem, itemType: 'COURSE', courseTemplateId }, offeringIds)
    } else if (singleOffering?.courseId) {
      toggleOffering(singleOffering)
    } else {
      setOpen(true)
    }
  }
  function toggleOffering(offering: (typeof offerings)[number]) {
    if (!offering.courseId) return
    cart.toggleCourse({
      itemType: 'COURSE', id: offering.courseId, courseTemplateId,
      title: offering.title ?? '', slug: offering.slug ?? '',
      priceBdt: offering.priceBdt ?? null, thumbnailUrl: course.thumbnailUrl,
    }, offeringIds)
  }
  function scheduleLines(offering: (typeof offerings)[number]) {
    const timeZone = offering.timezone ?? 'Asia/Dhaka'
    const weekday = new Intl.DateTimeFormat(locale, { weekday: 'short', timeZone })
    const time = new Intl.DateTimeFormat(locale, { hour: 'numeric', minute: '2-digit', timeZone })
    const groups = new Map<string, Set<string>>()
    for (const slot of offering.classTimes ?? []) {
      if (!slot.startsAt) continue
      const start = new Date(slot.startsAt)
      const range = time.format(start) + (slot.endsAt ? `–${time.format(new Date(slot.endsAt))}` : '')
      if (!groups.has(range)) groups.set(range, new Set())
      groups.get(range)!.add(weekday.format(start))
    }
    return [...groups].map(([range, days]) => ({ days: [...days].join(', '), range }))
  }
  return <section className="overflow-hidden rounded-xl bg-white shadow-[0px_2px_6px_rgba(16,24,40,0.06)]">
    <div className="flex min-w-0 items-center gap-2 p-5 sm:gap-4 sm:p-6">
      <div className="flex min-w-0 flex-1 flex-wrap items-center gap-x-4 gap-y-2">
        <div className="min-w-0 flex-1 basis-40">
          <h3 className="break-words font-sans text-base font-bold text-[#1c3873]">{course.title}</h3>
          <p className="mt-1 text-sm text-[#5e5f5c]">{course.isMandatory === false ? t('elective') : t('mandatory')}{isSelfPaced && ` · ${m('selfPaced')}`}</p>
        </div>
        {course.credits != null && <span className="inline-flex shrink-0 items-center gap-1 rounded-full bg-[#f4f9ff] px-3 py-1 font-sans text-xs font-semibold text-[#2563eb]">
          <Award aria-hidden className="h-3.5 w-3.5" />{t('credits', { count: course.credits })}
        </span>}
      </div>
      {completed ? <span role="img" aria-label={t('completedCourse', { title: course.title ?? '' })} className="flex h-11 w-11 shrink-0 items-center justify-center text-green-700"><CheckCircle2 aria-hidden className="h-6 w-6" /></span> : mode === 'program' ? enrolledCourseId ? <Link href={`/student/courses/${enrolledCourseId}`} aria-label={t('continueCourse', { title: course.title ?? '' })} className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full border border-[#e5e5e5] text-[#1c3873] hover:bg-[#f4f9ff]"><ArrowRight aria-hidden className="h-5 w-5" /></Link> : <button type="button" onClick={() => { if (!onEnroll?.()) setOpen(true) }} disabled={enrollDisabled} aria-busy={enrolling} aria-pressed={selected} aria-label={t('enrollCourse', { title: course.title ?? '' })} aria-expanded={open} aria-controls={contentId} className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full border border-[#e5e5e5] text-[#1c3873] hover:bg-[#f4f9ff] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#2563eb] disabled:cursor-wait disabled:opacity-50">{enrolling ? <Loader2 aria-hidden className="h-5 w-5 animate-spin" /> : selected ? <Check aria-hidden className="h-5 w-5 text-green-700" /> : <Plus aria-hidden className="h-5 w-5" />}</button> : <button
        type="button"
        onClick={handleRowCart}
        disabled={enrollableOfferings.length === 0 && !courseInCart}
        aria-pressed={courseInCart}
        aria-label={`${rowCartLabel}: ${course.title}`}
        aria-controls={!singleOffering ? contentId : undefined}
        title={rowCartLabel}
        className={`flex h-11 w-11 shrink-0 items-center justify-center rounded-full border transition-colors disabled:cursor-not-allowed focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#2563eb] ${courseInCart ? 'border-[#2563eb] bg-[#2563eb] text-white' : enrollableOfferings.length === 0 ? 'border-[#e5e5e5] bg-[#f5f5f5] text-[#a3a3a3]' : 'border-[#e5e5e5] text-[#1c3873] hover:bg-[#f4f9ff]'}`}
      ><ShoppingCart aria-hidden className="h-[18px] w-[18px]" /></button>}
      <button type="button" onClick={() => setOpen(!open)} aria-expanded={open} aria-controls={contentId} aria-label={`${open ? 'Collapse' : 'Expand'}: ${course.title}`} className="flex h-11 w-11 shrink-0 items-center justify-center rounded-full text-[#1c3873] hover:bg-[#f4f9ff] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#2563eb]"><ChevronDown aria-hidden className={`h-5 w-5 transition-transform ${open ? 'rotate-180' : ''}`} /></button>
    </div>
    {open && <div id={contentId} className="grid gap-5 border-t border-[#f0eee7] p-5 sm:p-6">
      {(course.description || course.shortDescription) && <p className="whitespace-pre-line break-words text-sm leading-6 text-slate-700">{course.description || course.shortDescription}</p>}
      <CourseContentCounts course={course} />
      <p className="text-sm leading-6 text-slate-600">{prerequisites.length ? <>{t('prerequisite')}: {prerequisites.map(item => item.title).join(', ')}</> : course.prerequisiteTitles?.length ? <>{t('prerequisite')}: {course.prerequisiteTitles.join(', ')}</> : t('noPrerequisite')}</p>
      <div>
        <h4 className="font-semibold text-[#1c3873]">{m('curriculum')}</h4>
        {course.sections?.length ? <ol className="mt-3 flex list-none flex-col gap-3 p-0">
          {course.sections.map((section, index) => <li key={section.id ?? index} className="flex items-baseline gap-3 text-sm">
            <span className="tabular-nums text-[#737373]">{String(index + 1).padStart(2, '0')}</span>
            <span className="break-words font-medium text-[#1c3873]">{section.title}</span>
          </li>)}
        </ol> : <p className="mt-3 text-sm text-slate-600">{t('noCurriculumYet')}</p>}
      </div>
      {mode === 'program' ? children : isSelfPaced ? <div className="flex flex-wrap items-center gap-3">
        {selfPacedCourse?.slug && <Link href={`/courses/${selfPacedCourse.slug}`} className="inline-flex min-h-11 items-center rounded-lg bg-[#1c3873] px-4 py-2 text-sm font-semibold text-white">{m('offeringDetails')}</Link>}
        {!completed && selfPacedCourse?.courseId && <button type="button" onClick={handleRowCart} disabled={!selfPacedCourse.enrollable && !courseInCart} aria-pressed={courseInCart} aria-label={`${rowCartLabel}: ${course.title}`} title={rowCartLabel} className={`inline-flex h-11 w-11 shrink-0 items-center justify-center rounded-full border transition-colors disabled:cursor-not-allowed focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#2563eb] ${courseInCart ? 'border-[#2563eb] bg-[#2563eb] text-white' : !selfPacedCourse.enrollable ? 'border-[#e5e5e5] bg-[#f5f5f5] text-[#a3a3a3]' : 'border-slate-300 text-[#1c3873] hover:bg-[#f4f9ff]'}`}><ShoppingCart aria-hidden className="h-[18px] w-[18px]" /></button>}
        {!selfPacedCourse && <p className="text-sm text-slate-600">{m('notOpen')}</p>}
      </div> : <div>
        <h4 className="font-semibold text-[#1c3873]">{m('availableOfferings')}</h4>
        {offerings.length === 0 ? <p className="mt-3 text-sm text-slate-600">{m('noOfferings')}</p> : (
          <ul className="mt-3 grid grid-cols-1 gap-x-3 gap-y-5 min-[360px]:grid-cols-2 sm:gap-x-6 xl:grid-cols-[repeat(auto-fit,minmax(280px,1fr))]">
            {offerings.map(offering => {
              const times = scheduleLines(offering)
              const offeringInCart = cart.items.some(item => item.itemType === 'COURSE' && item.id === offering.courseId)
              return <li key={offering.courseId} className="flex min-w-0 flex-col items-start border-t border-slate-200 pt-4">
                {offering.semesterName && <p className="text-sm font-semibold text-[#1c3873]">{offering.semesterName}</p>}
                {!!offering.instructorNames?.length && <p className="mt-1 text-sm text-slate-600">{offering.instructorNames.join(', ')}</p>}
                <div className="mt-2 mb-3 text-sm leading-6 text-slate-600">
                  {offering.studyMode === 'SELF_PACED' ? <p>{m('selfPaced')}</p> : times.length ? <>
                    {times.map(({ days, range }) => <p key={range} className="flex flex-wrap items-baseline gap-x-1">
                      <span className="whitespace-nowrap">{days} ·</span>
                      <span className="whitespace-nowrap">{range}</span>
                    </p>)}
                  </> : <p>{m('schedulePending')}</p>}
                </div>
                <div className="mt-auto flex flex-wrap items-center gap-2">
                  {offering.slug && <Link href={`/courses/${offering.slug}`} aria-label={`${m('offeringDetails')}: ${offering.title ?? course.title}`} className="inline-flex min-h-11 items-center rounded-lg bg-[#1c3873] px-4 py-2 text-sm font-semibold text-white">{m('offeringDetails')}</Link>}
                  {!completed && offering.courseId && (offering.enrollable || offeringInCart) && <button type="button" aria-pressed={offeringInCart} aria-label={`${offeringInCart ? t('removeFromCart') : t('addToCart')}: ${offering.title ?? course.title}`} title={offeringInCart ? t('removeFromCart') : t('addToCart')} onClick={() => toggleOffering(offering)} className={`inline-flex h-11 w-11 items-center justify-center rounded-full border text-[#1c3873] transition-colors focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#2563eb] ${offeringInCart ? 'border-[#2563eb] bg-[#2563eb] text-white' : 'border-slate-300 hover:bg-[#f4f9ff]'}`}><ShoppingCart aria-hidden className="h-[18px] w-[18px]" /></button>}
                  {!offering.enrollable && <span className="text-sm text-slate-500">{m('notOpen')}</span>}
                </div>
              </li>
            })}
          </ul>
        )}
      </div>}
    </div>}
  </section>
}
