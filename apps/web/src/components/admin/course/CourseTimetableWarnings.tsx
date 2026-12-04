'use client'

import { useQuery } from '@tanstack/react-query'
import { apiClient } from '@/lib/api-client'

export function CourseTimetableWarnings({ courseId }: { courseId: string }) {
  const query = useQuery({ queryKey: ['admin', 'courses', courseId, 'timetable'], queryFn: async () => (await apiClient.get<{ warnings: { studentId: string; studentName: string; otherCourseId: string; otherCourseTitle: string }[] }>(`/admin/courses/${courseId}/timetable`)).data })
  if (!query.data?.warnings?.length) return null
  return <div role="alert" className="rounded-lg border border-amber-300 bg-amber-50 p-4 text-sm text-amber-950"><p className="font-semibold">The current timetable conflicts with other courses for these students. Changes are allowed; review the affected enrollments.</p><ul className="mt-2 list-disc pl-5">{query.data.warnings.map(warning => <li key={`${warning.studentId}:${warning.otherCourseId}`}>{warning.studentName} — {warning.otherCourseTitle}</li>)}</ul></div>
}
