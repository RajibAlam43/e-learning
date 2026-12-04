'use client'

import { staffErrorMessage } from '@/lib/staff-errors'
import { useState } from 'react'
import { programErrorMessage } from '@/services/program-curriculum.service'
import Link from 'next/link'
import { useParams } from 'next/navigation'
import { useAdminCollection, useAdminBlueprints, usePublishCollection, useUnpublishCollection } from '@/hooks/useAdmin'
import { AdminPageHeader } from '@/components/admin/shared/AdminPageHeader'
import { ProgramCurriculumEditor } from '@/components/admin/program/ProgramCurriculumEditor'
import { FeaturedInstructorsEditor } from '@/components/admin/program/FeaturedInstructorsEditor'
import { ProgramDetailsForm } from '@/components/admin/program/ProgramDetailsForm'
const COLLECTION_TYPE_LABELS: Record<string, string> = { PACK: 'Pack', TRACK: 'Certificate', DIPLOMA: 'Diploma', DEGREE: 'Degree' }
export default function ProgramPage() {
 const { id } = useParams<{ id: string }>()
 const query = useAdminCollection(id)
 const courses = useAdminBlueprints()
 const publish = usePublishCollection()
 const unpublish = useUnpublishCollection()
 const [error, setError] = useState('')
 async function toggle() { setError(''); try { if (query.data?.status === 'PUBLISHED') await unpublish.mutateAsync(id); else await publish.mutateAsync(id); await query.refetch() } catch (cause) {
      staffErrorMessage(cause)
 setError(programErrorMessage(cause, 'Unable to change publication status.')) } }
 if (query.isLoading || courses.isLoading) return <p role="status" className="p-6">Loading program…</p>
 if (query.isError || courses.isError || !query.data) return <div role="alert" className="p-6">Unable to load the program. <button onClick={() => { void query.refetch(); void courses.refetch() }} className="underline">Retry</button></div>
 const item = query.data
 return <div className="mx-auto flex max-w-5xl flex-col gap-6"><Link href="/admin/programs" className="text-sm text-[#1c3873] underline underline-offset-4">Back to programs</Link><AdminPageHeader title={item.title ?? 'Program'} description={`${COLLECTION_TYPE_LABELS[item.collectionType ?? ''] ?? item.collectionType} · ${item.status}`} action={<button onClick={toggle} disabled={publish.isPending || unpublish.isPending} className="rounded-lg border bg-white px-4 py-2.5 text-sm text-[#1c3873] disabled:opacity-60">{item.status === 'PUBLISHED' ? 'Unpublish program' : 'Publish program'}</button>} />{error && <p role="alert" className="text-sm text-red-700">{error}</p>}<ProgramDetailsForm key={item.collectionId} item={item} /><FeaturedInstructorsEditor key={`${item.collectionId}-instructors`} program={item} /><ProgramCurriculumEditor key={`${id}-${item.programRequirements?.requiredCredits == null ? 'legacy' : 'credit'}`} program={item} courses={courses.data ?? []} /></div>
}
