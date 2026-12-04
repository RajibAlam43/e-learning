'use client'

import { staffErrorMessage } from '@/lib/staff-errors'

import { useState } from 'react'
import { toast } from 'sonner'
import { useUpdateCollection } from '@/hooks/useAdmin'
import { programErrorMessage } from '@/services/program-curriculum.service'
import { ThumbnailUploader } from '@/components/admin/shared/ThumbnailUploader'
import type { AdminCollectionDetail, UpdateCollectionRequest } from '@/types'

const PROGRAM_TYPES = { PACK: 'Pack', TRACK: 'Certificate', DIPLOMA: 'Diploma', DEGREE: 'Degree' }
const LIST_FIELDS = [
  { key: 'outcomes', label: 'Program outcomes' },
  { key: 'outcomesEn', label: 'Program outcomes (English)' },
  { key: 'requirements', label: 'Prerequisites / requirements' },
  { key: 'requirementsEn', label: 'Prerequisites / requirements (English)' },
] as const
const DESCRIPTION_FIELDS = [
  { key: 'shortDescription', label: 'Short description', rows: 3 },
  { key: 'shortDescriptionEn', label: 'Short description (English)', rows: 3 },
  { key: 'description', label: 'Description', rows: 5 },
  { key: 'descriptionEn', label: 'Description (English)', rows: 5 },
] as const

export function ProgramDetailsForm({ item }: { item: AdminCollectionDetail }) {
  const update = useUpdateCollection()
  const [form, setForm] = useState<UpdateCollectionRequest>({
    title: item.title,
    titleEn: item.titleEn ?? '',
    slug: item.slug,
    collectionType: item.collectionType,
    priceBdt: item.priceBdt,
    thumbnailObjectKey: item.thumbnailObjectKey ?? '',
    shortDescription: item.shortDescription ?? '',
    shortDescriptionEn: item.shortDescriptionEn ?? '',
    description: item.description ?? '',
    descriptionEn: item.descriptionEn ?? '',
  })
  const [lists, setLists] = useState(() => ({
    outcomes: item.outcomes?.join('\n') ?? '',
    outcomesEn: item.outcomesEn?.join('\n') ?? '',
    requirements: item.requirements?.join('\n') ?? '',
    requirementsEn: item.requirementsEn?.join('\n') ?? '',
  }))
  const [thumbnailUploading, setThumbnailUploading] = useState(false)
  const [thumbnailChanged, setThumbnailChanged] = useState(false)
  const [error, setError] = useState('')

  async function submit(event: React.FormEvent) {
    event.preventDefault()
    if (thumbnailUploading || update.isPending) return
    setError('')
    const toItems = (value: string) => value.split('\n').map(line => line.trim()).filter(Boolean)
    try {
      await update.mutateAsync({ id: item.collectionId!, data: {
        ...form,
        outcomes: toItems(lists.outcomes),
        outcomesEn: toItems(lists.outcomesEn),
        requirements: toItems(lists.requirements),
        requirementsEn: toItems(lists.requirementsEn),
      } })
      toast.success('Program details saved.')
    } catch (cause) {
      staffErrorMessage(cause)

      setError(programErrorMessage(cause, 'Unable to save details.'))
    }
  }

  return <form onSubmit={submit} className="min-w-0 rounded-xl bg-white p-5 sm:p-6">
    <h2 className="font-heading text-xl text-[#1c3873]">Program details</h2>
    <div className="mt-4 grid gap-4 sm:grid-cols-2">
      {(['title', 'titleEn', 'slug'] as const).map(key => <label key={key} className="grid gap-1.5 text-sm font-medium">
        {key === 'titleEn' ? 'Title (English)' : key === 'slug' ? 'Slug' : 'Title'}
        <input required={key !== 'titleEn'} value={form[key] ?? ''} onChange={e => setForm({ ...form, [key]: e.target.value })} className="h-11 min-w-0 rounded-md border px-3" />
      </label>)}
      <label className="grid gap-1.5 text-sm font-medium">Type
        <select value={form.collectionType} onChange={e => setForm({ ...form, collectionType: e.target.value as UpdateCollectionRequest['collectionType'] })} className="h-11 rounded-md border bg-white px-3">
          {Object.entries(PROGRAM_TYPES).map(([type, label]) => <option key={type} value={type}>{label}</option>)}
        </select>
      </label>
      <label className="grid gap-1.5 text-sm font-medium">Price (BDT)
        <input required min={0} step="0.01" type="number" value={form.priceBdt ?? 0} onChange={e => setForm({ ...form, priceBdt: Number(e.target.value) })} className="h-11 min-w-0 rounded-md border px-3" />
      </label>
    </div>
    <div className="mt-6">
      <ThumbnailUploader ownerType="COLLECTION" label="Program thumbnail"
        value={form.thumbnailObjectKey ?? undefined}
        previewUrl={thumbnailChanged && !form.thumbnailObjectKey ? undefined : item.thumbnailUrl}
        onUploadingChange={setThumbnailUploading}
        onChange={key => { setForm(current => ({ ...current, thumbnailObjectKey: key ?? '' })); setThumbnailChanged(true) }} />
    </div>
    <div className="mt-6 grid gap-4 sm:grid-cols-2">
      {DESCRIPTION_FIELDS.map(({ key, label, rows }) => <label key={key} className="grid gap-1.5 text-sm font-medium">{label}
        <textarea rows={rows} value={form[key] ?? ''} onChange={e => setForm({ ...form, [key]: e.target.value })} className="min-w-0 rounded-md border p-3" />
      </label>)}
    </div>
    <fieldset className="mt-6">
      <legend className="font-semibold text-[#1c3873]">Outcomes and prerequisites</legend>
      <p className="mt-1 text-sm text-slate-600">Enter one item per line. These lists appear on the public program details page.</p>
      <div className="mt-4 grid gap-4 sm:grid-cols-2">
        {LIST_FIELDS.map(({ key, label }) => <label key={key} className="grid gap-1.5 text-sm font-medium">{label}
          <textarea rows={4} value={lists[key]} onChange={e => setLists({ ...lists, [key]: e.target.value })} className="min-w-0 rounded-md border p-3" />
        </label>)}
      </div>
    </fieldset>
    {error && <p role="alert" className="mt-3 text-sm text-red-700">{error}</p>}
    <button disabled={update.isPending || thumbnailUploading} className="mt-6 rounded-lg border px-4 py-2.5 text-sm text-[#1c3873] disabled:opacity-60">{update.isPending ? 'Saving…' : thumbnailUploading ? 'Uploading thumbnail…' : 'Save program details'}</button>
  </form>
}
