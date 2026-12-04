'use client'

import Link from 'next/link'
import { useTranslations } from 'next-intl'
import { ArrowLeft, Eye } from 'lucide-react'
import CourseLearningView from './CourseLearningView'
import { StudentPreviewContext } from './StudentPreviewContext'

export default function CourseStudentPreview({ courseId, basePath, blueprint = false }: { courseId: string; basePath: string; blueprint?: boolean }) {
  const t = useTranslations('privateUi')
  const backHref = `${basePath}/${courseId}`
  return (
    <StudentPreviewContext.Provider value={{ route: `${backHref}/preview` }}>
      <div className='mx-auto flex w-full min-w-0 max-w-[1440px] flex-col gap-6'>
        <Link href={backHref} className='inline-flex min-h-11 w-fit items-center gap-2 text-sm font-medium text-[#1c3873]'>
          <ArrowLeft className='h-4 w-4' aria-hidden />
          {blueprint ? t('backToBlueprint') : t('backToCourseManagement')}
        </Link>
        <aside className='rounded-xl bg-blue-50 p-4 text-[#1c3873]'>
          <p className='flex items-center gap-2 font-semibold'>
            <Eye className='h-5 w-5 shrink-0' aria-hidden />
            {blueprint ? t('blueprintPreview') : t('studentPreview')}
          </p>
          <p className='mt-2 max-w-3xl text-sm leading-6'>{blueprint ? t('blueprintPreviewNotice') : t('studentPreviewNotice')}</p>
        </aside>
        <section aria-label={blueprint ? t('blueprintPreview') : t('studentPreview')} className='min-w-0 rounded-2xl border-2 border-blue-500'>
          <div className='p-4 sm:p-5'>
            <CourseLearningView courseId={courseId} />
          </div>
        </section>
      </div>
    </StudentPreviewContext.Provider>
  )
}
