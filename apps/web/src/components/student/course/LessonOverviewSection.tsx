'use client'

import { useState, type ReactNode } from 'react'
import { useTranslations } from 'next-intl'
import { CircleCheck, Check, Download, FileImage, FileText, Loader2 } from 'lucide-react'
import { LessonResourcePanel, type LessonResource } from './LessonResourcePanel'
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
  const resourceText = useTranslations('lessonReader')
  const [localResource, setLocalResource] = useState<{ lessonId?: string; resource: LessonResource } | null>(null)
  const resource = localResource?.lessonId === lesson?.lessonId ? localResource?.resource : null
  const selectResource = (value: LessonResource | null) => {
    setLocalResource(value ? { lessonId: lesson?.lessonId, resource: value } : null)
  }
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
  const resourcePanel = resource && <LessonResourcePanel resource={resource} onClose={() => selectResource(null)} onRefresh={onRefreshResources} />
  return <div className='min-w-0'>
    <div className='flex min-w-0 flex-col gap-6'>
    <Breadcrumb items={[{label:ui('myCourses'),href:preview ? undefined : '/student/courses'},{label:course.courseName ?? ''},...(lesson?.sectionId ? [{label:ui('currentLesson')}] : [])]} />
    {heading}
    {!lesson ? <div role='status' aria-label={ui('loadingLesson')} className='min-h-32 animate-pulse rounded-xl bg-slate-100' /> : isVideo ? <div className={resource ? 'sticky top-0 z-20 bg-white py-2 ' : ''}><div className={resource ? 'mx-auto w-full max-w-72' : ''}><VideoPlayer key={`video:${lesson.lessonId}`} courseId={preview ? undefined : course.courseId} lessonId={lesson.lessonId} initialPosition={lesson?.userProgress?.lastPositionSec} playback={playback} isAccessible={lesson?.isAccessible} isLoading={isLoading} /></div></div> : readerResources.length ? <LessonResourceReader key={`reader:${lesson?.lessonId}`} resources={readerResources} primaryId={lesson?.primaryResource?.resourceId} onRefresh={onRefreshResources} /> : <p role='status' className='p-6 text-sm text-slate-600'>{ui('lessonContentUnavailable')}</p>}
    {isVideo && attachments.length > 0 && <ul aria-label={t('resources')} className='divide-y divide-blue-100 rounded-lg border border-blue-100 bg-white'>
      {attachments.map((file, index) => <li key={file.resourceId ?? index} className='flex min-w-0 items-center gap-2 px-3 py-1'>
        {file.resourceType === 'PDF' ? <FileText className='h-4 w-4 shrink-0 text-[#1c3873]' aria-hidden /> : <FileImage className='h-4 w-4 shrink-0 text-[#1c3873]' aria-hidden />}
        <span className='min-w-0 flex-1 truncate text-sm text-slate-700'>{file.title || resourceText('untitled')}</span>
        <button type='button' disabled={!file.viewUrl && !file.downloadUrl} aria-label={resourceText('viewFile', { title: file.title || resourceText('untitled') })} onClick={() => selectResource(file)} className='min-h-11 rounded px-2 text-sm font-medium text-[#1c3873] hover:bg-blue-50 disabled:opacity-40'>{resourceText('view')}</button>
        {file.downloadUrl && <a href={file.downloadUrl} download referrerPolicy='no-referrer' aria-label={resourceText('download')} title={resourceText('download')} className='flex h-11 w-11 shrink-0 items-center justify-center rounded text-[#1c3873] hover:bg-blue-50'><Download className='h-4 w-4' aria-hidden /></a>}
      </li>)}
    </ul>}
    {isVideo && resourcePanel && <div className='min-w-0'>{resourcePanel}</div>}
    <LearningTabs key={`tabs:${lesson?.lessonId ?? 'loading'}`} showContentTab={showContentTab} courseContent={courseContent} completion={completion}
      overview={<LessonInfoCard lesson={lesson} isLoading={isLoading} moduleName={moduleName} instructorName={instructorName} instructorBio={instructorBio} />}
      resources={isVideo ? undefined : attachments.length ? <div className='p-3 sm:p-4'><LessonResourceReader key={`reader:${lesson?.lessonId}`} resources={attachments} onRefresh={onRefreshResources} /></div> : <p className='px-4 py-6 text-sm text-slate-600'>{t('noResources')}</p>} />
    </div>
  </div>
}
