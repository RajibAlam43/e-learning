'use client'

import { useEffect, useRef, useState, type ReactNode, type RefObject } from 'react'
import { useTranslations } from 'next-intl'
import { ChevronLeft, ChevronRight } from 'lucide-react'
import { ReaderToolbar, readerToolClass, type ReaderToolbarSlots } from './ReaderToolbar'
import { Document, Page, pdfjs } from 'react-pdf'
import 'react-pdf/dist/Page/AnnotationLayer.css'
import 'react-pdf/dist/Page/TextLayer.css'

const assetBase = `/pdfjs/${pdfjs.version}/`
pdfjs.GlobalWorkerOptions.workerSrc = `${assetBase}pdf.worker.min.mjs`
const options = { cMapUrl: `${assetBase}cmaps/`, cMapPacked: true, standardFontDataUrl: `${assetBase}standard_fonts/`, wasmUrl: `${assetBase}wasm/`, iccUrl: `${assetBase}iccs/`, isEvalSupported: false }

export default function PdfLessonReader({ url, onRefresh, filePicker, fileAction }: ReaderToolbarSlots & { url: string; onRefresh?: () => void }) {
  const t = useTranslations('lessonReader')
  const container = useRef<HTMLDivElement>(null)
  const viewport = useRef<HTMLDivElement>(null)
  const [width, setWidth] = useState(0)
  const [pages, setPages] = useState(0)
  const [page, setPage] = useState(1)
  const [zoom, setZoom] = useState(1)
  const [attempt, setAttempt] = useState(0)
  const [failed, setFailed] = useState(false)
  const [pageAspectRatio, setPageAspectRatio] = useState(Math.SQRT2)
  useEffect(() => {
    const element = container.current
    if (!element) return
    const observer = new ResizeObserver(([entry]) => { if (entry) setWidth(Math.max(1, Math.floor(entry.contentRect.width - 24))) })
    observer.observe(element)
    return () => observer.disconnect()
  }, [])
  useEffect(() => {
    const root = viewport.current
    if (!root) return
    const observer = new IntersectionObserver(entries => {
      for (const entry of entries) {
        if (entry.isIntersecting) setPage(Number((entry.target as HTMLElement).dataset.pdfPage))
      }
    }, { root, rootMargin: `0px 0px -${Math.max(0, root.clientHeight - 80)}px 0px` })
    root.querySelectorAll('[data-pdf-page]').forEach(element => observer.observe(element))
    return () => observer.disconnect()
  }, [pages, attempt, width, pageAspectRatio])
  function goTo(value: number) {
    const next = Math.min(pages || 1, Math.max(1, value))
    setPage(next)
    const root = viewport.current
    const target = root?.querySelector(`[data-pdf-page="${next}"]`)
    if (root && target) root.scrollTo({ top: root.scrollTop + target.getBoundingClientRect().top - root.getBoundingClientRect().top - 12, left: 0 })
  }
  const loading = <p role='status' className='p-6 text-sm text-slate-600'>{t('loading')}</p>
  const error = <div role='alert' className='grid justify-items-start gap-3 p-6 text-sm text-slate-700'><p>{t('failed')}</p><button type='button' onClick={() => { setFailed(false); setPages(0); setAttempt(value => value + 1); onRefresh?.() }} className='min-h-10 rounded-md border border-slate-300 bg-white px-4 font-medium text-[#1c3873]'>{t('retry')}</button></div>
  return <div ref={container} className='w-full min-w-0'>
    <ReaderToolbar filePicker={filePicker} fileAction={fileAction} zoom={zoom} onZoomChange={setZoom} disabled={failed}>
      <div className='flex shrink-0 items-center gap-0.5'>
        <button type='button' className={readerToolClass} disabled={!pages || page === 1} onClick={() => goTo(page - 1)} aria-label={t('previousPage')} title={t('previousPage')}><ChevronLeft className='h-3.5 w-3.5' aria-hidden /></button>
        <input aria-label={t('pageNumber')} title={t('pageNumber')} type='number' min={1} max={pages || 1} disabled={!pages} value={page} onChange={event => { if (event.target.value) goTo(Number(event.target.value)) }} className='h-8 w-7 rounded border border-slate-300 bg-white px-0.5 text-center text-xs tabular-nums text-slate-700 [appearance:textfield] [&::-webkit-inner-spin-button]:appearance-none [&::-webkit-outer-spin-button]:appearance-none' />
        <span aria-live='polite' className='hidden whitespace-nowrap text-[11px] tabular-nums text-slate-600 @min-[280px]/reader-toolbar:inline'>/ {pages || '—'}</span>
        <button type='button' className={readerToolClass} disabled={!pages || page >= pages} onClick={() => goTo(page + 1)} aria-label={t('nextPage')} title={t('nextPage')}><ChevronRight className='h-3.5 w-3.5' aria-hidden /></button>
      </div>
    </ReaderToolbar>
    <div ref={viewport} tabIndex={0} role='region' aria-label={t('document')} style={{ height: Math.max(320, width * pageAspectRatio + 24) }} className='overflow-auto bg-slate-100 p-3'>
      {width > 0 && <Document key={attempt} file={url} options={options} className='flex flex-col gap-4' suspense={false} loading={loading} error={error} onLoadError={() => setFailed(true)} onSourceError={() => setFailed(true)} onLoadSuccess={({ numPages }) => { setPages(numPages); setPage(value => Math.min(value, numPages)); setFailed(false) }} externalLinkTarget='_blank'>
        {Array.from({ length: pages }, (_, index) => <ReaderPage key={index + 1} number={index + 1} width={width * zoom} scrollRoot={viewport} onAspectRatio={index === 0 ? setPageAspectRatio : undefined} loading={loading} error={error} onError={() => setFailed(true)} />)}
      </Document>}
    </div>
  </div>
}

/** Reserve full page space, but keep distant PDF canvases out of memory. */
function ReaderPage({ number, width, scrollRoot, onAspectRatio, loading, error, onError }: { number: number; width: number; scrollRoot: RefObject<HTMLDivElement | null>; onAspectRatio?: (ratio: number) => void; loading: ReactNode; error: ReactNode; onError: () => void }) {
  const element = useRef<HTMLDivElement>(null)
  const [visible, setVisible] = useState(false)
  const [aspectRatio, setAspectRatio] = useState(Math.SQRT2)
  useEffect(() => {
    const observer = new IntersectionObserver(([entry]) => setVisible(!!entry?.isIntersecting), { root: scrollRoot.current, rootMargin: '1000px 0px' })
    if (element.current) observer.observe(element.current)
    return () => observer.disconnect()
  }, [scrollRoot])
  return <div ref={element} data-pdf-page={number} className='shrink-0 bg-white' style={{ width, minHeight: width * aspectRatio }}>
    {visible && <Page pageNumber={number} width={width} devicePixelRatio={Math.min(window.devicePixelRatio || 1, 2)} suspense={false} loading={loading} error={error} onLoadSuccess={({ originalWidth, originalHeight }) => { const ratio = originalHeight / originalWidth; setAspectRatio(ratio); onAspectRatio?.(ratio) }} onLoadError={onError} onRenderError={onError} />}
  </div>
}
