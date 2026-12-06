'use client'

import { useTranslations } from 'next-intl'
import { X } from 'lucide-react'
import { LessonResourceReader } from './LessonResourceReader'
import type { components } from '@/types/api'

export type LessonResource = components['schemas']['LessonResourceResponse']

export function LessonResourcePanel({ resource, onClose, onRefresh }: { resource: LessonResource; onClose: () => void; onRefresh?: () => void }) {
  const t = useTranslations('lessonReader')
  return <section aria-label={t('resourcePreview')} className='min-w-0 rounded-xl border border-blue-100 bg-white'>
    <header className='flex min-h-12 items-center justify-between gap-2 px-3'>
      <h2 className='truncate text-sm font-semibold text-[#1c3873]'>{resource.title || t('untitled')}</h2>
      <button type='button' onClick={onClose} aria-label={t('closePreview')} title={t('closePreview')} className='flex h-11 w-11 shrink-0 items-center justify-center rounded-lg bg-red-50 text-red-700 hover:bg-red-100 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-red-700'><X className='h-5 w-5' aria-hidden /></button>
    </header>
    <LessonResourceReader key={resource.resourceId} resources={[resource]} onRefresh={onRefresh} />
  </section>
}
