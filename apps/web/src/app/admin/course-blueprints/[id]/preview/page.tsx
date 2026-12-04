'use client'
import { use } from 'react'
import CourseStudentPreview from '@/components/student/course/CourseStudentPreview'
export default function BlueprintPreview({ params }: { params: Promise<{id:string}> }) {
  const { id } = use(params)
  return <CourseStudentPreview courseId={id} basePath='/admin/course-blueprints' blueprint />
}
