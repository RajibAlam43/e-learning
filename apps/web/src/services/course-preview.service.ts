import { apiClient } from '@/lib/api-client'
import type { components } from '@/types/api'

const base = (id: string) => `/instructor/courses/${id}/student-preview`
export const coursePreviewService = {
  home: async (id: string) => (await apiClient.get<components['schemas']['StudentCourseHomeResponse']>(base(id))).data,
  lesson: async (id: string, lesson: string) => (await apiClient.get<components['schemas']['LessonContentResponse']>(`${base(id)}/lessons/${lesson}`)).data,
  playback: async (id: string, lesson: string) => (await apiClient.get<components['schemas']['MediaPlaybackResponse']>(`${base(id)}/lessons/${lesson}/playback`)).data,
  quiz: async (id: string, quiz: string) => (await apiClient.get<components['schemas']['QuizQuestionsResponse']>(`${base(id)}/quizzes/${quiz}`)).data,
}
