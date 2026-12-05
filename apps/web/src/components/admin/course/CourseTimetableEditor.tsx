'use client'

import { useState } from 'react'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Plus, Trash2 } from 'lucide-react'
import { apiClient } from '@/lib/api-client'
import { staffErrorMessage } from '@/lib/staff-errors'
import { TIMEZONES } from '@/lib/timezones'

export interface WeeklyClassTime { dayOfWeek: string; startsAt: string; endsAt: string }
interface Timetable {
  timezone?: string; startsAt?: string; endsAt?: string; weeklyTimetable: WeeklyClassTime[]; enrollmentReady: boolean
  warnings: { studentId: string; studentName: string; otherCourseId: string; otherCourseTitle: string }[]
}
const days = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY']
const input = 'min-h-11 min-w-0 rounded-lg border border-slate-300 bg-white px-3 text-base'

export function CourseTimetableEditor({ courseId }: { courseId: string }) {
  const query = useQuery({ queryKey: ['admin', 'courses', courseId, 'timetable'], queryFn: async () => (await apiClient.get<Timetable>(`/admin/courses/${courseId}/timetable`)).data })
  return <section className="grid gap-4 rounded-xl bg-white p-5 sm:p-6">
    <header><h2 className="font-heading text-xl font-semibold text-[#1c3873]">Class timetable</h2><p className="mt-2 max-w-prose text-sm text-slate-600">Set weekly class times for this offering. Enrollment checks these times and scheduled live classes against each student’s other courses.</p></header>
    {query.isLoading ? <p role="status">Loading timetable…</p> : query.isError ? <p role="alert" className="text-sm text-red-700">Unable to load the timetable. <button type="button" onClick={() => query.refetch()} className="underline">Retry</button></p> : query.data && <TimetableForm key={courseId} courseId={courseId} initial={query.data} />}
  </section>
}

function TimetableForm({ courseId, initial }: { courseId: string; initial: Timetable }) {
  const [timezone, setTimezone] = useState(initial.timezone || 'Asia/Dhaka')
  const [slots, setSlots] = useState(initial.weeklyTimetable ?? [])
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const client = useQueryClient()
  const save = useMutation({ mutationFn: async () => (await apiClient.put<Timetable>(`/admin/courses/${courseId}/timetable`, { timezone, weeklyTimetable: slots })).data })
  async function submit(event: React.FormEvent) {
    event.preventDefault(); setError(''); setNotice('')
    try {
      const result = await save.mutateAsync()
      client.setQueryData(['admin', 'courses', courseId, 'timetable'], result)
      await Promise.all([client.invalidateQueries({ queryKey: ['admin', 'courses'] }), client.invalidateQueries({ queryKey: ['instructor', 'courses'] }), client.invalidateQueries({ queryKey: ['courses'] }), client.invalidateQueries({ queryKey: ['programs'] })])
      setNotice('Timetable saved.')
    } catch (cause) { setError(staffErrorMessage(cause, 'Unable to save the timetable.')) }
  }
  function change(index: number, field: keyof WeeklyClassTime, value: string) { setSlots(current => current.map((slot, at) => at === index ? { ...slot, [field]: value } : slot)) }
  return <form onSubmit={submit} className="grid gap-4">
    <label className="grid max-w-sm gap-2 text-sm font-medium text-[#1c3873]">Timezone<select required value={timezone} onChange={event => setTimezone(event.target.value)} className={input}>{!TIMEZONES.includes(timezone) && <option value={timezone}>{timezone}</option>}{TIMEZONES.map(zone => <option key={zone} value={zone}>{zone}</option>)}</select></label>
    {!initial.enrollmentReady && <p className="text-sm text-amber-900">This offering cannot accept enrollment until its class timetable is set.</p>}
    {slots.map((slot, index) => <div key={index} className="flex flex-wrap items-end gap-3">
      <label className="grid min-w-36 flex-1 gap-1 text-sm">Day<select value={slot.dayOfWeek} onChange={event => change(index, 'dayOfWeek', event.target.value)} className={input}>{days.map(day => <option key={day} value={day}>{day[0] + day.slice(1).toLowerCase()}</option>)}</select></label>
      <label className="grid flex-1 gap-1 text-sm">Start<input required type="time" value={slot.startsAt} onChange={event => change(index, 'startsAt', event.target.value)} className={input} /></label>
      <label className="grid flex-1 gap-1 text-sm">End<input required type="time" value={slot.endsAt} onChange={event => change(index, 'endsAt', event.target.value)} className={input} /></label>
      <button type="button" aria-label={`Remove class time ${index + 1}`} onClick={() => setSlots(current => current.filter((_, at) => at !== index))} className="flex h-11 w-11 items-center justify-center rounded-lg text-red-700 hover:bg-red-50"><Trash2 className="h-4 w-4" /></button>
    </div>)}
    <button type="button" disabled={slots.length >= 28 || save.isPending} onClick={() => setSlots([...slots, { dayOfWeek: 'MONDAY', startsAt: '09:00', endsAt: '10:00' }])} className="inline-flex min-h-11 w-fit items-center gap-2 rounded-lg border px-3 text-sm font-semibold text-[#1c3873]"><Plus className="h-4 w-4" />Add class time</button>
    {!!initial.warnings?.length && <div role="alert" className="rounded-lg border border-amber-300 bg-amber-50 p-4 text-sm text-amber-950"><p className="font-semibold">These times conflict with other courses for enrolled students. The timetable change is allowed.</p><ul className="mt-2 list-disc pl-5">{initial.warnings.map(warning => <li key={`${warning.studentId}:${warning.otherCourseId}`}>{warning.studentName} — {warning.otherCourseTitle}</li>)}</ul></div>}
    {error && <p role="alert" className="text-sm text-red-700">{error}</p>}{notice && <p role="status" className="text-sm text-green-800">{notice}</p>}
    <button type="submit" disabled={save.isPending} className="min-h-11 w-fit rounded-lg bg-[#1c3873] px-4 text-sm font-semibold text-white disabled:opacity-50">{save.isPending ? 'Saving…' : 'Save timetable'}</button>
  </form>
}
