'use client'

import { Award, BookOpen, CircleHelp, Clock, MonitorPlay, Users } from 'lucide-react'
import { useTranslations } from 'next-intl'
import type { CourseSummary } from '@/types'

type Counts = Pick<CourseSummary, 'lessonCount' | 'videoCount' | 'quizCount' | 'liveSessionCount' | 'recordedHoursCount' | 'credits'>

export function CourseContentCounts({ course }: { course: Counts }) {
  const t = useTranslations('courses.card')
  const items = [
    ...(course.credits != null ? [{ key: 'credits' as const, count: course.credits, Icon: Award }] : []),
    { key: 'lessons' as const, count: course.lessonCount ?? 0, Icon: BookOpen },
    { key: 'videos' as const, count: course.videoCount ?? 0, Icon: MonitorPlay },
    { key: 'quizzes' as const, count: course.quizCount ?? 0, Icon: CircleHelp },
    { key: 'liveClass' as const, count: course.liveSessionCount ?? 0, Icon: Users },
    ...((course.recordedHoursCount ?? 0) > 0 ? [{ key: 'hours' as const, count: course.recordedHoursCount!, Icon: Clock }] : []),
  ]
  return (
    <ul className="m-0 flex list-none flex-wrap gap-x-3 gap-y-2 p-0 font-sans text-sm leading-[150%] text-[#6b6b68]">
      {items.map(({ key, count, Icon }) => (
        <li key={key} className="inline-flex items-center gap-1"><Icon aria-hidden="true" className="h-4 w-4" /><span>{t(key, { count })}</span></li>
      ))}
    </ul>
  )
}
