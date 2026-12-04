'use client'

import Link from 'next/link'
import { useLocale, useTranslations } from 'next-intl'
import { usePublicSemesters, useSemesterCatalogue } from '@/services/semester-enrollment.service'

const action = 'inline-flex min-h-11 items-center justify-center rounded-lg bg-[#1c3873] px-5 py-2 text-sm font-semibold text-white hover:bg-[#244780]'

export function PublicSemesters({ semesterId }: { semesterId?: string }) {
  const t = useTranslations('enrollment')
  const locale = useLocale()
  const query = usePublicSemesters()
  const courses = useSemesterCatalogue(semesterId)
  const semester = query.data?.find(item => item.semesterId === semesterId)
  const date = (value?: string) => value ? new Intl.DateTimeFormat(locale, { dateStyle: 'medium', timeZone: 'Asia/Dhaka' }).format(new Date(value)) : '—'
  return <main className="min-h-screen bg-[#f4f9ff] px-5 py-10 md:py-16"><div className="container mx-auto grid max-w-5xl gap-8">
    <header className="grid gap-3"><h1 className="font-heading text-3xl text-[#1c3873] md:text-4xl">{semester?.name ?? t('semesters')}</h1><p className="max-w-prose text-base leading-7 text-slate-600">{t('checkoutIntro')}</p></header>
    {query.isLoading ? <p role="status">{t('loading')}</p> : query.isError ? <p role="alert">{t('loadError')} <button className="underline" onClick={() => query.refetch()}>{t('retry')}</button></p> : semesterId ? !semester ? <p role="status">{t('semesterUnavailable')}</p> : <>
      <section className="grid gap-5 rounded-xl bg-white p-5 sm:p-7">
        <div className="flex flex-wrap items-center justify-between gap-5"><div><p className="text-2xl font-semibold text-[#1c3873]">{semester.enrollmentPriceBdt?.toLocaleString(locale)} BDT</p><p className="mt-2 text-sm text-slate-600">{t('allowance', { count: semester.creditLimit ?? 18 })}</p></div>
          {semester.registrationOpen ? <Link className={action} href={`/semesters/${semester.semesterId}/checkout`}>{t('enrollSemester')}</Link> : <p className="text-sm text-slate-600">{t('selectionWindow')}</p>}
        </div>
        <dl className="grid gap-4 border-t border-slate-200 pt-5 text-sm sm:grid-cols-2"><div><dt className="font-semibold text-[#1c3873]">{t('teachingDates')}</dt><dd className="mt-1 text-slate-600">{date(semester.startsAt)} – {date(semester.endsAt)}</dd></div><div><dt className="font-semibold text-[#1c3873]">{t('registrationDates')}</dt><dd className="mt-1 text-slate-600">{date(semester.registrationStartsAt)} – {date(semester.registrationEndsAt)}</dd></div></dl>
        <p className="max-w-prose text-sm leading-6 text-slate-600">{t('normalAccess')}</p>
      </section>
      <section><h2 className="mb-5 font-heading text-2xl text-[#1c3873]">{t('semesterCourses')}</h2>
        {courses.isLoading ? <p role="status">{t('loading')}</p> : courses.isError ? <p role="alert">{t('loadError')} <button className="underline" onClick={() => courses.refetch()}>{t('retry')}</button></p> : !courses.data?.length ? <p>{t('noCourses')}</p> : <ul className="grid gap-4 sm:grid-cols-2">{courses.data.map(course => <li key={course.courseId} className="grid content-start gap-3 rounded-xl bg-white p-5">
          <h3 className="font-heading text-xl text-[#1c3873]">{course.title}</h3><p className="text-sm text-slate-600">{course.credits} {t('credits')}{course.studyMode === 'SELF_PACED' ? ` · ${t('selfPaced')}` : ''}</p>
          {!!course.instructorNames.length && <p className="text-sm text-slate-600">{course.instructorNames.join(', ')}</p>}
          {course.studyMode !== 'SELF_PACED' && <p className="text-sm leading-6 text-slate-600">{course.classTimes.length ? [...new Set(course.classTimes.map(time => new Intl.DateTimeFormat(locale, { weekday: 'short', hour: 'numeric', minute: '2-digit', timeZone: course.timezone || 'Asia/Dhaka' }).format(new Date(time.startsAt)) + (time.endsAt ? `–${new Intl.DateTimeFormat(locale, { hour: 'numeric', minute: '2-digit', timeZone: course.timezone || 'Asia/Dhaka' }).format(new Date(time.endsAt))}` : '')))].slice(0,4).join(' · ') : t('schedulePending')}</p>}
          {!course.available && <p className="text-sm text-slate-600">{course.unavailableReason}</p>}<Link className="w-fit text-sm font-semibold text-[#1c3873] underline underline-offset-4" href={`/courses/${course.slug}`}>{t('details')}</Link>
        </li>)}</ul>}
      </section>
    </> : !query.data?.length ? <p>{t('noneOpen')}</p> : <ul className="grid gap-5 sm:grid-cols-2">{query.data.map(item => <li key={item.semesterId} className="grid content-start gap-4 rounded-xl bg-white p-6"><h2 className="font-heading text-2xl text-[#1c3873]">{item.name}</h2><p className="text-sm text-slate-600">{t('allowance', { count: item.creditLimit ?? 18 })}</p><p className="font-semibold">{item.enrollmentPriceBdt?.toLocaleString(locale)} BDT</p><p className="text-sm text-slate-600">{date(item.startsAt)} – {date(item.endsAt)}</p><Link className={`${action} justify-self-start`} href={`/semesters/${item.semesterId}`}>{t('semesterDetails')}</Link></li>)}</ul>}
  </div></main>
}
