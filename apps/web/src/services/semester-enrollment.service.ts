'use client'

import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { apiClient } from '@/lib/api-client'
import type { Semester } from './academic.service'
import type { components } from '@/types/api'

export interface SemesterRegistration {
  registrationId: string; courseTemplateId: string; courseId: string; title: string; slug: string
  credits: number; status: 'ACTIVE' | 'WITHDRAWN'; registeredAt: string; accessExpiresAt?: string
  withdrawnAt?: string; registeredBy?: string; withdrawnBy?: string; withdrawalReason?: string
}
export interface SemesterEnrollment {
  enrollmentId: string; semester: Semester; status: string; active: boolean
  creditLimit: number; selectedCount: number; selectedCredits: number; remainingCredits: number; canChangeSelections: boolean
  enrolledAt: string; preferredProgramId?: string; registrations: SemesterRegistration[]
}
export interface SemesterCourse {
  courseId: string; courseTemplateId: string; title: string; slug: string; thumbnailUrl?: string
  studyMode: 'COHORT_BASED' | 'SELF_PACED'; credits: number; timezone?: string
  instructorNames: string[]; classTimes: { startsAt: string; endsAt?: string }[]
  selected: boolean; available: boolean; unavailableReason?: string
}

export const semesterEnrollmentService = {
  list: async () => (await apiClient.get<Semester[]>('/public/semesters')).data,
  catalogue: async (id: string) => (await apiClient.get<SemesterCourse[]>(`/public/semesters/${id}/courses`)).data,
  mine: async (userId?: string) => (await apiClient.get<SemesterEnrollment[]>(userId ? `/admin/students/${userId}/semesters` : '/student/semesters')).data,
  courses: async (id: string, userId?: string) => (await apiClient.get<SemesterCourse[]>(userId ? `/admin/students/${userId}/semesters/${id}/courses` : `/student/semesters/${id}/courses`)).data,
  order: async (id: string) => (await apiClient.post<components['schemas']['CheckoutOrderResponse']>(`/student/semesters/${id}/orders`)).data,
}
export function usePublicSemesters() {
  return useQuery({ queryKey: ['public', 'semesters'], queryFn: semesterEnrollmentService.list })
}
export function useSemesterCatalogue(id?: string) {
  return useQuery({ queryKey: ['public', 'semester-courses', id], enabled: !!id, queryFn: () => semesterEnrollmentService.catalogue(id!) })
}
export function useSemesterEnrollments(userId?: string, enabled = true) {
  return useQuery({ queryKey: [userId ? 'admin' : 'student', 'semester-enrollments', userId], enabled, queryFn: () => semesterEnrollmentService.mine(userId) })
}
export function useSemesterCourses(id?: string, userId?: string) {
  return useQuery({ queryKey: [userId ? 'admin' : 'student', 'semester-courses', userId, id], enabled: !!id, queryFn: () => semesterEnrollmentService.courses(id!, userId) })
}
export function useChangeSemesterCourse(userId?: string) {
  const client = useQueryClient()
  return useMutation({
    mutationFn: async ({ semesterId, courseId, registrationId, reason }: { semesterId: string; courseId?: string; registrationId?: string; reason?: string }) => {
      const base = userId ? `/admin/students/${userId}/semesters/${semesterId}/registrations` : `/student/semesters/${semesterId}/registrations`
      return registrationId ? (await apiClient.delete<SemesterEnrollment>(`${base}/${registrationId}`, { data: userId ? { reason } : undefined })).data
        : (await apiClient.post<SemesterEnrollment>(base, { courseId, reason })).data
    },
    onSuccess: async () => {
      await Promise.all([client.invalidateQueries({ queryKey: ['student'] }), client.invalidateQueries({ queryKey: ['admin'] }), client.invalidateQueries({ queryKey: ['public', 'semester-courses'] })])
    },
  })
}
