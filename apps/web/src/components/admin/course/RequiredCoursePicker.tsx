'use client'

import { useState } from 'react'
import type { AdminCourseSummary } from '@/types'

export function RequiredCoursePicker({ courses, selected, onChange, loading, error, retry }: {
  courses: AdminCourseSummary[]; selected: string[]; onChange: (ids: string[]) => void
  loading: boolean; error: boolean; retry: () => void
}) {
  const [search, setSearch] = useState('')
  const options = [...new Map(courses.filter(c => c.courseTemplateId).map(c => [c.courseTemplateId!, c])).values()]
  const shown = options.filter(c => (c.title ?? '').toLocaleLowerCase().includes(search.toLocaleLowerCase()))
  return <fieldset className="grid min-w-0 gap-3 border-t border-slate-200 pt-5">
    <legend className="font-semibold text-[#1c3873]">Prerequisite courses</legend>
    <p className="max-w-prose text-sm leading-6 text-slate-600">Students must complete every selected course or have an approved credit waiver before enrolling. Any batch qualifies. Leave empty for open enrollment. These rules apply across all batches.</p>
    {loading ? <p role="status">Loading courses…</p> : error ? <p role="alert">Unable to load courses. <button type="button" onClick={retry} className="underline">Retry</button></p> : <>
      <label className="grid gap-2 text-sm">Find a prerequisite course<input type="search" value={search} onChange={e => setSearch(e.target.value)} className="h-11 rounded-lg border border-slate-300 px-3 text-base" /></label>
      <p className="text-sm text-slate-600">{selected.length} selected</p>
      <div className="max-h-64 overflow-y-auto">{shown.length ? shown.map(c => <label key={c.courseTemplateId} className="flex min-h-11 items-center gap-3 py-2 text-sm"><input type="checkbox" className="h-4 w-4 shrink-0 accent-[#1c3873]" checked={selected.includes(c.courseTemplateId!)} onChange={e => onChange(e.target.checked ? [...selected, c.courseTemplateId!] : selected.filter(id => id !== c.courseTemplateId))} /><span>{c.title} · {c.credits} credits</span></label>) : <p className="text-sm text-slate-600">{search ? 'No matching courses.' : 'No other courses have been created yet.'}</p>}</div>
    </>}
  </fieldset>
}
