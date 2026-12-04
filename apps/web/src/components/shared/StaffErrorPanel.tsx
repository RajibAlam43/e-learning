'use client'

import { useEffect, useState } from 'react'
import { useTranslations } from 'next-intl'
import { AlertCircle, Check, Copy, X } from 'lucide-react'
import { useAuthStore } from '@/store/auth.store'
import { useStaffErrors, staffErrorMessage } from '@/lib/staff-errors'

export function StaffErrorPanel() {
  const t = useTranslations('staffErrors')
  const errors = useStaffErrors(state => state.errors)
  const dismiss = useStaffErrors(state => state.dismiss)
  const clear = useStaffErrors(state => state.clear)
  const userId = useAuthStore(state => state.user?.id)
  const [copied, setCopied] = useState('')
  const [copyFailed, setCopyFailed] = useState('')
  useEffect(() => () => clear(), [userId, clear])
  useEffect(() => {
    const rejection = (event: PromiseRejectionEvent) => staffErrorMessage(event.reason, t('unexpected'))
    const runtime = (event: ErrorEvent) => staffErrorMessage(event.error ?? new Error(event.message), t('unexpected'))
    window.addEventListener('unhandledrejection', rejection)
    window.addEventListener('error', runtime)
    return () => { window.removeEventListener('unhandledrejection', rejection); window.removeEventListener('error', runtime) }
  }, [t])
  if (!errors.length) return null
  return <section aria-label={t('heading')} className='sticky top-0 z-[60] mb-6 rounded-xl border border-red-300 bg-red-50 p-4 text-red-950'>
    <header className='flex items-start justify-between gap-3'><h2 className='flex items-center gap-2 font-semibold'><AlertCircle className='h-5 w-5 shrink-0' aria-hidden />{t('heading')}</h2><button type='button' onClick={clear} className='min-h-8 text-sm underline underline-offset-4'>{t('dismissAll')}</button></header>
    <div className='mt-3 max-h-80 overflow-y-auto divide-y divide-red-200'>{errors.map(error => <article key={error.id} role='alert' className='py-3 first:pt-0'>
      <div className='flex items-start justify-between gap-3'><div className='min-w-0'><p className='whitespace-pre-wrap break-words text-sm font-medium leading-6'>{error.message}</p>{!!error.fields?.length && <ul className='mt-2 list-inside list-disc text-sm leading-6'>{error.fields.map((field,index) => <li key={`${field.field}:${index}`}><button type='button' onClick={() => { const input = document.querySelector<HTMLElement>(`[name="${CSS.escape(field.field)}"]`); input?.focus(); input?.scrollIntoView({block:'center',behavior:'smooth'}) }} className='text-left underline underline-offset-2'>{field.field}: {field.message}</button></li>)}</ul>}</div><button type='button' onClick={() => dismiss(error.id)} aria-label={t('dismiss')} className='grid h-8 w-8 shrink-0 place-items-center rounded-md hover:bg-red-100'><X className='h-4 w-4' aria-hidden /></button></div>
      <div className='mt-2 flex flex-wrap items-center gap-x-4 gap-y-2 text-xs'><span>{new Date(error.timestamp).toLocaleString()}</span>{error.requestId && <span className='break-all'>{t('reference')}: {error.requestId}</span>}<button type='button' className='inline-flex min-h-8 items-center gap-1.5 underline underline-offset-4' onClick={async () => { const details = [error.message, ...(error.fields ?? []).map(field => `${field.field}: ${field.message}`), `${error.method ?? ''} ${error.path ?? ''}`.trim(), `Status: ${error.status} · Code: ${error.code}`, `Time: ${error.timestamp}`, error.requestId ? `Request reference: ${error.requestId}` : t('noReference')].filter(Boolean).join('\n'); try { await navigator.clipboard.writeText(details); setCopied(error.id); setCopyFailed('') } catch { setCopyFailed(error.id) } }}>{copied === error.id ? <Check className='h-3.5 w-3.5' aria-hidden /> : <Copy className='h-3.5 w-3.5' aria-hidden />}{copied === error.id ? t('copied') : t('copy')}</button></div>
      {copyFailed === error.id && <p className='mt-2 select-text text-xs'>{t('copyFailed')}</p>}
    </article>)}</div>
  </section>
}
