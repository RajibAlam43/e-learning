import { apiClient } from '@/lib/api-client'
import type { WeeklyClassTime } from '@/components/admin/course/CourseTimetableEditor'

export interface GuidedRequest { semesterId: string; programId: string; expectedCourseIds?: string[]; selectedCourseIds?: string[] }
export interface GuidedOffering { courseId: string; timezone?: string; weeklyTimetable: WeeklyClassTime[] }
export interface GuidedPlan {
  semesterId: string; programId: string; programTitle: string; creditLimit: number
  usedCredits: number; assignedCredits: number; plannedCredits: number; remainingCredits: number; enrolled: boolean
  courses: { courseId: string; courseTemplateId: string; title: string; slug: string; credits: number; curriculumSemester: number; timezone?: string; weeklyTimetable: WeeklyClassTime[]; offerings: GuidedOffering[] }[]
  skipped: { courseTemplateId: string; title: string; curriculumSemester: number; reason: string }[]
}
export const guidedEnrollmentService = {
  preview: async (request: GuidedRequest) => (await apiClient.post<GuidedPlan>('/student/enrollment/guided/preview', request)).data,
  confirm: async (request: GuidedRequest) => (await apiClient.post<GuidedPlan>('/student/enrollment/guided/confirm', request)).data,
}
