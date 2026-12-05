'use client'

import { checkoutProviders } from '@/config/features'

import { useRef, useState } from 'react'
import Link from 'next/link'
import { useRouter } from 'next/navigation'
import { useLocale, useTranslations } from 'next-intl'
import { useQueryClient } from '@tanstack/react-query'
import { Check, ChevronRight } from 'lucide-react'
import { EnrollmentCoverageNote } from './EnrollmentCoverageNote'
import { LegalAgreement } from '@/components/auth/LegalAgreement'
import { usePublicSemesters, useSemesterEnrollments } from '@/services/semester-enrollment.service'
import { enrollmentSelectionService, useEnrollmentCatalogue, useEnrollmentSelection, type EnrollmentCourse, type EnrollmentOffering } from '@/services/enrollment-selection.service'
import { useCartStore } from '@/store/cart.store'
import { paymentService } from '@/services/payment.service'

const field = 'h-9 w-full min-w-0 rounded-md border border-slate-300 bg-white px-2 text-sm text-[#1c3873]'
const button = 'inline-flex min-h-11 items-center justify-center gap-2 rounded-lg border border-slate-300 px-4 py-2 text-sm font-semibold text-[#1c3873] disabled:cursor-not-allowed disabled:opacity-50'

export function EnrollmentCoursePicker({ semesterMode, initialSemesterId, initialProgramId }: { semesterMode: boolean; initialSemesterId?: string; initialProgramId?: string }) {
  const t = useTranslations('enrollmentSelection')
  const tp = useTranslations('purchase')
  const te = useTranslations('enrollment')
  const locale = useLocale()
  const router = useRouter()
  const client = useQueryClient()
  const catalogue = useEnrollmentCatalogue()
  const semesters = usePublicSemesters()
  const passes = useSemesterEnrollments()
  const [programId, setProgramId] = useState(initialProgramId ?? '')
  const [semesterLabel, setSemesterLabel] = useState('*')
  const [selected, setSelected] = useState<string[]>()
  const [search, setSearch] = useState('')
  const [category, setCategory] = useState('')
  const [includeIneligible, setIncludeIneligible] = useState(false)
  const [mode, setMode] = useState('')
  const [agreed, setAgreed] = useState(false)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const inFlight = useRef(false)
  const pending = useRef<{ fingerprint: string; orderId: string } | null>(null)
  const openSemesters = semesters.data?.filter(item => item.registrationOpen) ?? []
  const ownedPass = passes.data?.find(pass => pass.active && pass.canChangeSelections && (!initialSemesterId || pass.semester.semesterId === initialSemesterId))
  const academicSemester = ownedPass?.semester ?? openSemesters.find(item => item.semesterId === initialSemesterId) ?? openSemesters[0]
  const selectedProgram = catalogue.data?.programs.find(program => program.id === programId)
  const labels = selectedProgram?.semesters ?? []
  const group = labels.includes(semesterLabel) ? semesterLabel : semesterMode ? labels[0] ?? '' : '*'
  const semesterId = semesterMode ? academicSemester?.semesterId : undefined
  const request = { ...(semesterMode && programId ? { programId, semesterLabel: group } : {}), semesterId, courseTemplateIds: selected }
  const ready = !catalogue.isLoading && !passes.isLoading && !semesters.isLoading && !catalogue.isError && !passes.isError && !semesters.isError && (!semesterMode || !!programId && !!semesterId)
  const preview = useEnrollmentSelection(request, ready)
  const chosen = preview.data?.courseTemplateIds ?? selected ?? []
  const proposals = new Map(preview.data?.offerings.map(offering => [offering.courseTemplateId, offering]))
  const scope = (catalogue.data?.courses ?? []).filter(course => !programId || course.memberships.some(membership => membership.programId === programId && (group === '*' || membership.semester === group)))
  const shown = scope.filter(course => (!search || course.title.toLocaleLowerCase().includes(search.toLocaleLowerCase())) && (!category || course.categories.includes(category)) && (!mode || course.studyMode === mode) && (includeIneligible || !availability(course) || chosen.includes(course.courseTemplateId)))
  const categoryOptions = [...new Set(scope.flatMap(course => course.categories))].sort()
  const selectionErrors = preview.data?.errors.filter(code => code !== 'EMPTY_SELECTION') ?? []
  const disabled = !ready || preview.isFetching || preview.isError || !preview.data || !!preview.data.errors.length || busy || !chosen.length && !preview.data.ownsSemester
  const paying = !preview.data?.ownsSemester
  const total = semesterMode ? academicSemester?.enrollmentPriceBdt ?? 0 : preview.data?.offerings.reduce((sum, item) => sum + item.priceBdt, 0) ?? 0

  function toggle(id: string) {
    if (preview.isFetching || busy) return
    setSelected(chosen.includes(id) ? chosen.filter(item => item !== id) : [...chosen, id])
    setError(''); setNotice(''); pending.current = null
  }
  function options(course: EnrollmentCourse) {
    return course.offerings.filter(offering => !semesterId || course.studyMode === 'SELF_PACED' || offering.semesterId === semesterId)
  }
  function availability(course: EnrollmentCourse) {
    const offerings = options(course)
    if (!offerings.length) return 'NOT_RUNNING'
    if (preview.data?.availableCourseTemplateIds.includes(course.courseTemplateId)) return ''
    if (!preview.data && offerings.some(offering => offering.available)) return ''
    return offerings[0]?.unavailableReason ?? 'NOT_OPEN'
  }
  async function confirm(provider: 'BKASH' | 'SSLCOMMERZ') {
    if (inFlight.current || disabled) return
    if (paying && !semesterMode) {
      for (const offering of preview.data?.offerings ?? []) {
        useCartStore.getState().addItem({ itemType: 'COURSE', id: offering.courseId, title: offering.title, slug: offering.slug, priceBdt: offering.priceBdt, courseTemplateId: offering.courseTemplateId })
      }
      router.push('/checkout')
      return
    }
    inFlight.current = true; setBusy(true); setError(''); setNotice('')
    let leaving = false
    try {
      const data = { ...request, courseTemplateIds: chosen, expectedCourseIds: preview.data?.offerings.map(offering => offering.courseId) }
      const fingerprint = JSON.stringify(data)
      let orderId = pending.current?.fingerprint === fingerprint ? pending.current.orderId : undefined
      if (!orderId) {
        const order = await enrollmentSelectionService.confirm(data)
        if (order.nextAction === 'ENROLLED') {
          setNotice(t('saved')); setSelected(undefined)
          await Promise.all([client.invalidateQueries({ queryKey: ['student'] }), client.invalidateQueries({ queryKey: ['courses'] })])
          return
        }
        if (!order.orderId) throw new Error(te('saveError'))
        orderId = order.orderId
        pending.current = { fingerprint, orderId }
        if (order.status === 'PAID') { router.push(`/payment/result?orderId=${encodeURIComponent(orderId)}`); leaving = true; return }
      }
      const initiation = await paymentService.initiatePayment(orderId, { provider })
      const target = initiation.redirectUrl || initiation.paymentUrl
      if (!target) throw new Error(te('saveError'))
      const url = new URL(target, window.location.origin)
      if (url.protocol !== 'https:' && !(url.protocol === 'http:' && url.origin === window.location.origin)) throw new Error(te('saveError'))
      window.location.assign(url.toString()); leaving = true
    } catch (cause) {
      setError(cause instanceof Error ? cause.message : te('saveError'))
      await client.invalidateQueries({ queryKey: ['student', 'enrollment-catalogue'] })
      await preview.refetch()
    } finally { if (!leaving) { inFlight.current = false; setBusy(false) } }
  }

  return <div className="grid min-w-0 gap-5">
    {catalogue.isLoading || semesters.isLoading || passes.isLoading ? <p role="status">{te('loading')}</p> : catalogue.isError || semesters.isError || passes.isError ? <p role="alert" className="text-sm text-red-700">{te('loadError')} <button type="button" onClick={() => { catalogue.refetch(); semesters.refetch(); passes.refetch() }} className="underline">{te('retry')}</button></p> : <>
      {semesterMode && !academicSemester && <p role="status" className="text-sm text-slate-600">{te('noneOpen')}</p>}
      {(!semesterMode || !!programId) && <>
        <div className="grid gap-3 sm:grid-cols-2 lg:grid-cols-5">
          <label className="grid gap-1.5 text-sm">{t('search')}<input type="search" value={search} onChange={event => setSearch(event.target.value)} className={field} /></label>
          <label className="grid gap-1.5 text-sm">{t('category')}<select value={category} onChange={event => setCategory(event.target.value)} className={field}><option value="">{t('all')}</option>{categoryOptions.map(item => <option key={item}>{item}</option>)}</select></label>
          <label className="grid gap-1.5 text-sm">{t('program')}<select value={programId} disabled={busy} onChange={event => { setProgramId(event.target.value); setSemesterLabel('*') }} className={field}><option value="">{t('allPrograms')}</option>{catalogue.data?.programs.map(program => <option key={program.id} value={program.id}>{program.title}</option>)}</select></label>
          {programId && <label className="grid gap-1.5 text-sm">{t('curriculumSemester')}<select value={group} disabled={busy} onChange={event => setSemesterLabel(event.target.value)} className={field}><option value="*">{t('allSemesters')}</option>{labels.map(label => <option key={label} value={label}>{label || t('ungrouped')}</option>)}</select></label>}
          <label className="grid gap-1.5 text-sm">{t('mode')}<select value={mode} onChange={event => setMode(event.target.value)} className={field}><option value="">{t('all')}</option><option value="COHORT_BASED">{t('batch')}</option><option value="SELF_PACED">{te('selfPaced')}</option></select></label>
        </div>
        <label className="flex w-fit items-center gap-2 text-sm text-[#1c3873]"><input type="checkbox" role="switch" checked={includeIneligible} onChange={event => setIncludeIneligible(event.target.checked)} className="h-4 w-4 accent-[#1c3873]" />{t('includeIneligible')}</label>
        <div className="flex flex-wrap items-center justify-between gap-3">
          <p className="text-sm font-medium text-[#1c3873]">{t('selectionSummary', { count: chosen.length, credits: preview.data?.selectedCredits ?? 0 })}</p>
          <div className="flex flex-wrap gap-3"><button type="button" disabled={!ready || preview.isFetching || busy} onClick={() => { setSelected(shown.filter(course => !availability(course)).map(course => course.courseTemplateId)); setError(''); setNotice(''); pending.current = null }} className="min-h-11 text-sm font-semibold text-[#1c3873] disabled:opacity-50">{t('selectAvailable')}</button><button type="button" disabled={busy || preview.isFetching} onClick={() => setSelected([])} className="min-h-11 text-sm text-slate-600 disabled:opacity-50">{t('deselectAll')}</button></div>
        </div>
        {preview.isFetching && <p role="status" className="text-sm text-slate-600">{t('checking')}</p>}
        {preview.isError && <p role="alert" className="text-sm text-red-700">{preview.error.message}</p>}
        {!!selectionErrors.length && <div role="alert" className="grid gap-2 rounded-lg border border-amber-300 bg-amber-50 p-4 text-sm text-amber-950">{selectionErrors.map(code => <p key={code}>{t(`errors.${code}`)}</p>)}</div>}
        {!shown.length ? <p className="py-6 text-sm text-slate-600">{t('noCourses')}</p> : <ul className="divide-y divide-slate-200 rounded-xl bg-white px-4 sm:px-6">{shown.map(course => {
          const reason = availability(course)
          const checked = chosen.includes(course.courseTemplateId)
          const assigned = proposals.get(course.courseTemplateId)
          return <li key={course.courseTemplateId} className="grid gap-2 py-3 sm:grid-cols-[1fr_auto]">
            <div className="min-w-0"><label className="flex items-start gap-3"><input type="checkbox" checked={checked} disabled={busy || preview.isFetching || !ready || !!reason && !checked} onChange={() => toggle(course.courseTemplateId)} className="mt-1 h-5 w-5 shrink-0 accent-[#1c3873]" /><span className="min-w-0"><span className="block break-words text-sm font-semibold text-[#1c3873]">{course.title}</span><span className="mt-1 block text-sm text-slate-600">{t('courseCredits', { count: course.credits })} · {course.studyMode === 'SELF_PACED' ? te('selfPaced') : t('batch')}</span></span></label>
              {!semesterMode && <div className="pl-8"><EnrollmentCoverageNote coverage={preview.data?.coverageByCourseTemplateId?.[course.courseTemplateId] ?? assigned?.coverage ?? options(course).find(offering => offering.available)?.coverage ?? options(course)[0]?.coverage} price={assigned?.priceBdt ?? options(course)[0]?.priceBdt} /></div>}
              {reason && !(reason === 'PREREQUISITE' && course.missingPrerequisites?.length) && <p className="mt-2 pl-8 text-sm text-slate-600">{t(`unavailable.${reason}`)}</p>}
              {!!course.missingPrerequisites?.length && reason && <p className="mt-1 pl-8 text-xs text-amber-900">{t('unmetPrerequisites', { courses: course.missingPrerequisites.map(item => item.title).join(', ') })}</p>}
              {assigned && <OfferingInfo offering={assigned} locale={locale} />}
              {!assigned && !reason && checked && <p className="mt-2 pl-8 text-sm text-slate-600">{t('batchPending')}</p>}
            </div>
            <div className="flex items-start gap-2 pl-8 sm:pl-0">{assigned?.slug && <Link href={`/courses/${assigned.slug}`} className={button}>{te('details')}<ChevronRight className="h-4 w-4" /></Link>}{checked && !preview.data?.errors.length && <span className="flex h-11 items-center text-[#2563eb]" aria-label={te('selected')}><Check className="h-5 w-5" /></span>}</div>
          </li>
        })}</ul>}
        {ready && <section className="grid gap-4 border-t border-slate-200 pt-5">
          {preview.data?.creditLimit != null && <p className="text-sm text-slate-600">{t('creditUsage', { used: preview.data.usedCredits + preview.data.selectedCredits, limit: preview.data.creditLimit })}</p>}
          {paying && semesterMode && <><p className="text-xl font-semibold text-[#1c3873]">{total.toLocaleString(locale)} BDT</p><LegalAgreement checked={agreed} onChange={setAgreed} disabled={busy} /></>}
          {error && <p role="alert" className="break-words text-sm text-red-700">{error}</p>}{notice && <p role="status" className="text-sm text-green-800">{notice}</p>}
          <div className="flex flex-wrap gap-3">{(paying && total > 0 && semesterMode ? checkoutProviders : ['SSLCOMMERZ'] as const).map(provider => <button key={provider} type="button" disabled={disabled || semesterMode && paying && !agreed} onClick={() => confirm(provider)} className={`${button} bg-[#1c3873] text-white hover:bg-[#244780]`}>{busy ? te('processing') : paying && !semesterMode ? tp('reviewCheckout') : !paying ? t('saveSelection') : total === 0 ? t('enrollSelected') : te('pay', { provider: provider === 'BKASH' ? 'bKash' : 'SSLCommerz' })}</button>)}</div>
        </section>}
      </>}
    </>}
  </div>
}

function OfferingInfo({ offering, locale }: { offering: EnrollmentOffering; locale: string }) {
  const days = useTranslations('enrollmentSelection.days')
  const format = (value: string) => new Intl.DateTimeFormat(locale, { hour: 'numeric', minute: '2-digit', timeZone: 'UTC' }).format(new Date(`2000-01-01T${value.length === 5 ? `${value}:00` : value}Z`))
  return <div className="mt-2 grid gap-1 pl-8 text-sm text-slate-600">
    {offering.semesterName && <p>{offering.semesterName}</p>}
    {!!offering.instructorNames.length && <p>{offering.instructorNames.join(', ')}</p>}
    {offering.weeklyTimetable?.map((slot, index) => <p key={index} className="flex flex-wrap gap-x-1"><span>{days(slot.dayOfWeek)} ·</span><span className="whitespace-nowrap">{format(slot.startsAt)}–{format(slot.endsAt)}</span></p>)}
    {!offering.weeklyTimetable?.length && offering.classTimes?.slice(0, 4).map(slot => <p key={slot.startsAt}>{new Intl.DateTimeFormat(locale, { weekday: 'short', month: 'short', day: 'numeric', hour: 'numeric', minute: '2-digit', timeZone: offering.timezone || 'Asia/Dhaka' }).format(new Date(slot.startsAt))}–{new Intl.DateTimeFormat(locale, { hour: 'numeric', minute: '2-digit', timeZone: offering.timezone || 'Asia/Dhaka' }).format(new Date(slot.endsAt))}</p>)}
  </div>
}
