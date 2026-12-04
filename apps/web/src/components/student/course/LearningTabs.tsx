'use client'

import { useState, type ReactNode } from 'react'
import { useTranslations } from 'next-intl'
import { Tabs, TabsList, TabsTrigger, TabsContent } from '@/components/ui/tabs'

export function LearningTabs({ courseContent, overview, resources, completion, showContentTab }: { courseContent: ReactNode; overview?: ReactNode; resources?: ReactNode; completion?: ReactNode; showContentTab: boolean }) {
  const t = useTranslations('learningView')
  const [selection,setSelection] = useState<string | null>(null)
  const value = selection === 'content' && !showContentTab ? 'overview' : selection ?? (showContentTab ? 'content' : 'overview')
  return <Tabs value={value} onValueChange={value => setSelection(String(value))} className='gap-0'>
    <div className='flex min-h-[52px] min-w-0 items-center border-y border-blue-100 bg-white px-2 sm:px-4'>
      <TabsList variant='line' aria-label={t('lessonNavigation')} className='h-[52px]! min-w-0 flex-1 justify-start gap-0 p-0'>
        {showContentTab && <TabsTrigger value='content' className='min-h-11 min-w-0 flex-[1.35] whitespace-normal rounded-none px-0.5 text-xs leading-4 text-[#1c3873] after:bg-[#1c3873] sm:flex-none sm:px-4 sm:text-sm'>{t('content')}</TabsTrigger>}
        {overview && <TabsTrigger value='overview' className='min-h-11 min-w-0 flex-1 whitespace-normal rounded-none px-0.5 text-xs leading-4 text-[#1c3873] after:bg-[#1c3873] sm:flex-none sm:px-4 sm:text-sm'>{t('overview')}</TabsTrigger>}
        {resources && <TabsTrigger value='resources' className='min-h-11 min-w-0 flex-1 whitespace-normal rounded-none px-0.5 text-xs leading-4 text-[#1c3873] after:bg-[#1c3873] sm:flex-none sm:px-4 sm:text-sm'>{t('resources')}</TabsTrigger>}
      </TabsList>
      {completion}
    </div>
    {showContentTab && <TabsContent value='content'><div className='h-[max(18rem,calc(100dvh-10.5rem-56.25vw))] min-h-0 lg:h-[65dvh]'>{courseContent}</div></TabsContent>}
    {overview && <TabsContent value='overview'>{overview}</TabsContent>}
    {resources && <TabsContent value='resources'>{resources}</TabsContent>}
  </Tabs>
}
