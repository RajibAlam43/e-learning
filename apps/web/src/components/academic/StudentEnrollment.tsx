'use client'

import { useTranslations } from 'next-intl'
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { StudentWaivers } from './StudentWaivers'
import { SemesterEnrollmentPanel } from './SemesterEnrollmentPanel'

export function StudentEnrollment({ tab, semesterId, courseTemplateId }: { tab?: string; semesterId?: string; courseTemplateId?: string }) {
  const t = useTranslations('enrollment')
  return <div className="mx-auto grid w-full max-w-6xl gap-6">
    <header><h1 className="font-heading text-2xl text-[#1c3873]">{t('title')}</h1><p className="mt-2 max-w-prose text-sm text-slate-600">{t('intro')}</p></header>
    <Tabs defaultValue={tab === 'waivers' || courseTemplateId ? 'waivers' : 'courses'}>
      <TabsList className="mb-4 group-data-horizontal/tabs:h-auto max-w-full flex-wrap gap-2 p-1"><TabsTrigger value="courses" className="h-auto min-h-11 px-3 py-2">{t('courseEnrollment')}</TabsTrigger><TabsTrigger value="waivers" className="h-auto min-h-11 px-3 py-2">{t('creditWaivers')}</TabsTrigger></TabsList>
      <TabsContent value="courses"><SemesterEnrollmentPanel initialSemesterId={semesterId} /></TabsContent>
      <TabsContent value="waivers"><StudentWaivers initialTemplateId={courseTemplateId} embedded /></TabsContent>
    </Tabs>
  </div>
}
