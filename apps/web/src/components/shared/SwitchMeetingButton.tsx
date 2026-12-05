'use client'

import { useState } from 'react'
import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useTranslations } from 'next-intl'
import { toast } from 'sonner'
import { apiClient } from '@/lib/api-client'
import { Dialog, DialogContent, DialogTitle } from '@/components/ui/dialog'

export function SwitchMeetingButton({ classId, title, className = '' }: { classId: string; title?: string; className?: string }) {
  const t = useTranslations('manualMeeting')
  const [open, setOpen] = useState(false)
  const [url, setUrl] = useState('')
  const [error, setError] = useState('')
  const cache = useQueryClient()
  const save = useMutation({ mutationFn: (meetingUrl: string) => apiClient.put(`/live-classes/${classId}/meeting-link`, { meetingUrl }),
    onSuccess: async () => { await Promise.all(['admin', 'instructor', 'student'].map(scope => cache.invalidateQueries({ queryKey: [scope] }))); setOpen(false); toast.success(t('saved')) },
    onError: (cause: Error) => setError(cause.message || t('failed')) })
  function submit(event: React.FormEvent) {
    event.preventDefault()
    if (save.isPending) return
    setError('')
    try {
      const parsed = new URL(url.trim())
      if (parsed.protocol !== 'https:' || !parsed.hostname || parsed.username || parsed.password) throw new Error()
    } catch { setError(t('invalid')); return }
    save.mutate(url.trim())
  }
  return <>
    <button type="button" onClick={() => { setUrl(''); setError(''); setOpen(true) }} aria-label={t('switchFor', { title: title ?? '' })} className={`rounded-md px-2 py-1 text-xs font-medium text-blue-700 hover:bg-blue-50 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-blue-600 ${className}`}>{t('switch')}</button>
    <Dialog open={open} onOpenChange={value => { if (!save.isPending) setOpen(value) }}>
      <DialogContent className="sm:max-w-sm" showCloseButton={!save.isPending}>
        <DialogTitle className="font-heading text-xl text-[#1c3873]">{t('title')}</DialogTitle>
        <form onSubmit={submit} className="grid gap-4">
          <label className="grid gap-2 text-sm font-medium text-[#1c3873]">{t('url')}<input autoFocus required type="url" maxLength={2048} value={url} disabled={save.isPending} onChange={event => setUrl(event.target.value)} placeholder="https://…" className="min-h-11 min-w-0 rounded-lg border border-slate-300 px-3 text-sm focus-visible:outline-2 focus-visible:outline-blue-600" /></label>
          {error && <p role="alert" className="text-sm text-red-700">{error}</p>}
          <div className="flex justify-end gap-2"><button type="button" disabled={save.isPending} onClick={() => setOpen(false)} className="min-h-10 rounded-lg border border-slate-300 px-4 text-sm text-[#1c3873]">{t('cancel')}</button><button disabled={save.isPending || !url.trim()} className="min-h-10 rounded-lg bg-[#1c3873] px-4 text-sm font-semibold text-white disabled:opacity-50">{t(save.isPending ? 'saving' : 'save')}</button></div>
        </form>
      </DialogContent>
    </Dialog>
  </>
}
