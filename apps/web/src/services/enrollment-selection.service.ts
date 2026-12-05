'use client'

import { useQuery } from '@tanstack/react-query'
import { useLocale } from 'next-intl'
import { apiClient } from '@/lib/api-client'
import type { WeeklyClassTime } from '@/components/admin/course/CourseTimetableEditor'
import type { EnrollmentCoverage } from '@/components/academic/EnrollmentCoverageNote'
import type { CheckoutOrderResponse } from '@/types'

export interface EnrollmentOffering {
  courseId: string; courseTemplateId: string; title: string; slug: string; priceBdt: number
  semesterId?: string; semesterName?: string; timezone?: string; startsAt?: string; endsAt?: string
  weeklyTimetable: WeeklyClassTime[]; classTimes?: { startsAt: string; endsAt: string }[]; instructorNames: string[]; available: boolean; unavailableReason?: string; enrolled: boolean; coverage?: EnrollmentCoverage
}
export interface EnrollmentCourse {
  courseTemplateId: string; title: string; thumbnailUrl?: string; credits: number
  studyMode: 'COHORT_BASED' | 'SELF_PACED'; level: string; language: string; categories: string[]
  memberships: { programId: string; semester: string }[]; offerings: EnrollmentOffering[]
  missingPrerequisites?: { courseTemplateId: string; title: string }[]
}
export interface EnrollmentCatalogue {
  programs: { id: string; title: string; semesters: string[] }[]; courses: EnrollmentCourse[]
}
export interface EnrollmentSelectionRequest {
  programId?: string; semesterLabel?: string; semesterId?: string; courseTemplateIds?: string[]; expectedCourseIds?: string[]
}
export interface EnrollmentSelection {
  courseTemplateIds: string[]; offerings: EnrollmentOffering[]; selectedCredits: number
  creditLimit?: number; usedCredits: number; errors: string[]; ownsSemester: boolean; availableCourseTemplateIds: string[]; coverageByCourseTemplateId?: Record<string, EnrollmentCoverage>
}
export const enrollmentSelectionService = {
  confirm: async (request: EnrollmentSelectionRequest) => (await apiClient.post<CheckoutOrderResponse>('/student/enrollment/confirm', request)).data,
}
export function useEnrollmentCatalogue() {
  const locale = useLocale()
  return useQuery({ queryKey: ['student', 'enrollment-catalogue', locale], queryFn: async () => (await apiClient.get<EnrollmentCatalogue>('/student/enrollment/catalogue', { headers: { 'Accept-Language': locale } })).data })
}
export function useEnrollmentSelection(request: EnrollmentSelectionRequest, enabled: boolean) {
  const locale = useLocale()
  return useQuery({ queryKey: ['student', 'enrollment-preview', locale, request], enabled, retry: false,
    queryFn: async () => (await apiClient.post<EnrollmentSelection>('/student/enrollment/preview', request, { headers: { 'Accept-Language': locale } })).data })
}
