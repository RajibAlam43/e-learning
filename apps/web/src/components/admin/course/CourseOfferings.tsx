'use client'

import { staffErrorMessage } from '@/lib/staff-errors'

import Link from 'next/link'
import { useRouter } from 'next/navigation'
import { useState } from 'react'
import { toast } from 'sonner'
import type { AdminCourseDetail } from '@/types'
import { SemesterPicker } from './CourseAcademicFields'
import { useCourseOfferings, useCreateOffering } from '@/services/academic.service'

export function offeringLifecycle(course: AdminCourseDetail, now = Date.now()) {
  if (course.studyMode === 'SELF_PACED') return course.status === 'PUBLISHED' ? 'Available' : 'Closed'
  if (course.status === 'ARCHIVED' || (course.endsAt && new Date(course.endsAt).getTime() < now)) return 'Past'
  if (course.startsAt && new Date(course.startsAt).getTime() <= now) return 'Running'
  return 'Upcoming'
}

export function CourseOfferings({ course }: { course: AdminCourseDetail }) {
  const router = useRouter()
  const id = course.courseTemplateId ?? course.courseId ?? ''
  const query = useCourseOfferings(id)
  const create = useCreateOffering()
  const [source, setSource] = useState('blueprint')
  const [sourceId, setSourceId] = useState('')
  const [semesterId, setSemesterId] = useState('')
  const [slug, setSlug] = useState('')
  const [price, setPrice] = useState(0)
  const [free, setFree] = useState(false)
  const [capacity, setCapacity] = useState('')
  const [duration, setDuration] = useState('')
  const [error, setError] = useState('')

  async function submit(event: React.FormEvent) {
    event.preventDefault()
    setError('')
    try {
      const offering = await create.mutateAsync({ id, data: {
        slug: slug.trim(), semesterId, copyContent: source !== 'empty',
        sourceOfferingId: source === 'offering' ? sourceId : undefined,
        studyMode: 'COHORT_BASED', priceBdt: free ? 0 : price, isFree: free,
        timezone: 'Asia/Dhaka', capacity: capacity ? Number(capacity) : undefined,
        accessDurationDays: duration ? Number(duration) : undefined,
      } })
      toast.success('Offering created. Copied content starts unpublished.')
      if (offering.courseId) router.push(`/admin/courses/${offering.courseId}`)
    } catch (cause) {
      staffErrorMessage(cause)

      setError(cause instanceof Error ? cause.message : 'Unable to create offering.')
    }
  }

  return <div className='grid gap-6'>
    <section className='rounded-xl bg-white p-5 sm:p-6'>
      <h2 className='font-heading text-xl text-[#1c3873]'>Create offering</h2>
      <p className='mt-2 max-w-3xl text-sm leading-6 text-slate-600'>Each offering owns its teaching details and curriculum. Changes to this blueprint or another offering will not change an existing offering.</p>
      <form onSubmit={submit} className='mt-5 grid gap-4 sm:grid-cols-2'>
        <label className='grid gap-1.5 text-sm font-medium'>Starting content<select value={source} onChange={event => setSource(event.target.value)} className='h-11 min-w-0 rounded-md border bg-white px-3'><option value='blueprint'>Copy blueprint</option><option value='empty'>Start empty</option><option value='offering'>Copy an existing offering</option></select></label>
        {source === 'offering' && <label className='grid gap-1.5 text-sm font-medium'>Source offering<select required value={sourceId} onChange={event => setSourceId(event.target.value)} className='h-11 min-w-0 rounded-md border bg-white px-3'><option value=''>Select offering</option>{query.data?.map(item => <option key={item.courseId} value={item.courseId}>{item.titleEn || item.title} · {item.semester?.name ?? item.slug}</option>)}</select></label>}
        <SemesterPicker value={semesterId} onChange={setSemesterId} required />
        <label className='grid gap-1.5 text-sm font-medium'>Unique offering slug *<input name='slug' required value={slug} onChange={event => setSlug(event.target.value)} className='h-11 min-w-0 rounded-md border px-3' placeholder='arabic-spring-2027' /></label>
        <label className='grid gap-1.5 text-sm font-medium'>Price (BDT)<input name='priceBdt' type='number' required min={0} disabled={free} value={free ? 0 : price} onChange={event => setPrice(event.target.valueAsNumber)} className='h-11 min-w-0 rounded-md border px-3 disabled:bg-slate-50' /></label>
        <label className='flex items-center gap-2 text-sm font-medium'><input type='checkbox' checked={free} onChange={event => setFree(event.target.checked)} />Free offering</label>
        <label className='grid gap-1.5 text-sm font-medium'>Capacity<input name='capacity' type='number' min={1} step={1} value={capacity} onChange={event => setCapacity(event.target.value)} className='h-11 min-w-0 rounded-md border px-3' placeholder='Unlimited' /></label>
        <label className='grid gap-1.5 text-sm font-medium'>Access duration (days)<input name='accessDurationDays' type='number' min={1} step={1} value={duration} onChange={event => setDuration(event.target.value)} className='h-11 min-w-0 rounded-md border px-3' placeholder='Unlimited' /></label>
        <p className='text-sm leading-6 text-slate-600 sm:col-span-2'>Teaching and registration dates initially come from the selected semester. Open the offering to adjust its settings and assign instructors.</p>
        {error && <p role='alert' className='text-sm text-red-700 sm:col-span-2'>{error}</p>}
        <button disabled={create.isPending} className='min-h-11 justify-self-start rounded-lg bg-[#1c3873] px-4 text-sm font-semibold text-white disabled:opacity-60'>{create.isPending ? 'Creating…' : 'Create offering'}</button>
      </form>
    </section>
    <section className='rounded-xl bg-white p-5 sm:p-6'>
      <h2 className='font-heading text-xl text-[#1c3873]'>Offerings</h2>
      {query.isLoading ? <p role='status' className='mt-4'>Loading offerings…</p> : query.isError ? <div role='alert' className='mt-4'><p>Unable to load offerings.</p><button onClick={() => void query.refetch()} className='mt-2 underline'>Retry</button></div> : !query.data?.length ? <p className='mt-4 text-sm text-slate-600'>No offerings have been created yet.</p> : <ul className='mt-4 divide-y divide-slate-200'>{query.data.map(item => <li key={item.courseId} className='flex flex-wrap items-center justify-between gap-3 py-4'><div><p className='font-medium text-[#1c3873]'>{item.titleEn || item.title}</p><p className='mt-1 text-sm text-slate-600'>{item.semester?.name ?? item.slug} · {offeringLifecycle(item)} · {item.status}</p></div><Link href={`/admin/courses/${item.courseId}`} className='inline-flex min-h-11 items-center rounded-md border border-blue-200 px-4 text-sm font-medium text-[#1c3873]'>Open offering</Link></li>)}</ul>}
    </section>
  </div>
}
