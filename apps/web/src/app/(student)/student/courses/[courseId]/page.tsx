'use client'

import { use } from 'react'
import CourseLearningView from '@/components/student/course/CourseLearningView'

export default function CourseLearnPage({ params }: { params: Promise<{ courseId: string }> }) {
  const { courseId } = use(params)
  return <CourseLearningView courseId={courseId} />
}
