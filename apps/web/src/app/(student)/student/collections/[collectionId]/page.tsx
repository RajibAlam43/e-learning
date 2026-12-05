'use client'

import Link from 'next/link'
import { useTranslations } from 'next-intl'
import { useParams } from 'next/navigation'
import { ArrowRight, CheckCircle2, Circle } from 'lucide-react'
import { useStudentCollection } from '@/hooks/useStudentDashboard'
import { useProgram } from '@/hooks/usePrograms'
import { useStudentProgramCurriculum } from '@/services/program-curriculum.service'
import { ErrorState } from '@/components/shared/ErrorState'

export default function StudentCollectionPage() {
  const ui = useTranslations('privateUi')
  const t = useTranslations('programProgress')
  const detail = useTranslations('programDetail')
  const { collectionId } = useParams<{ collectionId: string }>()
  const membership = useStudentCollection(collectionId)
  const program = useProgram(membership.data?.collectionSlug ?? '')
  const progress = useStudentProgramCurriculum(collectionId)
  if (membership.isLoading || program.isLoading || progress.isLoading) return <div className="h-72 animate-pulse rounded-2xl bg-white" />
  if (membership.isError || program.isError || progress.isError || !membership.data || !program.data || !progress.data) return <ErrorState message={ui('unableToLoadThisProgram')} onRetry={() => { void membership.refetch(); void program.refetch(); void progress.refetch() }} />
  const academic = progress.data.creditProgress
  const definitions = new Map((program.data.courses ?? []).map(course => [course.courseTemplateId ?? course.id, course]))
  const courses = (progress.data.availableCourses ?? []).map(course => ({
    ...course,
    title: definitions.get(course.courseTemplateId)?.title ?? course.title,
    term: definitions.get(course.courseTemplateId)?.termLabel ?? '',
    completed: !!course.completed || (course.earnedCredits ?? 0) > 0,
  }))
  const completed = courses.filter(course => course.completed).length
  const active = courses.filter(course => course.enrolled && !course.completed).length
  const percentage = Math.min(100, Math.max(0, membership.data.progressPercentage ?? 0))
  const terms = [...new Set(courses.map(course => course.term))]
  return <div className="grid gap-7">
    <header className="rounded-xl bg-white p-5 shadow-[0_2px_6px_rgba(16,24,40,0.06)] sm:p-6">
      <div className="flex flex-wrap items-start justify-between gap-3"><h1 className="font-heading text-2xl text-[#1c3873]">{membership.data.collectionName}</h1>
        <Link href={`/programs/${membership.data.collectionSlug}`} className="inline-flex min-h-10 items-center gap-2 rounded-lg bg-[#1c3873] px-4 py-2 text-sm font-semibold text-white hover:bg-[#264b94] focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#2563eb]">{t('programDetails')}<ArrowRight aria-hidden className="h-4 w-4" /></Link>
      </div>
      <div className="mt-5 flex items-center justify-between gap-3 text-sm text-[#1c3873]"><p className="font-semibold">{t('creditsEarned', { earned: academic?.earnedCredits ?? 0, required: academic?.requiredCredits ?? 0 })}</p><p className="tabular-nums">{Math.round(percentage)}{ui('complete2')}</p></div>
      <div role="progressbar" aria-label={detail('progress')} aria-valuenow={Math.round(percentage)} aria-valuemin={0} aria-valuemax={100} className="mt-3 h-2 overflow-hidden rounded-full bg-slate-200"><div className="h-full rounded-full bg-[#1c3873]" style={{ width: `${percentage}%` }} /></div>
      <dl className="mt-5 flex flex-wrap gap-x-7 gap-y-3 border-t border-slate-100 pt-4 text-sm"><div className="flex gap-2"><dt className="text-slate-600">{t('completed')}</dt><dd className="font-semibold tabular-nums text-green-700">{completed} / {courses.length}</dd></div><div className="flex gap-2"><dt className="text-slate-600">{t('inProgress')}</dt><dd className="font-semibold tabular-nums text-[#1c3873]">{active}</dd></div><div className="flex gap-2"><dt className="text-slate-600">{t('creditsRemaining')}</dt><dd className="font-semibold tabular-nums text-[#1c3873]">{Math.max(0, (academic?.requiredCredits ?? 0) - (academic?.earnedCredits ?? 0))}</dd></div></dl>
    </header>
    <section className="grid gap-5"><h2 className="font-heading text-xl text-[#1c3873]">{detail('curriculum')}</h2>
      {terms.map(term => <section key={term} className="grid gap-3" aria-label={term || detail('curriculum')}>
        {term && <div className="flex items-center justify-between gap-3"><h3 className="font-heading text-lg text-[#1c3873]">{term}</h3><span className="text-xs tabular-nums text-slate-600">{t('coursesCompleted', { done: courses.filter(course => course.term === term && course.completed).length, total: courses.filter(course => course.term === term).length })}</span></div>}
        <ul className="divide-y divide-slate-100 overflow-hidden rounded-xl bg-white shadow-[0_2px_6px_rgba(16,24,40,0.06)]">{courses.filter(course => course.term === term).map(course => {
          const learning = membership.data.courses?.find(item => item.courseId === course.courseId)
          return <li key={course.courseTemplateId} className="flex items-center gap-3 px-4 py-4 sm:gap-4 sm:px-5">
            {course.completed ? <CheckCircle2 role="img" aria-label={detail('completedCourse', { title: course.title ?? '' })} className="h-5 w-5 shrink-0 text-green-700" /> : <Circle aria-hidden className={`h-5 w-5 shrink-0 ${course.enrolled ? 'fill-blue-100 text-[#2563eb]' : 'text-slate-300'}`} />}
            <div className="min-w-0 flex-1"><h4 className="break-words text-sm font-semibold text-[#1c3873]">{course.title}</h4><p className="mt-1 text-xs text-slate-600">{detail('credits', { count: course.credits ?? 0 })} · {detail(course.mandatoryForGraduation ? 'mandatory' : 'elective')}</p></div>
            <div className="flex shrink-0 flex-col items-end gap-1 text-xs"><span className={course.completed ? 'text-green-700' : course.enrolled ? 'text-[#1c3873]' : 'text-slate-500'}>{t(course.completed ? 'completed' : course.enrolled ? 'inProgress' : 'notStarted')}{!course.completed && course.enrolled && (learning?.totalItems ?? 0) > 0 ? ` · ${Math.round(learning?.completionPercentage ?? 0)}%` : ''}</span>
              {course.enrolled && course.courseId && <Link href={`/student/courses/${course.courseId}`} aria-label={detail('continueCourse', { title: course.title ?? '' })} className="inline-flex min-h-9 items-center gap-1 font-semibold text-[#1c3873] underline underline-offset-4">{t(course.completed ? 'review' : 'continue')}<ArrowRight aria-hidden className="h-3.5 w-3.5" /></Link>}
            </div>
          </li>
        })}</ul>
      </section>)}
    </section>
  </div>
}
