'use client'

import { useTranslations } from 'next-intl'

import React, { useMemo, useRef } from 'react'
import { useLearningWideLayout } from '@/hooks/useLearningWideLayout'
import { LearningTabs } from './LearningTabs'
import { useSearchParams } from 'next/navigation'
import { useCourseHome, useCourseLiveClasses, useLessonContent, useLessonPlayback, useCompleteLesson } from '@/hooks/useStudentDashboard'
import LessonOverviewSection from '@/components/student/course/LessonOverviewSection'
import CourseContentSidebar from '@/components/student/course/CourseContentSidebar'
import CourseQuiz from '@/components/student/course/CourseQuiz'
import LiveClassOverviewSection from '@/components/student/course/LiveClassOverviewSection'
import type { components } from '@/types/api'
import type { StudentLiveClassSummary } from '@/types'
import { findStudentCourseItem, getStudentSectionItems } from '@/lib/student-course-items'

import { useStudentPreview } from './StudentPreviewContext'

type StudentSectionHome = components['schemas']['StudentSectionHomeResponse']

function findFirstAccessibleItem(sections: StudentSectionHome[]): string | null {
  for (const section of sections) {
    for (const item of getStudentSectionItems(section)) {
      const isAccessible = section.isAccessible !== false && (item.itemType === 'QUIZ'
        ? item.quiz.isAccessible !== false
        : item.itemType === 'LIVE_CLASS'
          ? item.liveClass.status !== 'CANCELLED' && item.liveClass.status !== 'FAILED'
          : item.lesson.isAccessible !== false)
      const isCompleted = item.itemType === 'QUIZ'
        ? item.quiz.completed
        : item.itemType === 'LIVE_CLASS'
          ? item.liveClass.completed || item.liveClass.status === 'COMPLETED'
          : item.lesson.completed

      if (!isCompleted && isAccessible) {
        return item.itemId
      }
    }
  }

  for (const section of sections) {
    for (const item of getStudentSectionItems(section)) {
      const isAccessible = section.isAccessible !== false && (item.itemType === 'QUIZ'
        ? item.quiz.isAccessible !== false
        : item.itemType === 'LIVE_CLASS'
          ? item.liveClass.status !== 'CANCELLED' && item.liveClass.status !== 'FAILED'
          : item.lesson.isAccessible !== false)

      if (isAccessible) {
        return item.itemId
      }
    }
  }
  return null
}

export default function CourseLearningView({ courseId }: { courseId: string }) {
  const ui = useTranslations('privateUi')

  const contentPosition = useRef({ positioned: false, top: 0 })
  const preview = useStudentPreview()
  const searchParams = useSearchParams()
  const queryLessonId = searchParams.get('lessonId')

  const { data: course, isLoading: courseLoading, isError: courseError, refetch: reloadCourse } = useCourseHome(courseId, !!preview)
  const { data: courseLiveClasses } = useCourseLiveClasses(preview ? null : courseId)

  const sections = course?.sections ?? []
  const requestedCourseItem = findStudentCourseItem(sections as StudentSectionHome[], queryLessonId)
  const activeLessonId = requestedCourseItem
    ? queryLessonId
    : findFirstAccessibleItem(sections as StudentSectionHome[])
  const activeCourseItem = requestedCourseItem ?? findStudentCourseItem(sections as StudentSectionHome[], activeLessonId)
  const isQuiz = activeCourseItem?.item.itemType === 'QUIZ'
    || (activeCourseItem?.item.itemType === 'LESSON' && activeCourseItem.item.lesson.lessonType === 'QUIZ')
  const isLiveClass = activeCourseItem?.item.itemType === 'LIVE_CLASS'
  const activeContentLessonId = isQuiz || isLiveClass ? null : activeLessonId

  const activeLiveClass = useMemo<(StudentLiveClassSummary & { provider?: string }) | undefined>(() => {
    if (!isLiveClass || !activeCourseItem || activeCourseItem.item.itemType !== 'LIVE_CLASS') return undefined
    const liveClassId = activeCourseItem.item.liveClass.liveClassId ?? activeCourseItem.item.itemId
    const listedLiveClass = courseLiveClasses?.find((liveClass) => liveClass.liveClassId === liveClassId)
    if (listedLiveClass) return listedLiveClass

    const liveClass = activeCourseItem.item.liveClass as typeof activeCourseItem.item.liveClass & {
      expectedDurationMinutes?: number
      durationMinutes?: number
    }
    return {
      liveClassId,
      title: liveClass.title,
      description: liveClass.description,
      startsAt: liveClass.startsAt,
      endsAt: liveClass.endsAt,
      durationMinutes: liveClass.durationMinutes ?? liveClass.expectedDurationMinutes,
      provider: liveClass.provider,
      courseId,
      status: liveClass.status,
      hasRecording: false,
      canJoin: liveClass.status === 'LIVE',
    }
  }, [activeCourseItem, courseId, courseLiveClasses, isLiveClass])

  const { data: lesson, isLoading: lessonLoading, isError: lessonError, refetch: reloadLesson } = useLessonContent(activeContentLessonId, courseId, !!preview)
  const { data: playback, isLoading: playbackLoading } = useLessonPlayback(lesson?.lessonType === 'VIDEO' ? activeContentLessonId : null, courseId, !!preview)
  const lessonIsLoading = lessonLoading || playbackLoading

  const { mutate: completeLesson, isPending: isMarkingComplete } = useCompleteLesson(courseId)
  const desktop = useLearningWideLayout()
  const showContentTab = !desktop

  const quizId = isQuiz && activeCourseItem
    ? activeCourseItem.item.itemType === 'QUIZ'
      ? activeCourseItem.item.quiz.quizId ?? activeCourseItem.item.itemId
      : activeCourseItem.item.itemType === 'LESSON'
        ? activeCourseItem.item.lesson.lessonId ?? activeCourseItem.item.itemId
        : null
    : null
  const moduleName = activeCourseItem?.section.position
    ? `Module ${activeCourseItem.section.position}`
    : ''

  if (!course && courseLoading) {
    return (
      <div className='flex flex-col min-[960px]:flex-row gap-4 xl:gap-6'>
        <div className='flex-1 min-w-0 flex flex-col gap-6'>
          <div className='h-5 w-64 bg-gray-100 rounded animate-pulse' />
          <div className='h-9 w-80 bg-gray-100 rounded animate-pulse' />
          <div className='w-full aspect-video bg-gray-100 rounded-2xl animate-pulse' />
          <div className='h-48 bg-gray-100 rounded-2xl animate-pulse' />
        </div>
        <div className='hidden min-[960px]:block w-[clamp(16rem,21vw,24rem)] shrink-0'>
          <div className='bg-white border border-blue-100 rounded-2xl p-6 flex flex-col gap-4'>
            <div className='h-5 w-36 bg-gray-100 rounded animate-pulse' />
            <div className='h-2 bg-gray-100 rounded-full animate-pulse' />
            {[1, 2, 3].map((i) => (
              <div key={i} className='h-14 bg-gray-100 rounded-xl animate-pulse' />
            ))}
          </div>
        </div>
      </div>
    )
  }

  if (!course) {
    return (
      <div className='flex items-center justify-center py-20'>
        <div role={courseError ? 'alert' : undefined}><p className='text-[#5e5f5c]'>{courseError ? ui('previewLoadError') : ui('courseNotFound')}</p>{courseError && <button type='button' onClick={() => void reloadCourse()} className='mt-3 text-blue-700 underline'>{ui('tryAgain')}</button>}</div>
      </div>
    )
  }

  const mobileContent = <CourseContentSidebar course={course} activeLessonId={activeLessonId} position={contentPosition} embedded />
  return (
    <div className='flex min-h-0 w-full flex-col items-start gap-4 min-[960px]:flex-row xl:gap-6'>
      {/* Main lesson, quiz or live class */}
      <div className='w-full min-w-0 flex-1'>
        {!activeLessonId ? <div className='p-5'><h1 className='font-heading text-2xl text-[#1c3873]'>{course.courseName}</h1><p className='mt-3 text-slate-600'>{ui('noReleasedContent')}</p></div> : lessonError && !isQuiz && !isLiveClass ? <div role='alert' className='p-5'><p>{ui('previewLessonError')}</p><button type='button' className='mt-3 text-blue-700 underline' onClick={() => void reloadLesson()}>{ui('tryAgain')}</button></div> : isLiveClass && activeLiveClass ? (
          <LiveClassOverviewSection
            liveClass={activeLiveClass}
            courseName={course.courseName ?? ''}
            moduleName={moduleName}
          />
        ) : isQuiz && quizId ? (
          <CourseQuiz key={quizId} courseId={courseId} quizId={quizId}
            courseName={course.courseName ?? ''} moduleName={moduleName} />
        ) : (
          <LessonOverviewSection
            key={activeContentLessonId}
            course={course}
            lesson={lesson}
            playback={playback}
            isLoading={lessonIsLoading}
            isMarkingComplete={isMarkingComplete}
            onRefreshResources={() => { void reloadLesson() }}
            onMarkComplete={() => { if (!preview) completeLesson({ lessonId: activeLessonId ?? '', completed: !lesson?.userProgress?.completed }) }}
            courseContent={mobileContent}
            showContentTab={showContentTab}
            instructorName={course.instructor}
            instructorBio={undefined}
          />
        )}

      {(isQuiz || isLiveClass || !activeLessonId || lessonError) && showContentTab && <LearningTabs showContentTab courseContent={mobileContent} />}
      </div>
      <aside aria-label={ui('courseContent')} className='hidden h-[calc(100dvh-2.5rem)] min-h-0 w-[clamp(16rem,21vw,24rem)] shrink-0 self-start min-[960px]:sticky min-[960px]:top-5 min-[960px]:block'>
        <CourseContentSidebar course={course} activeLessonId={activeLessonId} position={contentPosition} />
      </aside>
    </div>
  )
}
