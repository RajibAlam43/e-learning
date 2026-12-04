'use client'

import { use } from 'react'
import Link from 'next/link'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { ArrowLeft, Eye } from 'lucide-react'
import { useAdminBlueprint } from '@/hooks/useAdmin'
import { apiClient } from '@/lib/api-client'
import { CourseOverviewTab } from '@/app/admin/courses/[id]/CourseOverviewTab'
import { CourseCurriculumTab } from '@/app/admin/courses/[id]/CourseCurriculumTab'
import { CourseOfferings } from '@/components/admin/course/CourseOfferings'
import { StatusBadge } from '@/components/admin/shared/StatusBadge'
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs'

export default function CourseBlueprintPage({ params }: { params: Promise<{ id: string }> }) {
  const { id } = use(params)
  const query = useAdminBlueprint(id)
  const cache = useQueryClient()
  const publish = useMutation({ mutationFn: async () => apiClient.post(`/admin/course-blueprints/${id}/${query.data?.status === 'PUBLISHED' ? 'unpublish' : 'publish'}`), onSuccess: () => cache.invalidateQueries({queryKey:['admin']}) })
  if (query.isLoading) return <p role='status'>Loading course blueprint…</p>
  if (!query.data || query.isError) return <div role='alert'><p>Unable to load the course blueprint.</p><button onClick={() => void query.refetch()} className='mt-3 underline'>Retry</button></div>
  const course = query.data
  return <div className='mx-auto flex w-full min-w-0 max-w-[1152px] flex-col gap-6 pb-10'>
    <Link href='/admin/courses' className='inline-flex min-h-11 w-fit items-center gap-2 text-sm text-[#1c3873]'><ArrowLeft className='h-4 w-4' aria-hidden />Courses</Link>
    <header className='flex flex-wrap items-start justify-between gap-4'>
      <div><h1 className='font-heading text-2xl font-semibold text-[#1c3873]'>{course.titleEn || course.title}</h1><div className='mt-2 flex flex-wrap items-center gap-3 text-sm text-slate-600'><span>Course blueprint</span><StatusBadge status={course.status ?? 'DRAFT'} /></div></div>
      <div className='flex flex-wrap gap-3'><Link href={`/admin/course-blueprints/${id}/preview`} className='inline-flex min-h-11 items-center gap-2 rounded-md border border-blue-200 bg-white px-4 text-sm font-medium text-[#1c3873]'><Eye className='h-4 w-4' aria-hidden />Preview</Link><button type='button' disabled={publish.isPending} onClick={() => publish.mutate()} className='min-h-11 rounded-md bg-[#1c3873] px-4 text-sm font-medium text-white disabled:opacity-50'>{publish.isPending ? 'Saving…' : course.status === 'PUBLISHED' ? 'Unpublish' : 'Publish blueprint'}</button></div>
    </header>
    <Tabs defaultValue='overview' className='min-w-0'><TabsList variant='line'><TabsTrigger value='overview'>Overview</TabsTrigger><TabsTrigger value='curriculum'>Curriculum</TabsTrigger>{course.studyMode !== 'SELF_PACED' && <TabsTrigger value='offerings'>Offerings</TabsTrigger>}</TabsList>
      <TabsContent value='overview'><CourseOverviewTab course={course} /></TabsContent>
      <TabsContent value='curriculum'><CourseCurriculumTab course={course} /></TabsContent>
      {course.studyMode !== 'SELF_PACED' && <TabsContent value='offerings'><CourseOfferings course={course} /></TabsContent>}
    </Tabs>
  </div>
}
