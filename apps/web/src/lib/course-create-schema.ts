import { z } from 'zod'
import { getYouTubeVideoId } from '@/lib/video-embed'

export const courseSchema = z.object({
  credits: z.number().positive('Credits must be a positive number')
    .multipleOf(0.5, 'Credits must be in increments of 0.5'),
  semesterId: z.string().optional(),
  title: z.string().min(1, 'Bangla title is required'),
  titleEn: z.string().optional(),
  slug: z.string().min(1, 'Slug is required'),
  thumbnailObjectKey: z.string().optional(),
  videoUrl: z.string().optional().refine((value) => !value || Boolean(getYouTubeVideoId(value)), 'Enter a valid YouTube URL or 11-character video ID'),
  shortDescription: z.string().optional(),
  shortDescriptionEn: z.string().optional(),
  description: z.string().optional(),
  descriptionEn: z.string().optional(),
  priceBdt: z.number().min(0, 'Price must be 0 or more').optional(),
  isFree: z.boolean().optional(),
  level: z.enum(['BEGINNER', 'INTERMEDIATE', 'ADVANCED']),
  language: z.enum(['BN', 'EN']),
  studyMode: z.enum(['COHORT_BASED', 'SELF_PACED']),
  lessonCount: z.number().int().min(0).max(2147483647),
  videoCount: z.number().int().min(0).max(2147483647),
  quizCount: z.number().int().min(0).max(2147483647),
  liveSessionCount: z.number().int().min(0).max(2147483647),
  recordedHoursCount: z.number().int().min(0).max(2147483647),
  estimatedDurationMinutes: z.number().int().min(0).optional(),
  timezone: z.string().optional(),
  enrollmentStartsAt: z.string().optional(),
  enrollmentEndsAt: z.string().optional(),
  startsAt: z.string().optional(),
  endsAt: z.string().optional(),
  capacity: z.number().int().min(0).optional(),
  accessDurationDays: z.number().int().min(0, 'Access duration cannot be negative').optional(),
  courseOutcomes: z.string().optional(),
  courseOutcomesEn: z.string().optional(),
  requirements: z.string().optional(),
  requirementsEn: z.string().optional(),
  highlights: z.string().optional(),
  highlightsEn: z.string().optional(),
  targetAudience: z.string().optional(),
  targetAudienceEn: z.string().optional(),
  prerequisites: z.string().optional(),
  prerequisitesEn: z.string().optional(),
  categoryIds: z.array(z.string()).min(1, 'Select at least one category'),
}).superRefine((values, context) => {
  for (const field of ['semesterId', 'timezone', 'enrollmentStartsAt', 'enrollmentEndsAt', 'startsAt', 'endsAt', 'capacity'] as const) {
    if (values[field] !== undefined && values[field] !== '') context.addIssue({ code: 'custom', path: [field], message: 'Configure this when creating a cohort offering.' })
  }
  if (values.studyMode === 'COHORT_BASED') {
    for (const field of ['priceBdt', 'isFree', 'accessDurationDays'] as const) {
      if (values[field] !== undefined) context.addIssue({ code: 'custom', path: [field], message: 'This setting belongs to the offering, not the blueprint.' })
    }
  } else if (values.isFree && values.priceBdt) context.addIssue({ code: 'custom', path: ['priceBdt'], message: 'A free course must have a zero price.' })
})

export type CourseFormValues = z.infer<typeof courseSchema>
