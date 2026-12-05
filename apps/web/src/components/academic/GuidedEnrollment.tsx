'use client'

import { useState } from 'react'
import Link from 'next/link'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useLocale, useTranslations } from 'next-intl'
import { useEnrollmentCatalogue } from '@/services/enrollment-selection.service'
import { usePublicSemesters, useSemesterEnrollments } from '@/services/semester-enrollment.service'
import { guidedEnrollmentService, type GuidedPlan, type GuidedOffering } from '@/services/guided-enrollment.service'

const field = 'h-10 w-full min-w-0 rounded-md border border-[#d4d4d4] bg-white px-3 text-base text-[#1c3873] outline-none focus:border-[#1c3873] focus:ring-2 focus:ring-[#1c3873]/15'
const button = 'btn-blue-gradient inline-flex min-h-12 items-center justify-center rounded-md px-5 py-3 text-sm font-semibold text-white transition-opacity hover:opacity-90 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#1c3873] disabled:cursor-not-allowed disabled:opacity-50'

export function GuidedEnrollment({ initialSemesterId, initialProgramId }: { initialSemesterId?: string; initialProgramId?: string }) {
  const t = useTranslations('purchase')
  const locale = useLocale()
  const client = useQueryClient()
  const catalogue = useEnrollmentCatalogue()
  const passes = useSemesterEnrollments()
  const semesters = usePublicSemesters()
  const [chosenProgram, setProgramId] = useState(initialProgramId)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [reviewedPlan, setReviewedPlan] = useState<GuidedPlan>()
  const allSemesters = semesters.data ?? []
  const owned = passes.data ?? []
  const semesterId = initialSemesterId || owned.find(pass => pass.active && pass.canChangeSelections)?.semester.semesterId || allSemesters.find(s => s.registrationOpen)?.semesterId || ''
  const semester = allSemesters.find(s => s.semesterId === semesterId) ?? owned.find(p => p.semester.semesterId === semesterId)?.semester
  const pass = owned.find(item => item.active && item.semester.semesterId === semesterId)
  const programId = chosenProgram ?? pass?.preferredProgramId ?? ''
  const plan = useQuery({ queryKey: ['student', 'guided-plan', semesterId, programId], queryFn: () => guidedEnrollmentService.preview({ semesterId, programId }), enabled: !!pass && pass.canChangeSelections && !!programId, staleTime: 0, retry: false })
  const data = reviewedPlan?.semesterId === semesterId && reviewedPlan.programId === programId ? reviewedPlan : plan.data
  function offeringLabel(offering: GuidedOffering) {
    const days = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY']
    const label = offering.weeklyTimetable?.map(slot => {
      const index = days.indexOf(slot.dayOfWeek)
      const day = index < 0 ? slot.dayOfWeek : new Intl.DateTimeFormat(locale, { weekday: 'short', timeZone: 'UTC' }).format(new Date(Date.UTC(2026, 0, 5 + index)))
      return `${day} ${slot.startsAt}–${slot.endsAt}`
    }).join(', ')
    return label || t('selfPacedOffering')
  }
  async function chooseOffering(templateId: string, courseId: string) {
    if (!data || busy) return
    setBusy(true); setError(''); setNotice('')
    try {
      const selectedCourseIds = data.courses.map(course => course.courseTemplateId === templateId ? courseId : course.courseId)
      setReviewedPlan(await guidedEnrollmentService.preview({ semesterId, programId, selectedCourseIds }))
    } catch (cause) { setError(cause instanceof Error ? cause.message : t('enrollmentFailed')) }
    finally { setBusy(false) }
  }
  async function enroll() {
    if (busy || !data?.courses.length || plan.isFetching) return
    setBusy(true); setError(''); setNotice('')
    try {
      const selectedCourseIds = data.courses.map(c => c.courseId)
      await guidedEnrollmentService.confirm({ semesterId, programId, expectedCourseIds: selectedCourseIds, selectedCourseIds })
      setReviewedPlan(undefined)
      setNotice(t('classesConfirmed'))
      await Promise.all([client.invalidateQueries({ queryKey: ['student'] }), client.invalidateQueries({ queryKey: ['courses'] })])
    } catch (cause) { setError(cause instanceof Error ? cause.message : t('enrollmentFailed')); await plan.refetch() }
    finally { setBusy(false) }
  }
  if (catalogue.isPending || passes.isPending || semesters.isPending) return <p role="status">{t('loading')}</p>
  if (catalogue.isError || passes.isError || semesters.isError) return <div role="alert" className="grid gap-3 text-sm text-red-800"><p>{t('loadFailed')}</p><button type="button" className={button} onClick={() => { void catalogue.refetch(); void passes.refetch(); void semesters.refetch() }}>{t('retry')}</button></div>

  return <div className="grid gap-5">
    {pass ? <header className="border-b border-[#d4d4d4] pb-5">
      <h2 className="font-heading text-xl text-[#1c3873]">{t('enrolledInSemester', { semester: pass.semester.name ?? '' })}</h2>
      {!pass.canChangeSelections && <p role="alert" className="mt-2 text-sm text-red-800">{t('registrationClosed')}</p>}
    </header> : <section className="grid justify-items-start gap-3">
      <h2 className="font-heading text-xl text-[#1c3873]">{t('enrollNextSemester')}</h2>
      {semester ? <><p className="text-sm text-[#5e5f5c]">{semester.name}</p><p className="font-semibold text-[#1c3873]">{semester.enrollmentPriceBdt?.toLocaleString(locale)} BDT</p>{semester.registrationOpen ? <Link className={button} href={`/checkout?semesterId=${encodeURIComponent(semesterId)}${programId ? `&programId=${encodeURIComponent(programId)}` : ''}`}>{t('enrollNextSemester')}</Link> : <p className="text-sm text-[#5e5f5c]">{t('registrationClosed')}</p>}</> : <p role="status" className="text-sm text-[#5e5f5c]">{t('noSemester')}</p>}
    </section>}
    {pass && pass.canChangeSelections && <label className="grid w-full max-w-sm gap-2 text-sm font-medium text-[#1c3873]">{t('chooseProgram')}<select className={field} value={programId} disabled={busy} onChange={e => { setProgramId(e.target.value); setReviewedPlan(undefined); setNotice(''); setError('') }}><option value="">{t('selectProgram')}</option>{catalogue.data?.programs.map(program => <option key={program.id} value={program.id}>{program.title}</option>)}</select></label>}
    {error && <p role="alert" className="rounded-md bg-red-50 p-4 text-sm text-red-800">{error}</p>}{notice && <p role="status" className="rounded-md bg-green-50 p-4 text-sm text-green-900">{notice}</p>}
    {plan.isFetching && <p role="status" className="text-sm text-[#5e5f5c]">{t('loading')}</p>}{plan.isError && <div role="alert" className="text-sm text-red-800"><p>{plan.error.message}</p><button type="button" className="min-h-11 underline" onClick={() => plan.refetch()}>{t('retry')}</button></div>}
    {pass && data && <section className="grid gap-3">
      <h3 className="font-heading text-xl text-[#1c3873]">{t('signUpClasses')}</h3>
      {data.courses.length ? <><ol className="divide-y divide-[#e5e7eb] rounded-lg bg-white px-4">{data.courses.map(course => <li key={course.courseTemplateId} className="grid grid-cols-[minmax(0,1fr)_auto] items-center gap-x-4 gap-y-1 py-3 sm:grid-cols-[minmax(0,1fr)_auto_auto]">
        <Link className="py-1 text-sm font-semibold text-[#1c3873] underline-offset-4 hover:underline" href={`/courses/${course.slug}`}>{course.title}</Link>
        <div className="col-start-1 row-start-2 min-w-0 sm:col-start-2 sm:row-start-1">{course.offerings?.length > 1 ? <select aria-label={t('classTimeFor', { title: course.title })} className="h-9 w-auto max-w-full rounded border border-[#d4d4d4] bg-white px-2 text-xs text-[#1c3873] outline-none focus:border-[#1c3873] focus:ring-2 focus:ring-[#1c3873]/15" value={course.courseId} disabled={busy || plan.isFetching} onChange={event => void chooseOffering(course.courseTemplateId, event.target.value)}>{course.offerings.map(offering => <option key={offering.courseId} value={offering.courseId}>{offeringLabel(offering)}</option>)}</select> : !!course.weeklyTimetable?.length && <span className="text-xs text-[#5e5f5c]">{offeringLabel(course)}</span>}</div>
        <p className="col-start-2 row-start-1 text-xs text-[#5e5f5c] sm:col-start-3">{t('credits', { credits: course.credits })}</p>
      </li>)}</ol><button type="button" disabled={busy || plan.isFetching} className={`${button} justify-self-start`} onClick={() => void enroll()}>{busy ? t('processing') : t('signUpClasses')}</button></> : <div className="grid justify-items-start gap-2 text-sm"><p className="text-[#5e5f5c]">{pass.selectedCount ? t('classesConfirmed') : t('noClassesAvailable')}</p>{!!pass.selectedCount && <Link className="min-h-11 py-2 font-medium text-[#1c3873] underline" href="/student/courses">{t('viewMyClasses')}</Link>}</div>}
    </section>}
  </div>
}
