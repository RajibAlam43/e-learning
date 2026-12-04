'use client'

import { useState } from 'react'
import { useLocale, useTranslations } from 'next-intl'
import { useQuery } from '@tanstack/react-query'
import { toast } from 'sonner'
import { apiClient } from '@/lib/api-client'
import { useCreateInstructorAnnouncement } from '@/hooks/useInstructorDashboard'
import type { components } from '@/types/api'

type Announcements = components['schemas']['PageResponseCourseAnnouncementResponse']
const button = 'inline-flex min-h-11 items-center justify-center gap-2 rounded-lg border border-slate-300 px-4 py-2 text-sm font-semibold text-[#1c3873] hover:bg-slate-50 disabled:opacity-50'
const input = 'min-h-11 w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-[#1c3873]'

export function CourseAnnouncements({ courseId }: { courseId: string }) {
  const t = useTranslations('courseManagement')
  const locale = useLocale()
  const [page, setPage] = useState(0)
  const [title, setTitle] = useState('')
  const [content, setContent] = useState('')
  const [error, setError] = useState('')
  const create = useCreateInstructorAnnouncement()
  const announcements = useQuery({ queryKey: ['instructor', 'course-announcements', courseId, page], queryFn: async () => (await apiClient.get<Announcements>(`/instructor/courses/${courseId}/announcements`, { params: { page } })).data })
  async function submit(event: React.FormEvent) {
    event.preventDefault(); setError('')
    try { await create.mutateAsync({ courseId, data: { title: title.trim(), content: content.trim() } }); setTitle(''); setContent(''); setPage(0); toast.success(t('published')) }
    catch (cause) { setError(cause instanceof Error ? cause.message : t('announcementsError')) }
  }
  return <section className="rounded-xl bg-white p-4 sm:p-6"><h2 className="font-heading text-xl font-semibold text-[#1c3873]">{t('announcements')}</h2><p className="mt-2 text-sm text-slate-600">{t('announcementIntro')}</p>
    <form onSubmit={submit} className="mt-5 grid max-w-3xl gap-4"><label className="grid gap-1.5 text-sm font-medium">{t('announcementTitle')}<input required maxLength={200} value={title} onChange={e => setTitle(e.target.value)} className={input} /></label><label className="grid gap-1.5 text-sm font-medium">{t('message')}<textarea required rows={5} maxLength={5000} value={content} onChange={e => setContent(e.target.value)} className={input} /></label>{error && <p role="alert" className="text-sm text-red-700">{error}</p>}<button disabled={create.isPending || !title.trim() || !content.trim()} className="min-h-11 w-fit rounded-lg bg-[#1c3873] px-4 py-2.5 text-sm font-semibold text-white disabled:opacity-50">{create.isPending ? t('publishing') : t('publish')}</button></form>
    <div className="mt-8 border-t border-slate-200 pt-5">{announcements.isLoading ? <p role="status">{t('loading')}</p> : announcements.isError ? <p role="alert">{t('announcementsError')} <button type="button" onClick={() => announcements.refetch()} className="underline">{t('retry')}</button></p> : !announcements.data?.content?.length ? <p className="text-sm text-slate-600">{t('noAnnouncements')}</p> : <><ul className="divide-y divide-slate-200">{announcements.data.content.map(item => <li key={item.announcementId} className="py-4"><h3 className="break-words font-semibold text-slate-800">{item.title}</h3>{item.createdAt && <time dateTime={item.createdAt} className="mt-1 block text-xs text-slate-500">{new Date(item.createdAt).toLocaleString(locale)}</time>}<p className="mt-3 whitespace-pre-wrap break-words text-sm leading-6 text-slate-700">{item.content}</p></li>)}</ul><Pagination page={page} total={announcements.data.totalPages ?? 0} change={setPage} /></>}</div>
  </section>
}

function Pagination({ page, total, change }: { page: number; total: number; change: (page: number) => void }) {
  const t = useTranslations('courseManagement')
  if (total < 2) return null
  return <nav aria-label="Pagination" className="mt-5 flex flex-wrap items-center justify-between gap-3"><button type="button" className={button} disabled={page === 0} onClick={() => change(page - 1)}>{t('previous')}</button><span className="text-sm text-slate-600">{t('page', { page: page + 1, total })}</span><button type="button" className={button} disabled={page + 1 >= total} onClick={() => change(page + 1)}>{t('next')}</button></nav>
}

