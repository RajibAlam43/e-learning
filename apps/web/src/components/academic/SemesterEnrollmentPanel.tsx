'use client'

import { useState } from 'react'
import Link from 'next/link'
import { useLocale, useTranslations } from 'next-intl'
import { useChangeSemesterCourse, usePublicSemesters, useSemesterCourses, useSemesterEnrollments, type SemesterEnrollment } from '@/services/semester-enrollment.service'

const button = 'inline-flex min-h-11 items-center justify-center rounded-lg border border-slate-300 px-4 py-2 text-sm font-semibold text-[#1c3873] hover:bg-slate-50 disabled:cursor-not-allowed disabled:opacity-50'

export function SemesterEnrollmentPanel({ initialSemesterId = '', userId }: { initialSemesterId?: string; userId?: string }) {
  const t = useTranslations('enrollment')
  const mine = useSemesterEnrollments(userId)
  const available = usePublicSemesters()
  const [chosenId, setChosenId] = useState(initialSemesterId)
  const purchasable = available.data?.filter(item => !mine.data?.some(owned => owned.active && owned.semester.semesterId === item.semesterId))
  const pass = mine.data?.find(item => item.semester.semesterId === chosenId) ?? mine.data?.find(item => item.active) ?? mine.data?.[0]

  return <div className="grid min-w-0 gap-6">
    {mine.isLoading ? <p role="status">{t('loading')}</p> : mine.isError ? <p role="alert" className="text-sm text-red-700">{t('loadError')} <button className="underline" onClick={() => mine.refetch()}>{t('retry')}</button></p> : mine.data?.length ? <>
      <label className="grid w-full gap-2 text-sm font-medium sm:max-w-sm">{t('mySemesters')}
        <select value={pass?.semester.semesterId} onChange={event => setChosenId(event.target.value)} className="h-11 min-w-0 rounded-lg border border-slate-300 bg-white px-3">
          {mine.data.map(item => <option key={item.enrollmentId} value={item.semester.semesterId}>{item.semester.name}{!item.active ? ` · ${item.status}` : ''}</option>)}
        </select>
      </label>
      {pass && <SemesterCourseSelection key={pass.enrollmentId} pass={pass} userId={userId} />}
    </> : <p className="text-sm text-slate-600">{t('noEnrollment')}</p>}
    {!userId && <section className="grid min-w-0 gap-4 border-t border-slate-200 pt-6">
      {(available.isLoading || available.isError || !!purchasable?.length || !available.data?.length) && <h2 className="font-heading text-xl text-[#1c3873]">{t('availableSemesters')}</h2>}
      {available.isLoading ? <p role="status">{t('loading')}</p> : available.isError ? <p role="alert" className="text-sm text-red-700">{t('loadError')} <button className="underline" onClick={() => available.refetch()}>{t('retry')}</button></p> : !available.data?.length ? <p className="text-sm text-slate-600">{t('noneOpen')}</p> : <ul className="grid gap-4 sm:grid-cols-2">
        {purchasable?.map(semester => <li key={semester.semesterId} className="grid content-start gap-3 rounded-xl bg-white p-5">
          <h3 className="font-semibold text-[#1c3873]">{semester.name}</h3>
          <p className="text-sm text-slate-600">{t('allowance', { count: semester.creditLimit ?? 18 })}</p>
          <p className="font-semibold">{semester.enrollmentPriceBdt?.toLocaleString()} BDT</p>
          <Link href={`/semesters/${semester.semesterId}`} className={`${button} justify-self-start`}>{t('semesterDetails')}</Link>
        </li>)}
      </ul>}
      <div><p className="mb-3 text-sm text-slate-600">{t('individualIntro')}</p><Link href="/courses" className={button}>{t('browseCourses')}</Link></div>
    </section>}
  </div>
}

function SemesterCourseSelection({ pass, userId }: { pass: SemesterEnrollment; userId?: string }) {
  const t = useTranslations('enrollment')
  const locale = useLocale()
  const courses = useSemesterCourses(pass.semester.semesterId, userId)
  const change = useChangeSemesterCourse(userId)
  const [reason, setReason] = useState('')
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const active = pass.registrations.filter(item => item.status === 'ACTIVE')
  const canChange = pass.active && (pass.canChangeSelections || !!userId)

  async function select(courseId: string, registrationId?: string) {
    setError(''); setNotice('')
    if (userId && !reason.trim()) { setError(t('reasonRequired')); return }
    try {
      await change.mutateAsync({ semesterId: pass.semester.semesterId!, courseId, registrationId, reason: userId ? reason.trim() : undefined })
      setNotice(registrationId ? t('removed') : t('registered'))
    } catch (cause) { setError(cause instanceof Error ? cause.message : t('saveError')) }
  }

  function schedule(startsAt: string, endsAt?: string, zone = 'Asia/Dhaka') {
    const options: Intl.DateTimeFormatOptions = { weekday: 'short', hour: 'numeric', minute: '2-digit', timeZone: zone }
    return new Intl.DateTimeFormat(locale, options).format(new Date(startsAt)) + (endsAt ? `–${new Intl.DateTimeFormat(locale, { hour: 'numeric', minute: '2-digit', timeZone: zone }).format(new Date(endsAt))}` : '')
  }

  return <section className="grid min-w-0 gap-4">
    <header className="grid gap-2"><h2 className="font-heading text-xl text-[#1c3873]">{pass.semester.name}</h2>
      <p className="text-sm font-medium text-slate-700">{t('selectedCount', { selected: pass.selectedCredits, limit: pass.creditLimit })} · {t('remaining', { count: pass.remainingCredits })}</p>
      <p className="max-w-prose text-sm text-slate-600">{t('accessNote')}</p>
      {!pass.active && <p className="text-sm text-red-700">{t('inactive')}</p>}
      {pass.active && !pass.canChangeSelections && <p className="text-sm text-slate-600">{t('closed')}</p>}
    </header>
    {userId && <label className="grid gap-2 text-sm font-medium">{t('adminReason')}<textarea value={reason} maxLength={2000} onChange={event => setReason(event.target.value)} className="min-h-20 w-full rounded-lg border border-slate-300 bg-white p-3" /></label>}
    {error && <p role="alert" className="break-words text-sm text-red-700">{error}</p>}
    {notice && <p role="status" className="text-sm text-green-800">{notice}</p>}
    {active.length > 0 && <section className="rounded-xl bg-white p-5"><h3 className="font-semibold text-[#1c3873]">{t('selectedCourses')}</h3>
      <ul className="mt-3 divide-y divide-slate-200">{active.map(item => <li key={item.registrationId} className="flex flex-wrap items-center justify-between gap-3 py-3">
        <div className="min-w-0"><p className="break-words text-sm font-medium">{item.title}</p><p className="mt-1 text-xs text-slate-600">{item.credits} {t('credits')}</p>{item.accessExpiresAt && <p className="mt-1 text-xs text-slate-600">{t('accessUntil', { date: new Intl.DateTimeFormat(locale, { dateStyle: 'medium', timeZone: 'Asia/Dhaka' }).format(new Date(item.accessExpiresAt)) })}</p>}</div>
        <button className={button} disabled={!canChange || change.isPending} onClick={() => select(item.courseId, item.registrationId)}>{t('remove')}</button>
      </li>)}</ul>
    </section>}
    <h3 className="font-heading text-xl text-[#1c3873]">{t('chooseCourses')}</h3>
    {courses.isLoading ? <p role="status">{t('loading')}</p> : courses.isError ? <p role="alert" className="text-sm text-red-700">{t('loadError')} <button className="underline" onClick={() => courses.refetch()}>{t('retry')}</button></p> : !courses.data?.length ? <p className="text-sm text-slate-600">{t('noCourses')}</p> : <ul className="grid gap-4 md:grid-cols-2">
      {courses.data.map(course => {
        const replacing = active.some(item => item.courseTemplateId === course.courseTemplateId && item.courseId !== course.courseId)
        const times = [...new Set(course.classTimes.map(time => schedule(time.startsAt, time.endsAt, course.timezone)))]
        return <li key={course.courseId} className="flex min-w-0 flex-col gap-3 rounded-xl bg-white p-5">
          <h4 className="break-words font-semibold text-[#1c3873]">{course.title}</h4>
          <p className="text-sm text-slate-600">{course.credits} {t('credits')}{course.studyMode === 'SELF_PACED' ? ` · ${t('selfPaced')}` : ''}</p>
          {course.instructorNames.length > 0 && <p className="text-sm text-slate-600">{course.instructorNames.join(', ')}</p>}
          {course.studyMode !== 'SELF_PACED' && <p className="text-sm leading-6 text-slate-600">{times.length ? times.slice(0, 4).join(' · ') : t('schedulePending')}</p>}
          {!course.available && !course.selected && <p className="text-sm text-slate-600">{course.unavailableReason}</p>}
          <div className="mt-auto flex flex-wrap gap-2">
            <Link href={`/courses/${course.slug}`} className={button}>{t('details')}</Link>
            <button className={`${button} bg-[#1c3873] text-white enabled:hover:bg-[#244780]`} disabled={!canChange || change.isPending || !course.available || course.selected} onClick={() => select(course.courseId)}>{course.selected ? t('selected') : replacing ? t('switchOffering') : t('register')}</button>
          </div>
        </li>
      })}
    </ul>}
  </section>
}
