'use client'

import { staffErrorMessage } from '@/lib/staff-errors'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useTranslations } from 'next-intl'
import { toast } from 'sonner'
import { apiClient } from '@/lib/api-client'
import type { components } from '@/types/api'
type Blueprint = components['schemas']['CourseBlueprintResponse']
export function CourseBlueprintPanel({ courseId }: { courseId: string }) {
  const t = useTranslations('courseManagement')
  const cache = useQueryClient()
  const query = useQuery({ queryKey: ['admin', 'blueprint', courseId], queryFn: async () => (await apiClient.get<Blueprint>(`/admin/courses/${courseId}/blueprint`)).data })
  const save = useMutation({ mutationFn: async () => (await apiClient.put<Blueprint>(`/admin/courses/${courseId}/blueprint`)).data, onSuccess: () => { void cache.invalidateQueries({ queryKey: ['admin', 'blueprint'] }); void cache.invalidateQueries({ queryKey: ['public', 'collection'] }); void cache.invalidateQueries({ queryKey: ['programs'] }) } })
  async function update() { if (!window.confirm(t('blueprintConfirm'))) return; try { await save.mutateAsync(); toast.success(t('blueprintSaved')) } catch (cause) {
      staffErrorMessage(cause)
 toast.error(cause instanceof Error ? cause.message : t('blueprintError')) } }
  return <section className="grid gap-5 rounded-xl bg-white p-5 sm:p-6"><div><h2 className="font-heading text-xl font-semibold text-[#1c3873]">{t('blueprint')}</h2><p className="mt-2 max-w-3xl text-sm leading-6 text-slate-600">{t('blueprintNote')}</p></div>
    {query.isLoading ? <p role="status">Loading…</p> : query.isError ? <p role="alert">{t('blueprintError')} <button type="button" onClick={() => query.refetch()} className="underline">{t('retry')}</button></p> : query.data && <><h3 className="font-semibold text-slate-800">{query.data.titleEn || query.data.title}</h3><dl className="flex flex-wrap gap-x-8 gap-y-4 text-sm">{[['Credits', query.data.credits], [t('lessons'), query.data.lessonCount], ['Videos', query.data.videoCount], [t('quizzes'), query.data.quizCount], [t('liveClasses'), query.data.liveSessionCount]].map(([label, count]) => <div key={String(label)}><dt className="text-slate-500">{label}</dt><dd className="mt-1 font-semibold tabular-nums text-slate-800">{count ?? 0}</dd></div>)}</dl><div><h3 className="text-sm font-semibold text-slate-700">{t('starterSections')}</h3><ul className="mt-2 list-inside list-disc text-sm leading-7 text-slate-600">{query.data.sections?.map(section => <li key={section.sectionId}>{section.titleEn || section.title} ({section.items?.length ?? 0})</li>)}</ul>{!query.data.sections?.length && <p className="mt-2 text-sm text-slate-600">0</p>}</div></>}
    <button type="button" disabled={save.isPending} onClick={update} className="min-h-11 w-fit rounded-lg bg-[#1c3873] px-4 py-2.5 text-sm font-semibold text-white disabled:opacity-50">{t('saveBlueprint')}</button>
  </section>
}
