'use client'

import type { ReactNode } from 'react'
import { useTranslations } from 'next-intl'
import { CircleCheck, Check, Loader2 } from 'lucide-react'
import { useStudentPreview } from './StudentPreviewContext'
import { LessonResourceReader } from './LessonResourceReader'
import { Breadcrumb } from '@/components/shared/Breadcrumb'
import { LearningTabs } from './LearningTabs'
import VideoPlayer from './VideoPlayer'
import LessonInfoCard from './LessonInfoCard'
import type { components } from '@/types/api'

type StudentCourseHome = components['schemas']['StudentCourseHomeResponse']
type LessonContent = components['schemas']['LessonContentResponse']
type MediaPlayback = components['schemas']['MediaPlaybackResponse']

export default function LessonOverviewSection({ course, lesson, playback, isLoading, isMarkingComplete, onMarkComplete, onRefreshResources, instructorName, instructorBio, courseContent, showContentTab }: {
  course: StudentCourseHome; lesson?: LessonContent; playback?: MediaPlayback; isLoading: boolean; isMarkingComplete: boolean; onMarkComplete: () => void; onRefreshResources?: () => void; instructorName?: string; instructorBio?: string; courseContent: ReactNode; showContentTab: boolean
}) {
  const ui = useTranslations('privateUi')
  const t = useTranslations('learningView')
  const preview = useStudentPreview()
  const isVideo = lesson?.lessonType === 'VIDEO'
  const attachments = [...(lesson?.resources ?? [])].sort((a,b) => (a.position ?? 0) - (b.position ?? 0))
  const readerResources = lesson?.primaryResource ? [lesson.primaryResource,...attachments.filter(resource => resource.resourceId !== lesson.primaryResource?.resourceId)] : attachments
  const completed = lesson?.userProgress?.completed ?? false
  const section = course.sections?.find(item => item.sectionId === lesson?.sectionId)
  const moduleName = section ? `Module ${section.position}` : undefined
  const completionLabel = completed ? ui('markLessonAsIncomplete') : isMarkingComplete ? ui('completing') : ui('markLessonAsComplete')
  const completion = <button type='button' onClick={onMarkComplete} disabled={!!preview || isLoading || isMarkingComplete || !lesson} aria-label={completionLabel} title={completionLabel} aria-pressed={completed} className={`ml-1 inline-flex h-11 w-11 shrink-0 items-center justify-center rounded-md focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-600 disabled:cursor-default ${completed ? 'bg-blue-50 text-blue-700' : 'text-slate-600 hover:bg-blue-50 hover:text-[#1c3873] disabled:opacity-40'}`}>
    {isMarkingComplete ? <Loader2 className='h-5 w-5 animate-spin' aria-hidden /> : completed ? <CircleCheck className='h-6 w-6' aria-hidden /> : <Check className='h-6 w-6' aria-hidden />}
  </button>
  const heading = <h1 className='font-heading text-2xl font-medium leading-8 text-[#1c3873]'>{lesson?.title ?? ui('loadingLesson')}</h1>
  return <div className='flex min-w-0 flex-col gap-6'>
    <Breadcrumb items={[{label:ui('myCourses'),href:preview ? undefined : '/student/courses'},{label:course.courseName ?? ''},...(lesson?.sectionId ? [{label:ui('currentLesson')}] : [])]} />
    {heading}
    {!lesson ? <div role='status' aria-label={ui('loadingLesson')} className='min-h-32 animate-pulse rounded-xl bg-slate-100' /> : isVideo ? <VideoPlayer key={lesson?.lessonId} courseId={preview ? undefined : course.courseId} lessonId={preview ? undefined : lesson?.lessonId} initialPosition={lesson?.userProgress?.lastPositionSec} playback={playback} isAccessible={lesson?.isAccessible} isLoading={isLoading} /> : readerResources.length ? <LessonResourceReader key={lesson?.lessonId} resources={readerResources} primaryId={lesson?.primaryResource?.resourceId} onRefresh={onRefreshResources} /> : <p role='status' className='p-6 text-sm text-slate-600'>{ui('lessonContentUnavailable')}</p>}
    <LearningTabs key={lesson?.lessonId ?? 'loading'} showContentTab={showContentTab} courseContent={courseContent} completion={completion}
      overview={<LessonInfoCard lesson={lesson} isLoading={isLoading} moduleName={moduleName} instructorName={instructorName} instructorBio={instructorBio} />}
      resources={attachments.length ? <div className='p-3 sm:p-4'><LessonResourceReader key={lesson?.lessonId} resources={attachments} onRefresh={onRefreshResources} secondary={isVideo} /></div> : <p className='px-4 py-6 text-sm text-slate-600'>{t('noResources')}</p>} />
  </div>
}
