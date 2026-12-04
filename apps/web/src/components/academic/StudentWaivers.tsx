'use client'
import { useRef, useState } from 'react'
import { useCreateWaiver, useWaiverCourses, useWaivers } from '@/services/prerequisite.service'
import { WaiverHistory } from './WaiverHistory'
import { toast } from 'sonner'
import { useTranslations } from 'next-intl'
export function StudentWaivers({ initialTemplateId = '', embedded = false }: { initialTemplateId?: string; embedded?: boolean }) {
 const t = useTranslations('creditWaiverForm')
 const courses = useWaiverCourses()
 const [page, setPage] = useState(0)
 const history = useWaivers(false, 'PENDING', page)
 const create = useCreateWaiver()
 const [templateId, setTemplateId] = useState(initialTemplateId)
 const [reason, setReason] = useState('')
 const [file, setFile] = useState<File>()
 const [error, setError] = useState('')
 const input = useRef<HTMLInputElement>(null)
 async function submit(event: React.FormEvent) {
  event.preventDefault(); setError('')
  if (file && (file.size > 10485760 || file.size < 1 || !['application/pdf', 'image/jpeg', 'image/png'].includes(file.type))) { setError(t('fileError')); return }
  try { await create.mutateAsync({ courseTemplateId: templateId, reason: reason.trim(), file }); setReason(''); setFile(undefined); if (input.current) input.current.value = ''; setPage(0); toast.success(t('submitted')) }
  catch (cause) { setError(cause instanceof Error ? cause.message : t('submitError')) }
 }
 return <div className="mx-auto flex max-w-4xl flex-col gap-6">
  <div>{embedded ? <h2 className="font-heading text-xl text-[#1c3873]">{t('title')}</h2> : <h1 className="font-heading text-2xl text-[#1c3873]">{t('title')}</h1>}<p className="mt-2 max-w-prose text-sm text-slate-600">{t('intro')}</p></div>
  <form onSubmit={submit} className="grid gap-4 rounded-xl bg-white p-5 sm:p-6">
   <h2 className="font-heading text-xl text-[#1c3873]">{t('request')}</h2>
   {courses.isError ? <p role="alert" className="text-sm text-red-700">{t('loadCoursesError')}<button type="button" onClick={() => courses.refetch()} className="underline">{t('retry')}</button></p> : <label className="grid gap-1.5 text-sm font-medium">{t('course')}<select required disabled={courses.isLoading} value={templateId} onChange={e => setTemplateId(e.target.value)} className="h-11 w-full min-w-0 rounded-md border bg-white px-3"><option value="">{courses.isLoading ? t('loadingCourses') : t('chooseCourse')}</option>{courses.data?.map(c => <option key={c.courseTemplateId} value={c.courseTemplateId}>{t('courseOption', { title: c.title ?? '', credits: c.credits ?? 0 })}</option>)}</select></label>}
   <label className="grid gap-1.5 text-sm font-medium">{t('reason')}<textarea required maxLength={5000} value={reason} onChange={e => setReason(e.target.value)} rows={4} placeholder={t('reasonHint')} className="w-full rounded-md border p-3" /></label>
   <label className="grid gap-1.5 text-sm font-medium">{t('file')}<input ref={input} type="file" accept="application/pdf,image/jpeg,image/png" onChange={e => setFile(e.target.files?.[0])} className="w-full min-w-0 rounded-md border p-2" /><span className="font-normal text-slate-600">{t('fileHelp')}</span></label>
   {error && <p role="alert" className="text-sm text-red-700">{error}</p>}
   <button disabled={create.isPending || !courses.data?.length} className="justify-self-start rounded-lg bg-[#1c3873] px-4 py-2.5 text-sm font-semibold text-white disabled:opacity-60">{create.isPending ? t('submitting') : t('submit')}</button>
  </form>
  <section className="min-w-0 rounded-xl bg-white p-5 sm:p-6"><h2 className="font-heading text-xl text-[#1c3873]">{t('history')}</h2>
   {history.isLoading ? <p role="status" className="mt-4">{t('loadingHistory')}</p> : history.isError ? <p role="alert" className="mt-4 text-red-700">{t('loadHistoryError')}<button onClick={() => history.refetch()} className="underline">{t('retry')}</button></p> : !history.data?.length ? <p className="mt-4 text-sm text-slate-600">{t('empty')}</p> : <WaiverHistory items={history.data} />}
   <div className="mt-4 flex gap-3"><button disabled={page === 0 || history.isFetching} onClick={() => setPage(page - 1)} className="rounded-lg border px-4 py-2 text-sm disabled:opacity-40">{t('previous')}</button><button disabled={(history.data?.length ?? 0) < 50 || history.isFetching} onClick={() => setPage(page + 1)} className="rounded-lg border px-4 py-2 text-sm disabled:opacity-40">{t('next')}</button></div>
  </section>
 </div>
}
