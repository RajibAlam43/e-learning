'use client'

import type { ReactNode } from 'react'
import { useTranslations } from 'next-intl'
import { RotateCcw, ZoomIn } from 'lucide-react'

export const readerToolClass = 'inline-flex h-8 w-6 shrink-0 items-center justify-center rounded text-[#1c3873] hover:bg-blue-50 disabled:opacity-40'
export type ReaderToolbarSlots = { filePicker: ReactNode; fileAction?: ReactNode; secondary?: boolean }

export function ReaderToolbar({ filePicker, fileAction, children, zoom, onZoomChange, disabled = false }: ReaderToolbarSlots & { children?: ReactNode; zoom: number; onZoomChange: (zoom: number) => void; disabled?: boolean }) {
  const t = useTranslations('lessonReader')
  return <div role='group' aria-label={t('readerControls')} className='@container/reader-toolbar flex h-[52px] min-w-0 items-center gap-1 border-b border-slate-200 bg-white px-2'>
    <div className='min-w-0 flex-1'>{filePicker}</div>
    {children}
    <label title={`${t('zoom')}: ${Math.round(zoom * 100)}%`} className='relative inline-flex h-8 w-6 shrink-0 items-center justify-center rounded text-[#1c3873] hover:bg-blue-50 @min-[280px]/reader-toolbar:w-14'>
      <ZoomIn className='h-3.5 w-3.5 @min-[280px]/reader-toolbar:hidden' aria-hidden />
      <select aria-label={t('zoom')} disabled={disabled} value={zoom} onChange={event => onZoomChange(Number(event.target.value))} className='absolute inset-0 h-8 w-full cursor-pointer rounded border border-slate-300 bg-white px-0.5 text-xs tabular-nums text-slate-700 opacity-0 disabled:cursor-not-allowed @min-[280px]/reader-toolbar:opacity-100'>
        {[0.5,0.75,1,1.25,1.5,1.75,2,2.25,2.5].map(value => <option key={value} value={value}>{Math.round(value * 100)}%</option>)}
      </select>
    </label>
    <button type='button' className={readerToolClass} onClick={() => onZoomChange(1)} aria-label={t('fitWidth')} title={t('fitWidth')}><RotateCcw className='h-3.5 w-3.5' aria-hidden /></button>
    {fileAction}
  </div>
}
