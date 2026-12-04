'use client'

import { staffErrorMessage } from '@/lib/staff-errors'
import { useState } from 'react'
import { ArrowUp, ArrowDown } from 'lucide-react'
import { toast } from 'sonner'
import { programErrorMessage } from '@/services/program-curriculum.service'
import { useAdminInstructors, useUpdateCollection } from '@/hooks/useAdmin'
import type { AdminCollectionDetail, AdminInstructorSummary } from '@/types'
export function FeaturedInstructorsEditor({ program }: { program: AdminCollectionDetail }) {
 const instructors = useAdminInstructors()
 const update = useUpdateCollection()
 const [ids, setIds] = useState<string[]>(program.featuredInstructors?.flatMap(i => i.id ? [i.id] : []) ?? [])
 const [chosen, setChosen] = useState('')
 const [error, setError] = useState('')
 const byId = new Map((instructors.data ?? []).map((i: AdminInstructorSummary) => [i.userId, i]))
 const available = (instructors.data ?? []).filter(i => i.userId && !ids.includes(i.userId))
 function move(index: number, delta: number) { const next = [...ids]; const current = next[index], target = next[index + delta]; if (!current || !target) return; next[index] = target; next[index + delta] = current; setIds(next) }
 async function submit(event: React.FormEvent) {
  event.preventDefault(); setError('')
  try { await update.mutateAsync({ id: program.collectionId!, data: { featuredInstructorIds: ids } }); toast.success('Featured instructors saved.') }
  catch (cause) {
      staffErrorMessage(cause)
 setError(programErrorMessage(cause, 'Unable to save featured instructors.')) }
 }
 return <form onSubmit={submit} className="grid gap-4 rounded-xl bg-white p-5 sm:p-6">
  <div><h2 className="font-heading text-xl text-[#1c3873]">Featured instructors</h2><p className="mt-2 max-w-prose text-sm text-slate-600">Shown as the instructor carousel on the public program page, in this order. Leave empty to hide the carousel.</p></div>
  {!ids.length && <p className="text-sm text-slate-600">No featured instructors yet.</p>}
  <ol className="divide-y divide-slate-200">{ids.map((id, index) => { const instructor = byId.get(id); return <li key={id} className="flex flex-wrap items-center justify-between gap-3 py-3">
   <div className="min-w-0"><p className="break-words font-medium">{index + 1}. {instructor?.fullName ?? instructor?.displayName ?? id}</p>{instructor?.headline && <p className="mt-1 text-sm text-slate-600">{instructor.headline}</p>}</div>
   <div className="flex items-center gap-2"><button type="button" disabled={index === 0} onClick={() => move(index, -1)} aria-label={`Move ${instructor?.fullName ?? id} up`} className="rounded-md border p-2.5 disabled:opacity-40"><ArrowUp className="h-4 w-4" /></button><button type="button" disabled={index === ids.length - 1} onClick={() => move(index, 1)} aria-label={`Move ${instructor?.fullName ?? id} down`} className="rounded-md border p-2.5 disabled:opacity-40"><ArrowDown className="h-4 w-4" /></button><button type="button" onClick={() => setIds(ids.filter(i => i !== id))} className="px-2 py-2 text-sm text-red-700">Remove<span className="sr-only"> {instructor?.fullName ?? id}</span></button></div>
  </li> })}</ol>
  <div className="flex flex-wrap items-end gap-3"><label className="grid min-w-0 flex-1 gap-1.5 text-sm font-medium">Add an instructor<select value={chosen} onChange={e => setChosen(e.target.value)} className="h-11 w-full min-w-0 rounded-md border bg-white px-3"><option value="">Select an instructor</option>{available.map(i => <option key={i.userId} value={i.userId}>{i.fullName ?? i.displayName}{i.isPublic === false ? ' · Not public' : ''}</option>)}</select></label><button type="button" disabled={!chosen} onClick={() => { setIds([...ids, chosen]); setChosen('') }} className="h-11 rounded-lg border px-4 text-sm text-[#1c3873] disabled:opacity-40">Add</button></div>
  {error && <p role="alert" className="text-sm text-red-700">{error}</p>}
  <div><button disabled={update.isPending} className="rounded-lg border px-4 py-2.5 text-sm text-[#1c3873] disabled:opacity-60">{update.isPending ? 'Saving…' : 'Save featured instructors'}</button></div>
 </form>
}
