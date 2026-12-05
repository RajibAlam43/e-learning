'use client'

import { useState } from 'react'
import { toast } from 'sonner'
import { X } from 'lucide-react'
import { useTranslations } from 'next-intl'
import { useProgram } from '@/hooks/usePrograms'
import { programErrorMessage, useConfirmProgramCourses, useStudentProgramCurriculum } from '@/services/program-curriculum.service'
import { ProgramCurriculumRow } from '@/components/public/ProgramCurriculumRow'
import { ProgramOfferingChoices } from './ProgramOfferingChoices'
import type { components } from '@/types/api'

type Course = components['schemas']['CollectionCourseSummaryResponse']

export function StudentProgramCurriculum({ id, slug }: { id: string; slug?: string }) {
  const t = useTranslations('purchase')
  const detail = useTranslations('programDetail')
  const query = useStudentProgramCurriculum(id)
  const registration = useConfirmProgramCourses(id)
  const [error, setError] = useState('')
  const [selected, setSelected] = useState<Record<string, string>>({})
  const program = useProgram(slug ?? '')
  if (query.isLoading || program.isLoading) return <p role="status">{t('loading')}</p>
  if (query.isError || !query.data) return <p role="alert">{t('loadFailed')} <button onClick={() => query.refetch()} className="underline">{t('retry')}</button></p>
  const item = query.data
  const definitions = new Map(program.data?.courses?.map(course => [course.courseTemplateId ?? course.id, course]))
  const rows = (item.availableCourses ?? []).map(enrollment => {
    const definition = definitions.get(enrollment.courseTemplateId)
    const course: Course = {
      ...definition,
      id: definition?.id ?? enrollment.courseTemplateId,
      courseTemplateId: enrollment.courseTemplateId,
      title: definition?.title ?? enrollment.title,
      credits: enrollment.credits,
      isMandatory: enrollment.mandatoryForGraduation,
      studyMode: definition?.studyMode ?? enrollment.offerings?.[0]?.studyMode,
    }
    return { course, enrollment, completed: !!enrollment.completed || (enrollment.earnedCredits ?? 0) > 0 }
  })
  const terms = [...new Set(rows.map(row => row.course.termLabel ?? ''))]
  const selection = rows.filter(row => row.enrollment.courseTemplateId && selected[row.enrollment.courseTemplateId] && !row.completed && !row.enrollment.enrolled)
  const credits = selection.reduce((total, row) => total + (row.enrollment.credits ?? 0), 0)
  function select(templateId: string, courseId: string) {
    setError('')
    setSelected(current => {
      const next = { ...current }
      if (next[templateId] === courseId) delete next[templateId]
      else next[templateId] = courseId
      return next
    })
  }
  async function confirm() {
    setError('')
    try {
      await registration.mutateAsync(selection.map(row => selected[row.enrollment.courseTemplateId!]!))
      setSelected({})
      toast.success(t('enrollmentConfirmed'))
    } catch (cause) { setError(programErrorMessage(cause, t('registrationFailed'))) }
  }
  return <section className="grid gap-5">
    <h2 className="font-heading text-xl text-[#1c3873]">{detail('curriculum')}</h2>
    {terms.map(term => <div key={term} className="grid gap-3">
      {term && <div className="flex items-center gap-3"><h3 className="font-heading text-lg text-[#1c3873]">{term}</h3><span className="flex-1 border-t border-dashed border-[#d6d3cb]" /></div>}
      {rows.filter(row => (row.course.termLabel ?? '') === term).map(({ course, enrollment, completed }) => <ProgramCurriculumRow key={enrollment.courseTemplateId} course={course} mode="program" completed={completed} enrolledCourseId={enrollment.enrolled ? enrollment.courseId : undefined} selected={!!selected[enrollment.courseTemplateId!]} enrollDisabled={registration.isPending || !item.accessActive} onEnroll={() => {
        const available = enrollment.offerings?.filter(offering => offering.canRegister && offering.courseId) ?? []
        const current = selected[enrollment.courseTemplateId!]
        if (current) { select(enrollment.courseTemplateId!, current); return true }
        const offering = available.length === 1 ? available[0] : undefined
        if (!item.accessActive || !offering?.courseId || !enrollment.courseTemplateId) return false
        select(enrollment.courseTemplateId, offering.courseId)
        return true
      }}>
        {completed ? <p className="text-sm text-green-700">{t((enrollment.earnedCredits ?? 0) > 0 ? 'creditEarned' : 'courseCompleted')}</p>
          : enrollment.registration ? <p className="text-sm text-[#5e5f5c]">{enrollment.registration.cohortName}</p>
            : item.accessActive && !!enrollment.offerings?.length ? <ProgramOfferingChoices embedded title={enrollment.title ?? 'Course'} enrolled={enrollment.enrolled} offerings={enrollment.offerings} selectedId={selected[enrollment.courseTemplateId!]} disabled={registration.isPending} onSelect={courseId => select(enrollment.courseTemplateId!, courseId)} schedules={Object.fromEntries((course.offerings ?? []).flatMap(offering => offering.courseId ? [[offering.courseId, offering.classTimes ?? []]] : []))} />
              : <p className="text-sm text-[#5e5f5c]">{t('noClassesAvailable')}</p>}
      </ProgramCurriculumRow>)}
    </div>)}
    <div role="region" aria-label={t('yourSelection')} className="sticky bottom-24 z-[45] grid gap-3 rounded-xl bg-white p-4 shadow-[0_4px_20px_rgba(16,24,40,0.12)] sm:p-5 lg:bottom-3">
      {!!selection.length && <ul className="flex max-h-28 flex-wrap gap-2 overflow-y-auto">{selection.map(({ enrollment }) => {
        const offering = enrollment.offerings?.find(option => option.courseId === selected[enrollment.courseTemplateId!])
        const label = offering?.name?.startsWith(enrollment.title ?? '') ? offering.name : `${enrollment.title}${offering?.name ? ` · ${offering.name}` : ''}`
        return <li key={enrollment.courseTemplateId}><button type="button" disabled={registration.isPending} onClick={() => select(enrollment.courseTemplateId!, selected[enrollment.courseTemplateId!]!)} aria-label={t('removeSelection', { title: enrollment.title ?? '' })} className="inline-flex min-h-9 items-center gap-2 rounded-md bg-[#f4f9ff] px-3 py-1 text-xs text-[#1c3873] hover:bg-blue-100">{label}<X aria-hidden className="h-3.5 w-3.5 shrink-0" /></button></li>
      })}</ul>}
      <div className="flex flex-wrap items-center justify-between gap-3"><p aria-live="polite" className="text-sm font-medium text-[#1c3873]">{t('selectionSummary', { count: selection.length, credits })}</p><button type="button" onClick={confirm} disabled={!selection.length || !item.accessActive || registration.isPending} className="min-h-11 rounded-lg bg-[#1c3873] px-5 py-2 text-sm font-semibold text-white hover:bg-[#264b94] disabled:cursor-not-allowed disabled:opacity-50">{registration.isPending ? t('processing') : t('confirmEnrollment')}</button></div>
      {error && <p role="alert" className="text-sm text-red-700">{error}</p>}
    </div>
  </section>
}
