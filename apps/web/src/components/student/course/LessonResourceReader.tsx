'use client'

import dynamic from 'next/dynamic'
import { useId, useState } from 'react'
import { useTranslations } from 'next-intl'
import { Download, ExternalLink, FileText } from 'lucide-react'
import { ReaderToolbar, readerToolClass, type ReaderToolbarSlots } from './ReaderToolbar'
import type { components } from '@/types/api'

type Resource = components['schemas']['LessonResourceResponse']
const PdfLessonReader = dynamic(() => import('./PdfLessonReader'), { ssr: false })

export function LessonResourceReader({ resources, primaryId, onRefresh, secondary = false }: { secondary?: boolean; resources: Resource[]; primaryId?: string; onRefresh?: () => void }) {
  const t = useTranslations('lessonReader')
  const id = useId()
  const [selectedId, setSelectedId] = useState(primaryId ?? resources[0]?.resourceId)
  const selected = resources.find(resource => resource.resourceId === selectedId) ?? resources.find(resource => resource.resourceId === primaryId) ?? resources[0]
  if (!selected) return null
  const url = selected.viewUrl || selected.downloadUrl
  const title = selected.title || t('untitled')
  const filePicker = <>
    <label htmlFor={id} className='sr-only'>{t('selectResource')}</label>
    <select id={id} value={selected.resourceId} onChange={event => setSelectedId(event.target.value)} title={title} className='h-8 w-full min-w-0 max-w-72 truncate rounded border border-slate-300 bg-white px-1.5 text-xs text-slate-800'>
      {resources.map((resource,index) => <option key={resource.resourceId ?? index} value={resource.resourceId}>{resource.title || t('untitled')}{resource.resourceId === primaryId ? ` · ${t('primary')}` : ''}</option>)}
    </select>
  </>
  const fileAction = <>
    {selected.downloadUrl && <a href={selected.downloadUrl} download referrerPolicy='no-referrer' aria-label={t('download')} title={t('download')} className={readerToolClass}><Download className='h-3.5 w-3.5' aria-hidden /></a>}
    {url && <a href={url} target='_blank' rel='noopener noreferrer' referrerPolicy='no-referrer' aria-label={t('openSeparate')} title={t('openSeparate')} className={readerToolClass}><ExternalLink className='h-3.5 w-3.5' aria-hidden /></a>}
  </>
  return <section aria-label={t('reader')} className='min-w-0 overflow-hidden rounded-xl border border-blue-100 bg-white'>
    {!url ? <><ReaderToolbar filePicker={filePicker} zoom={1} onZoomChange={() => {}} disabled /><p role='status' className='p-6 text-sm text-slate-600'>{t('unavailable')}</p></> : selected.resourceType === 'PDF' ? <PdfLessonReader key={`${selected.resourceId}:${url}`} url={url} onRefresh={onRefresh} filePicker={filePicker} fileAction={fileAction} secondary={secondary} /> : <ImageReader key={`${selected.resourceId}:${url}`} url={url} title={title} onRefresh={onRefresh} filePicker={filePicker} fileAction={fileAction} secondary={secondary} />}
  </section>

}

function ImageReader({ url, title, onRefresh, filePicker, fileAction, secondary }: ReaderToolbarSlots & { url: string; title: string; onRefresh?: () => void }) {
  const t = useTranslations('lessonReader')
  const [zoom, setZoom] = useState(1)
  const [failed, setFailed] = useState(false)
  const [attempt, setAttempt] = useState(0)
  return <>
    <ReaderToolbar filePicker={filePicker} fileAction={fileAction} zoom={zoom} onZoomChange={setZoom} />
    <div tabIndex={0} role='region' aria-label={t('document')} className={`${secondary ? 'h-[32dvh] min-h-40 max-h-80' : 'h-[65dvh] min-h-80 max-h-[880px]'} overflow-auto bg-slate-100 p-3`}>
      {failed ? <div role='alert' className='grid justify-items-start gap-3 p-6 text-sm text-slate-700'><FileText className='h-6 w-6' aria-hidden /><p>{t('failed')}</p><button type='button' onClick={() => { setFailed(false); setAttempt(value => value + 1); onRefresh?.() }} className='min-h-10 rounded-md border border-slate-300 bg-white px-4 font-medium text-[#1c3873]'>{t('retry')}</button></div> : <div style={{ width: `${zoom * 100}%` }}>
        {/* Signed private files must be loaded directly, outside the public image optimizer. */}
        {/* eslint-disable-next-line @next/next/no-img-element */}
        <img key={attempt} src={url} alt={title} referrerPolicy='no-referrer' onError={() => setFailed(true)} className='block h-auto w-full' />
      </div>}
    </div>
  </>
}
