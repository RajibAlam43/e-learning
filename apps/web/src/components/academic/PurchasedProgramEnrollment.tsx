'use client'

import { useState } from 'react'
import { useTranslations } from 'next-intl'
import { useStudentCollections } from '@/hooks/useStudentDashboard'
import { StudentProgramCurriculum } from './StudentProgramCurriculum'

export function PurchasedProgramEnrollment({ initialProgramId }: { initialProgramId?: string }) {
  const t = useTranslations('purchase')
  const programs = useStudentCollections()
  const [chosen, setChosen] = useState(initialProgramId)
  const owned = (programs.data ?? []).filter(program => program.programAccessActive)
  const selected = owned.find(program => program.collectionId === chosen) ?? owned[0]
  if (programs.isPending) return <p role="status">{t('loading')}</p>
  if (!selected) return <p className="text-sm text-[#5e5f5c]">{t('noPurchasedProgram')}</p>
  return <div className="grid gap-5">
    {owned.length > 1 ? <label className="grid max-w-sm gap-2 text-sm text-[#1c3873]">{t('chooseProgram')}<select value={selected.collectionId} onChange={event => setChosen(event.target.value)} className="h-10 rounded-md border border-[#d4d4d4] bg-white px-3">{owned.map(program => <option key={program.collectionId} value={program.collectionId}>{program.collectionName}</option>)}</select></label> : <h2 className="font-heading text-xl text-[#1c3873]">{selected.collectionName}</h2>}
    <StudentProgramCurriculum key={selected.collectionId} id={selected.collectionId!} slug={selected.collectionSlug} />
  </div>
}
