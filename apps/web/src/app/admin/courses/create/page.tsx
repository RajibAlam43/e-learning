'use client'

import { staffErrorMessage } from '@/lib/staff-errors'

import { useState, useEffect } from 'react'
import { useRouter } from 'next/navigation'
import { useForm, useWatch, type FieldPath } from 'react-hook-form'
import { zodResolver } from '@hookform/resolvers/zod'
import { toast } from 'sonner'
import { ArrowLeft } from 'lucide-react'
import Link from 'next/link'
import { Button } from '@/components/ui/button'
import { useCreateCourse, useAdminCategories, useAdminBlueprints } from '@/hooks/useAdmin'
import { ROUTES } from '@/constants/routes'
import { getYouTubeVideoId } from '@/lib/video-embed'

import { courseSchema, type CourseFormValues } from '@/lib/course-create-schema'
import { RequiredCoursePicker } from '@/components/admin/course/RequiredCoursePicker'
import { CreateCourseFields } from '@/components/admin/course/CreateCourseFields'

function generateSlug(title: string): string {
  return title
    .toLowerCase()
    .replace(/[^a-z0-9\s-]/g, '')
    .replace(/\s+/g, '-')
    .replace(/-+/g, '-')
    .replace(/^-|-$/g, '')
}

export default function CourseCreatePage() {
  const router = useRouter()
  const createCourse = useCreateCourse()
  const categories = useAdminCategories()
  const [submitError, setSubmitError] = useState('')
  const [requiredCourses, setRequiredCourses] = useState<string[]>([])

  const {
    register,
    handleSubmit,
    control,
    setValue,
    setError,
    clearErrors,
    formState: { errors, isDirty },
  } = useForm<CourseFormValues>({
    resolver: zodResolver(courseSchema),
    defaultValues: {
      credits: 3,
      semesterId: '',
      title: '',
      slug: '',


      level: 'BEGINNER',
      language: 'BN',
      studyMode: 'COHORT_BASED',
      lessonCount: 0,
      videoCount: 0,
      quizCount: 0,
      liveSessionCount: 0,
      recordedHoursCount: 0,


      categoryIds: [],
    },
  })

  const titleEn = useWatch({ control, name: 'titleEn' })
  const titleBn = useWatch({ control, name: 'title' })
  const isFree = useWatch({ control, name: 'isFree' })
  const mode = useWatch({ control, name: 'studyMode' })
  useEffect(() => {
    for (const field of ['priceBdt', 'isFree', 'accessDurationDays'] as const) setValue(field, undefined)
  }, [mode, setValue])

  // Auto-generate slug from whichever title field is filled.
  // English is primary now, so prefer it; fall back to Bangla.
  useEffect(() => {
    const source = titleEn || titleBn
    if (source) {
      setValue('slug', generateSlug(source))
    }
  }, [titleEn, titleBn, setValue])

  // ─── Slug uniqueness check ───
  // Debounce the slug, then query the public endpoint to see if a course
  // with that slug already exists. If it does, set an inline form error.
  const slugValue = useWatch({ control, name: 'slug' })
  const [debouncedSlug, setDebouncedSlug] = useState('')

  useEffect(() => {
    const t = setTimeout(() => setDebouncedSlug(slugValue?.trim() ?? ''), 400)
    return () => clearTimeout(t)
  }, [slugValue])

  // useCourse hits GET /public/courses/{slug} — returns data if slug exists.
  // Only check when slug is non-empty and at least 3 chars (avoid noise).
  const blueprintList = useAdminBlueprints()
  const slugCheck = { isLoading: blueprintList.isLoading, isError: blueprintList.isError, data: blueprintList.data?.find(course => course.slug === debouncedSlug) }

  useEffect(() => {
    if (!debouncedSlug) return
    if (slugCheck.isLoading) return
    if (slugCheck.isError) {
      setError('slug', { type: 'manual', message: 'Unable to check course slugs. Reload and try again.' })
      return
    }
    if (slugCheck.data) {
      // A course with this slug already exists
      setError('slug', {
        type: 'manual',
        message: 'This slug is already in use. Try a different one.',
      })
    }
  }, [debouncedSlug, slugCheck.data, slugCheck.isLoading, slugCheck.isError, setError, clearErrors])

  useEffect(() => {
    if (isFree) {
      setValue('priceBdt', 0)
    }
  }, [isFree, setValue])

  // Unsaved changes warning — prompts user before navigating away or closing
  // the tab while the form has unsaved (dirty) data.
  useEffect(() => {
    if (!isDirty) return
    const handler = (e: BeforeUnloadEvent) => {
      e.preventDefault()
      e.returnValue = ''
    }
    window.addEventListener('beforeunload', handler)
    return () => window.removeEventListener('beforeunload', handler)
  }, [isDirty])

  async function onSubmit(values: CourseFormValues) {
    try {
      setSubmitError('')
      const splitLines = (text?: string) =>
        text
          ? text
              .split('\n')
              .map((l) => l.trim())
              .filter(Boolean)
          : undefined

      const result = await createCourse.mutateAsync({
        // API requires `title` — if Bangla is empty, send English so the field
        // is never blank. The backend stores both separately.
        title: values.title,
        titleEn: values.titleEn,
        slug: values.slug,
        // thumbnailObjectKey comes from the R2 upload flow (ThumbnailUploader).
        thumbnailObjectKey: values.thumbnailObjectKey || undefined,
        video: values.videoUrl
          ? { provider: 'YOUTUBE', sourceId: getYouTubeVideoId(values.videoUrl)! }
          : undefined,
        shortDescription: values.shortDescription || undefined,
        shortDescriptionEn: values.shortDescriptionEn || undefined,
        description: values.description || undefined,
        descriptionEn: values.descriptionEn || undefined,
        priceBdt: mode === 'SELF_PACED' ? values.priceBdt : undefined,
        isFree: mode === 'SELF_PACED' ? values.isFree : undefined,
        level: values.level,
        language: values.language,
        studyMode: values.studyMode,
        lessonCount: values.lessonCount,
        videoCount: values.videoCount,
        quizCount: values.quizCount,
        liveSessionCount: values.liveSessionCount,
        recordedHoursCount: values.recordedHoursCount,
        credits: values.credits ?? 3,
        estimatedDurationMinutes: values.estimatedDurationMinutes || undefined,
        accessDurationDays: mode === 'SELF_PACED' ? values.accessDurationDays || undefined : undefined,
        courseOutcomes: splitLines(values.courseOutcomes),
        courseOutcomesEn: splitLines(values.courseOutcomesEn),
        requirements: splitLines(values.requirements),
        requirementsEn: splitLines(values.requirementsEn),
        highlights: splitLines(values.highlights),
        highlightsEn: splitLines(values.highlightsEn),
        targetAudience: values.targetAudience || undefined,
        targetAudienceEn: values.targetAudienceEn || undefined,
        prerequisites: values.prerequisites || undefined,
        prerequisitesEn: values.prerequisitesEn || undefined,
        categoryIds: values.categoryIds,
        prerequisiteCourseIds: requiredCourses,
      })

      toast.success('Course created successfully')
      const id = (result as { courseId?: string })?.courseId
      if (id) {
        router.push(result.blueprint ? `/admin/course-blueprints/${id}` : ROUTES.admin.courseDetail(id))
      } else {
        router.push(ROUTES.admin.courses)
      }
    } catch (err) {
      staffErrorMessage(err)

      const e = err as import('@/types').ApiError
      for (const field of e?.fields ?? []) setError(field.field as FieldPath<CourseFormValues>, { type: 'server', message: field.message })
      const msg = e?.message || 'Failed to create course'
      setSubmitError(msg)
      toast.error(msg)

    }
  }

  return (
    <div className="mx-auto flex w-[900px] max-w-full flex-col gap-6 pb-10">
      <div className="flex items-center gap-3">
        <Link href={ROUTES.admin.courses}>
          <Button variant="ghost" size="icon">
            <ArrowLeft className="h-5 w-5" />
          </Button>
        </Link>
        <h1 className="font-heading text-2xl font-semibold text-[#1c3873]">
          Create Course
        </h1>
      </div>

      <form
        onSubmit={handleSubmit(onSubmit)}
        className="flex flex-col gap-6 rounded-2xl bg-white p-6 shadow-[0px_2px_6px_rgba(16,24,40,0.06)]"
      >
        {submitError && <div role="alert" className="rounded-md border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-800">{submitError}</div>}
        <CreateCourseFields register={register} control={control} errors={errors}
          categories={categories} isFree={isFree}
          slugHint={slugCheck.isLoading && debouncedSlug ? 'Checking availability…'
            : !errors.slug && !slugCheck.isError && debouncedSlug && !slugCheck.data && !slugCheck.isLoading
              ? '✓ Slug is available' : undefined} />

        <RequiredCoursePicker courses={blueprintList.data ?? []} selected={requiredCourses} onChange={setRequiredCourses} loading={blueprintList.isLoading} error={blueprintList.isError} retry={() => void blueprintList.refetch()} />

        <div className="flex justify-end gap-3 border-t border-[#f0f0f0] pt-4">
          <Link href={ROUTES.admin.courses}>
            <Button variant="outline" type="button">
              Cancel
            </Button>
          </Link>
          <Button
            type="submit"
            disabled={createCourse.isPending}
            className="btn-blue-gradient text-white"
          >
            {createCourse.isPending ? 'Creating...' : 'Create Course'}
          </Button>
        </div>
      </form>
    </div>
  )
}
