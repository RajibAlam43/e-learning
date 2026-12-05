'use client'

import { useState, type FormEvent } from 'react'
import { Pencil, Plus, RefreshCw, Tags, Trash2 } from 'lucide-react'
import { toast } from 'sonner'
import { AdminPageHeader } from '@/components/admin/shared/AdminPageHeader'
import { Button } from '@/components/ui/button'
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import { useAdminCategories, useCreateCategory, useDeleteCategory, useUpdateCategory } from '@/hooks/useAdmin'
import { staffErrorMessage } from '@/lib/staff-errors'
import type { AdminCategory } from '@/types'

const emptyForm = { name: '', nameEn: '', slug: '' }

export default function AdminCategoriesPage() {
  const q = useAdminCategories()
  const create = useCreateCategory()
  const update = useUpdateCategory()
  const remove = useDeleteCategory()
  const [editorOpen, setEditorOpen] = useState(false)
  const [editing, setEditing] = useState<AdminCategory | null>(null)
  const [form, setForm] = useState(emptyForm)
  const [submitError, setSubmitError] = useState('')
  const [deleting, setDeleting] = useState<AdminCategory | null>(null)
  const [deleteError, setDeleteError] = useState('')
  const saving = create.isPending || update.isPending

  function openEditor(category: AdminCategory | null) {
    setEditing(category)
    setForm(category ? { name: category.name ?? '', nameEn: category.nameEn ?? '', slug: category.slug ?? '' } : emptyForm)
    setSubmitError('')
    setEditorOpen(true)
  }

  async function submit(event: FormEvent) {
    event.preventDefault()
    if (saving) return
    setSubmitError('')
    const data = {
      name: form.name.trim(),
      nameEn: form.nameEn.trim(),
      slug: form.slug.trim() || form.nameEn.toLowerCase().trim().replace(/[^a-z0-9]+/g, '-').replace(/^-|-$/g, ''),
    }
    if (!data.name || !data.nameEn || !data.slug) {
      setSubmitError('Enter both category names and a slug.')
      return
    }
    try {
      if (editing?.id) await update.mutateAsync({ id: editing.id, data })
      else await create.mutateAsync(data)
      toast.success(editing ? 'Category updated' : 'Category created')
      setEditorOpen(false)
    } catch (error) {
      const message = staffErrorMessage(error, 'Unable to save category.')
      setSubmitError(message)
      toast.error(message)
    }
  }

  async function deleteCategory() {
    if (!deleting?.id || remove.isPending) return
    setDeleteError('')
    try {
      await remove.mutateAsync(deleting.id)
      toast.success('Category deleted')
      setDeleting(null)
    } catch (error) {
      const message = staffErrorMessage(error, 'Unable to delete category.')
      setDeleteError(message)
      toast.error(message)
    }
  }

  return (
    <div className="mx-auto flex w-full max-w-[1152px] flex-col gap-6 pb-10">
      <AdminPageHeader title="Categories" description="Manage bilingual course categories." action={
        <div className="flex flex-wrap gap-2">
          <Button type="button" variant="outline" aria-label="Refresh categories" onClick={() => q.refetch()} className="min-h-11 min-w-11 bg-white">
            <RefreshCw className={q.isFetching ? 'animate-spin' : ''} />
          </Button>
          <Button type="button" onClick={() => openEditor(null)} className="min-h-11 bg-[#1c3873] px-3 text-white hover:bg-[#152b59]">
            <Plus />New category
          </Button>
        </div>
      } />
      {q.isError ? (
        <div role="alert" className="rounded-xl border border-red-200 bg-white p-8 text-center">
          Unable to load categories. <button type="button" className="text-blue-700 underline" onClick={() => q.refetch()}>Retry</button>
        </div>
      ) : q.isLoading ? (
        <p role="status" className="text-sm text-[#5e5f5c]">Loading categories…</p>
      ) : !q.data?.length ? (
        <p className="rounded-xl bg-white p-6 text-[#5e5f5c]">No categories yet. Create a category to organize your courses.</p>
      ) : (
        <div className="flex flex-wrap items-start gap-3">
          {q.data.map(category => (
            <article key={category.id} className="w-fit min-w-0 max-w-full rounded-xl bg-white p-4 shadow-sm">
              <div className="flex items-start gap-3">
                <Tags className="mt-0.5 h-5 w-5 shrink-0 text-[#3b82f6]" />
                <div className="min-w-0 break-words">
                  <h2 className="font-medium text-[#1c3873]">{category.name ?? '-'}</h2>
                  <p className="text-sm text-[#5e5f5c]">{category.nameEn ?? '-'}</p>
                  <p className="mt-1 text-sm text-[#5e5f5c]">{category.slug ?? '-'}</p>
                </div>
                <div className="flex shrink-0 items-center gap-0.5">
                  <Button type="button" size="icon" variant="ghost" disabled={!category.id} onClick={() => openEditor(category)} aria-label={`Edit ${category.nameEn || category.name}`} title="Edit category" className="h-9 w-9 text-[#1c3873]">
                    <Pencil />
                  </Button>
                  <Button type="button" size="icon" variant="ghost" disabled={!category.id} onClick={() => { setDeleting(category); setDeleteError('') }} aria-label={`Delete ${category.nameEn || category.name}`} title="Delete category" className="h-9 w-9 text-red-700 hover:bg-red-50 hover:text-red-800">
                    <Trash2 />
                  </Button>
                </div>
              </div>
            </article>
          ))}
        </div>
      )}
      <Dialog open={editorOpen} onOpenChange={open => { if (!saving) setEditorOpen(open) }}>
        <DialogContent showCloseButton={!saving} className="max-h-[calc(100dvh-2rem)] overflow-y-auto bg-white p-6 sm:max-w-md">
          <DialogHeader>
            <DialogTitle className="text-xl text-[#1c3873]">{editing ? 'Edit category' : 'Create category'}</DialogTitle>
            <DialogDescription>Set the category names and its URL slug.</DialogDescription>
          </DialogHeader>
          <form onSubmit={submit} className="grid gap-4" aria-busy={saving}>
            {submitError && <div role="alert" className="rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-800">{submitError}</div>}
            {(['name', 'nameEn', 'slug'] as const).map(key => (
              <label key={key} className="grid gap-1 text-sm font-medium text-[#1c3873]">
                {key === 'name' ? 'Name (Bangla)' : key === 'nameEn' ? 'Name (English)' : 'Slug'}
                <input required={key !== 'slug' || !!editing} maxLength={key === 'slug' ? 180 : 150} value={form[key]} disabled={saving} onChange={event => setForm({ ...form, [key]: event.target.value })} className="h-11 min-w-0 rounded-lg border px-3 text-base outline-none focus-visible:border-blue-500 focus-visible:ring-2 focus-visible:ring-blue-500/30 disabled:opacity-50" />
              </label>
            ))}
            <div className="mt-2 flex flex-wrap justify-end gap-2">
              <Button type="button" variant="outline" disabled={saving} onClick={() => setEditorOpen(false)} className="min-h-11 px-4">Cancel</Button>
              <Button type="submit" disabled={saving} className="min-h-11 bg-[#1c3873] px-4 text-white hover:bg-[#152b59]">{saving ? 'Saving…' : editing ? 'Save changes' : 'Create category'}</Button>
            </div>
          </form>
        </DialogContent>
      </Dialog>
      <Dialog open={!!deleting} onOpenChange={open => { if (!open && !remove.isPending) setDeleting(null) }}>
        <DialogContent showCloseButton={!remove.isPending} className="bg-white p-6 sm:max-w-md">
          <DialogHeader>
            <DialogTitle className="text-xl text-[#1c3873]">Delete category?</DialogTitle>
            <DialogDescription className="break-words">
              Delete “{deleting?.name}”? This cannot be undone. Categories used by course blueprints or offerings, or containing subcategories, must be cleared first.
            </DialogDescription>
          </DialogHeader>
          {deleteError && <div role="alert" className="rounded-lg border border-red-200 bg-red-50 px-3 py-2 text-sm text-red-800">{deleteError}</div>}
          <div className="flex flex-wrap justify-end gap-2" aria-busy={remove.isPending}>
            <Button type="button" variant="outline" disabled={remove.isPending} onClick={() => setDeleting(null)} className="min-h-11 px-4">Cancel</Button>
            <Button type="button" variant="destructive" disabled={remove.isPending} onClick={deleteCategory} className="min-h-11 px-4">{remove.isPending ? 'Deleting…' : 'Delete category'}</Button>
          </div>
        </DialogContent>
      </Dialog>
    </div>
  )
}
