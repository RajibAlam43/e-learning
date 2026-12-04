'use client'

import Link from 'next/link'
import { useController, type Control } from 'react-hook-form'
import { useSemesters } from '@/services/academic.service'
import type { CourseFormValues } from '@/lib/course-create-schema'

export function SemesterPicker({ value, onChange, required = false }: {
  value: string; onChange: (value: string) => void; required?: boolean
}) {
  const semesters = useSemesters()
  return <label className="grid gap-1.5 text-sm font-medium text-[#1c3873]">Semester{required ? ' *' : ''}
    <select value={value} onChange={event => onChange(event.target.value)} required={required}
      disabled={semesters.isLoading || semesters.isError}
      className="h-11 w-full min-w-0 rounded-md border border-slate-300 bg-white px-3 text-sm text-slate-800 focus-visible:outline-2 focus-visible:outline-offset-2 disabled:opacity-60">
      <option value="">{semesters.isLoading ? 'Loading semesters…' : 'Select semester'}</option>
      {(semesters.data ?? []).map(item => <option key={item.semesterId} value={item.semesterId}>{item.name} ({item.code})</option>)}
    </select>
    {semesters.isError && <span role="alert" className="text-sm text-red-700">Unable to load semesters. <button type="button" onClick={() => semesters.refetch()} className="underline">Retry</button></span>}
    {!semesters.isLoading && !semesters.isError && semesters.data?.length === 0 && <span className="font-normal text-slate-600">Create a semester before adding a cohort. <Link href="/admin/semesters" className="text-blue-700 underline">Manage semesters</Link></span>}
  </label>
}

export function CourseAcademicFields({ credits, semesterId, onCreditsChange, onSemesterChange, requiredSemester = false, hideSemester = false }: {
  credits: number; semesterId: string; onCreditsChange: (value: number) => void
  onSemesterChange: (value: string) => void; requiredSemester?: boolean; hideSemester?: boolean
}) {
  return <div className="grid gap-4 sm:grid-cols-2">
    <label className="grid gap-1.5 text-sm font-medium text-[#1c3873]">Course credits
      <input type="number" min={0.5} step={0.5} required value={Number.isNaN(credits) ? '' : credits}
        onChange={event => onCreditsChange(event.target.valueAsNumber)}
        className="h-11 min-w-0 rounded-md border border-slate-300 bg-white px-3 text-slate-800 focus-visible:outline-2 focus-visible:outline-offset-2" />
      <span className="text-xs font-normal text-slate-600">Default: 3. Half-credit steps allowed (e.g. 1.5). Previously awarded credits remain unchanged.</span>
    </label>
    {!hideSemester && <SemesterPicker value={semesterId} onChange={onSemesterChange} required={requiredSemester} />}
  </div>
}

export function CreateCourseAcademicFields({ control }: { control: Control<CourseFormValues> }) {
  const credits = useController({ control, name: 'credits' })
  return <label className="grid max-w-md gap-1.5 text-sm font-medium text-[#1c3873]">Course credits *
    <input name="credits" type="number" required min={0.5} step={0.5} value={credits.field.value ?? 3} onChange={event => credits.field.onChange(event.target.valueAsNumber)} className="h-11 rounded-md border px-3" />
    <span className="text-xs font-normal text-slate-600">Credits belong to the course definition and count once across all offerings.</span>
  </label>
}
