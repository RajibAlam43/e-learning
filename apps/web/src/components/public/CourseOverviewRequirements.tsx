'use client'

import Link from 'next/link'
import { useTranslations } from 'next-intl'

interface PrerequisiteCourse {
  id?: string
  title?: string
  slug?: string | null
}

interface CourseOverviewRequirementsProps {
  description?: string
  prerequisiteCourses?: PrerequisiteCourse[]
}

export function CourseOverviewRequirements({
  description,
  prerequisiteCourses,
}: CourseOverviewRequirementsProps) {
  const t = useTranslations('courses.detail')
  const safePrerequisites = prerequisiteCourses ?? []
  const hasContent = description || safePrerequisites.length > 0

  if (!hasContent) return null

  return (
    <section
      className="w-full"
      aria-labelledby="overview-heading"
    >
      <div className="container mx-auto flex items-start gap-20 px-5 pb-10 max-[750px]:flex-col max-[750px]:gap-6 opacity-0 animate-fade-in-up">
        {/* Overview */}
        {description && (
          <div className="flex flex-1 flex-col items-start gap-6">
            <h2
              id="overview-heading"
              className="mt-[-1px] text-[36px] font-normal leading-[44px] tracking-[0px] text-[#1c3873] font-heading whitespace-nowrap max-[450px]:text-[28px] max-[450px]:leading-[34px]"
            >
              {t('overview.title')}
            </h2>
            <p className="flex w-full items-center text-base font-normal leading-6 tracking-[0px] text-[#5e5f5c] font-sans">
              {description}
            </p>
          </div>
        )}

        {/* Course Prerequisites */}
        {safePrerequisites.length > 0 && (
          <div className="flex flex-1 flex-col items-start gap-6">
            <h2 className="mt-[-1px] text-[36px] font-normal leading-[44px] tracking-[0px] text-[#1c3873] font-heading whitespace-nowrap max-[450px]:text-[28px] max-[450px]:leading-[34px]">
              {t('prerequisitesTitle.title')}
            </h2>
            <ul className="flex w-full flex-col items-start gap-2 self-stretch list-disc pl-5">
              {safePrerequisites.map((course, i) => (
                <li
                  key={course.id ?? course.title}
                  className="self-stretch text-base font-normal leading-6 tracking-[0px] font-sans pl-1"
                  style={{ animationDelay: `${i * 60}ms` }}
                >
                  {course.slug ? (
                    <Link href={`/courses/${course.slug}`} className="text-[#5e5f5c] underline decoration-[#d6d3cb] underline-offset-4 transition-colors duration-200 hover:text-[#1c3873] hover:decoration-[#1c3873]">
                      {course.title}
                    </Link>
                  ) : (
                    <span className="text-[#5e5f5c]">{course.title}</span>
                  )}
                </li>
              ))}
            </ul>
          </div>
        )}
      </div>
    </section>
  )
}
