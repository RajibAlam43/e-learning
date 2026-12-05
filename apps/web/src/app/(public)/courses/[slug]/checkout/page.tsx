'use client'
import { useParams } from 'next/navigation'
import { useCourse } from '@/hooks/useCourses'
import { Checkout } from '@/components/public/Checkout'
import { ErrorState } from '@/components/shared/ErrorState'
export default function CourseCheckoutPage() {
  const { slug } = useParams<{ slug: string }>()
  const course = useCourse(slug)
  if (course.isError) return <ErrorState message={course.error.message} onRetry={() => course.refetch()} />
  if (!course.data?.id) return <main className="min-h-[60vh] animate-pulse bg-[#f5f9ff]" aria-busy="true" />
  return <Checkout purchase={{ items: [{ itemType: 'COURSE', courseId: course.data.id }] }} />
}
