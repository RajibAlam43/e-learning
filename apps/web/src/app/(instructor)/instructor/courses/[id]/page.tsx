'use client'

import { use, useState } from 'react'
import Link from 'next/link'
import { useTranslations } from 'next-intl'
import { useQuery } from '@tanstack/react-query'
import { ArrowLeft, ExternalLink } from 'lucide-react'
import { apiClient } from '@/lib/api-client'
import { useAdminCourse } from '@/hooks/useAdmin'
import { CourseAnnouncements } from '@/components/shared/CourseAnnouncements'
import { CourseOverviewTab } from '@/app/admin/courses/[id]/CourseOverviewTab'
import { CourseCurriculumTab } from '@/app/admin/courses/[id]/CourseCurriculumTab'
import { StatusBadge } from '@/components/admin/shared/StatusBadge'
import { Tabs, TabsList, TabsTrigger, TabsContent } from '@/components/ui/tabs'
import type { components } from '@/types/api'

type Students = components['schemas']['PageResponseInstructorCourseStudentResponse']
const button = 'inline-flex min-h-11 items-center justify-center gap-2 rounded-lg border border-slate-300 px-4 py-2 text-sm font-semibold text-[#1c3873] hover:bg-slate-50 disabled:opacity-50'

export default function TeacherCoursePage({ params }: { params: Promise<{ id: string }> }) {
  const { id } = use(params)
  const t = useTranslations('courseManagement')
  const course = useAdminCourse(id)
  return <div className="mx-auto grid w-full min-w-0 max-w-[1152px] gap-6 pb-8">
    <Link href="/instructor/courses" className="inline-flex min-h-11 w-fit items-center gap-2 text-sm font-medium text-[#1c3873]"><ArrowLeft aria-hidden className="h-4 w-4" />{t('back')}</Link>
    {course.isLoading ? <p role="status">{t('loading')}</p> : course.isError || !course.data ? <div role="alert" className="grid gap-3"><p>{t('loadError')}</p><button type="button" className={button + ' w-fit'} onClick={() => course.refetch()}>{t('retry')}</button></div> : <>
      <header className="flex min-w-0 flex-wrap items-start justify-between gap-4">
        <div className="min-w-0"><h1 className="break-words font-heading text-2xl font-semibold text-[#1c3873] sm:text-3xl">{course.data.titleEn || course.data.title}</h1><div className="mt-2 flex flex-wrap items-center gap-3 text-sm text-slate-600"><StatusBadge status={course.data.status ?? 'DRAFT'} />{course.data.semester?.name && <span>{course.data.semester.name}</span>}</div></div>
        {course.data.status === 'PUBLISHED' && <Link href={`/courses/${course.data.slug}`} className={button}>{t('preview')}<ExternalLink aria-hidden className="h-4 w-4" /></Link>}
      </header>
      <Tabs defaultValue="overview" className="min-w-0">
        <div className="max-w-full overflow-x-auto"><TabsList variant="line" aria-label={course.data.title}><TabsTrigger value="overview">{t('overview')}</TabsTrigger><TabsTrigger value="curriculum">{t('curriculum')}</TabsTrigger><TabsTrigger value="students">{t('students')}</TabsTrigger><TabsTrigger value="announcements">{t('announcements')}</TabsTrigger></TabsList></div>
        <TabsContent value="overview"><CourseOverviewTab course={course.data} teacherMode /></TabsContent>
        <TabsContent value="curriculum"><CourseCurriculumTab course={course.data} /></TabsContent>
        <TabsContent value="students"><StudentsTab courseId={id} /></TabsContent>
        <TabsContent value="announcements"><CourseAnnouncements courseId={id} /></TabsContent>
      </Tabs>
    </>}
  </div>
}

function Pagination({ page, total, change }: { page: number; total: number; change: (page: number) => void }) {
  const t = useTranslations('courseManagement')
  if (total < 2) return null
  return <nav aria-label="Pagination" className="mt-5 flex flex-wrap items-center justify-between gap-3"><button type="button" className={button} disabled={page === 0} onClick={() => change(page - 1)}>{t('previous')}</button><span className="text-sm text-slate-600">{t('page', { page: page + 1, total })}</span><button type="button" className={button} disabled={page + 1 >= total} onClick={() => change(page + 1)}>{t('next')}</button></nav>
}

function StudentsTab({ courseId }: { courseId: string }) {
  const t = useTranslations('courseManagement')
  const [page, setPage] = useState(0)
  const students = useQuery({ queryKey: ['instructor', 'course-students', courseId, page], queryFn: async () => (await apiClient.get<Students>(`/instructor/courses/${courseId}/students`, { params: { page } })).data })
  return <section className="rounded-xl bg-white p-4 sm:p-6"><h2 className="font-heading text-xl font-semibold text-[#1c3873]">{t('students')}</h2>
    {students.isLoading ? <p role="status" className="mt-5">{t('loading')}</p> : students.isError ? <p role="alert" className="mt-5">{t('studentsError')} <button type="button" onClick={() => students.refetch()} className="underline">{t('retry')}</button></p> : !students.data?.content?.length ? <p className="mt-5 text-sm text-slate-600">{t('noStudents')}</p> : <>
      <ul className="mt-4 divide-y divide-slate-200">{students.data.content.map(student => <li key={student.studentId} className="grid gap-3 py-4 sm:grid-cols-[minmax(0,1fr)_minmax(0,1fr)]"><div className="min-w-0"><h3 className="break-words font-semibold text-slate-800">{student.name}</h3><p className="mt-1 text-sm text-slate-600">{student.completedAt ? t('completed') : student.status}</p></div><div className="grid gap-2"><div className="flex justify-between gap-3 text-sm"><span>{t('progress')}</span><span className="tabular-nums">{student.progress?.completionPercentage ?? 0}%</span></div><progress aria-label={`${t('progress')}: ${student.name}`} max={100} value={student.progress?.completionPercentage ?? 0} className="h-2 w-full accent-[#1c3873]" /><p className="text-xs leading-5 text-slate-600">{t('lessons')}: {student.progress?.completedLessons ?? 0}/{student.progress?.totalLessons ?? 0} · {t('quizzes')}: {student.progress?.completedQuizzes ?? 0}/{student.progress?.totalQuizzes ?? 0} · {t('liveClasses')}: {student.progress?.completedLiveClasses ?? 0}/{student.progress?.totalLiveClasses ?? 0}</p></div></li>)}</ul>
      <Pagination page={page} total={students.data.totalPages ?? 0} change={setPage} />
    </>}
  </section>
}

