'use client'

import { useTranslations } from 'next-intl'
import { Tabs, TabsContent, TabsList, TabsTrigger } from '@/components/ui/tabs'
import { StudentWaivers } from './StudentWaivers'
import { GuidedEnrollment } from './GuidedEnrollment'
import { useStudentCollections } from '@/hooks/useStudentDashboard'
import { PurchasedProgramEnrollment } from './PurchasedProgramEnrollment'
import { EnrollmentCoursePicker } from './EnrollmentCoursePicker'

export function StudentEnrollment({ tab, semesterId, courseTemplateId, programId }: { tab?: string; semesterId?: string; courseTemplateId?: string; programId?: string }) {
  const t = useTranslations('enrollment')
  const tp = useTranslations('purchase')
  const programs = useStudentCollections()
  const hasPaidProgram = programs.data?.some(program => program.programAccessActive)
  if (programs.isPending) return <p role="status">{tp('loading')}</p>
  return <div className="mx-auto grid w-full max-w-6xl gap-6">
    <header><h1 className="font-heading text-2xl text-[#1c3873]">{t('title')}</h1></header>
    <Tabs defaultValue={tab === 'waivers' || courseTemplateId ? 'waivers' : tab === 'courses' || tab === 'manual' || tab === 'self' ? 'courses' : tab === 'program' && hasPaidProgram ? 'program' : !tab && hasPaidProgram ? 'program' : 'guided'}>
      <TabsList className="mb-4 group-data-horizontal/tabs:h-auto max-w-full flex-wrap gap-2 p-1"><TabsTrigger value="guided" className="h-auto min-h-11 px-3 py-2">{tp('semesterEnroll')}</TabsTrigger>{hasPaidProgram && <TabsTrigger value="program" className="h-auto min-h-11 px-3 py-2">{tp('programEnroll')}</TabsTrigger>}<TabsTrigger value="courses" className="h-auto min-h-11 px-3 py-2">{tp('selfEnroll')}</TabsTrigger><TabsTrigger value="waivers" className="h-auto min-h-11 px-3 py-2">{t('creditWaivers')}</TabsTrigger></TabsList>
      <TabsContent value="guided"><GuidedEnrollment initialSemesterId={semesterId} initialProgramId={programId} /></TabsContent>
      {hasPaidProgram && <TabsContent value="program"><PurchasedProgramEnrollment initialProgramId={programId} /></TabsContent>}
      <TabsContent value="courses"><EnrollmentCoursePicker semesterMode={false} initialSemesterId={semesterId} initialProgramId={programId} /></TabsContent>
      <TabsContent value="waivers"><StudentWaivers initialTemplateId={courseTemplateId} embedded /></TabsContent>
    </Tabs>
  </div>
}
