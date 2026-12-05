'use client'
import { StudentAdminNav } from '@/components/admin/shared/StudentAdminNav'
import { useLocale, useTranslations } from 'next-intl'
import { useAcademicProgress } from '@/services/graduation.service'
import { ProgramGraduationSummary } from './ProgramGraduationSummary'

export function AcademicProgressView({ userId }: { userId?: string }) {
  const t = useTranslations('academicRecord')
  const locale = useLocale()
  const q = useAcademicProgress(userId)
  const record = q.data?.academicRecord
  const semesters = new Map(q.data?.semesters?.map(s => [s.id, s.name || s.code]))
  function completed(iso?: string) {
    return iso ? new Intl.DateTimeFormat(locale, { day: 'numeric', month: 'short', year: 'numeric', timeZone: 'Asia/Dhaka' }).format(new Date(iso)) : '—'
  }
  return <div className="mx-auto grid w-full min-w-0 max-w-5xl gap-5">
    {userId && <StudentAdminNav userId={userId} />}
    <header className="flex flex-wrap items-center justify-between gap-3"><div><h1 className="font-heading text-2xl text-[#1c3873]">{t('title')}</h1><p className="mt-1 text-xs text-slate-600">{t('unofficial')}</p></div>{record && <p className="text-sm font-semibold tabular-nums text-[#1c3873]">{t('earned', { credits: record.totalCredits ?? 0 })}</p>}</header>
    {q.isLoading ? <div role="status" aria-label={t('loading')} className="h-48 animate-pulse rounded-xl bg-white" /> : q.isError || !q.data ? <p role="alert" className="text-sm text-red-700">{t('loadError')} <button className="underline" onClick={() => q.refetch()}>{t('retry')}</button></p> : <>
      {userId && <h2 className="break-words text-base font-semibold text-[#1c3873]">{q.data.fullName}</h2>}
      <section aria-label={t('history')} className="min-w-0 overflow-hidden rounded-xl bg-white shadow-[0_2px_6px_rgba(16,24,40,0.06)]">
        {!record?.achievements?.length ? <p className="p-5 text-sm text-slate-600">{t('empty')}</p> : <table className="w-full table-fixed text-left text-sm">
          <caption className="sr-only">{t('history')}</caption>
          <thead className="border-b border-slate-100 text-xs text-slate-600"><tr><th scope="col" className="px-4 py-4 font-medium sm:px-5">{t('course')}</th><th scope="col" className="hidden w-1/3 px-4 py-4 font-medium sm:table-cell">{t('semesterOrCompletion')}</th><th scope="col" className="w-20 px-4 py-4 text-right font-medium sm:w-32 sm:px-5">{t('credits')}</th></tr></thead>
          <tbody className="divide-y divide-slate-100">{record.achievements.map(a => {
            const info = a.source === 'EXEMPTION' ? t('waiver') : a.studyMode === 'SELF_PACED' || !a.semesterId ? completed(a.achievedAt) : semesters.get(a.semesterId) ?? '—'
            return <tr key={a.achievementId ?? a.courseTemplateId}>
              <th scope="row" className="break-words px-4 py-4 font-medium text-[#1c3873] sm:px-5">{a.courseTitle}<span className="mt-1 block text-xs font-normal text-slate-600 sm:hidden">{info}</span></th>
              <td className="hidden px-4 py-4 text-slate-600 sm:table-cell">{info}</td>
              <td className="px-4 py-4 text-right font-semibold tabular-nums text-[#1c3873] sm:px-5">{a.credits ?? 0}</td>
            </tr>
          })}</tbody>
        </table>}
      </section>
      {userId && <><h2 className="font-heading text-2xl text-[#1c3873]">Program progress</h2>
      {!q.data.programs?.length ? <p className="text-sm text-slate-600">No program enrollments have been recorded.</p> : q.data.programs.map(p => <ProgramGraduationSummary key={p.programId} report={p} userId={userId} />)}</>}
    </>}
  </div>
}
