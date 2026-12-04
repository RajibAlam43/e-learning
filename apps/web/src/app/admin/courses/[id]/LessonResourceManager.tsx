'use client'

import { useRef, useState } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { Download, FileImage, FileText, Loader2, Pencil, RefreshCw, Trash2, Upload, Video } from 'lucide-react'
import { toast } from 'sonner'
import { useAdminLesson, useCreateLessonResource, useCreateMediaAsset, useDeleteLessonResource, useLessonResourceDownload, useLessonResourceUpload, useRequestLessonVideoUpload, useUpdateLessonResource, useUpdateMediaAsset } from '@/hooks/useAdmin'
import { adminService } from '@/services/admin.service'
import { staffErrorMessage } from '@/lib/staff-errors'
import { Dialog, DialogContent, DialogDescription, DialogHeader, DialogTitle } from '@/components/ui/dialog'
import type { AdminLessonDetail, AdminLessonResource, UpdateLessonResourceRequest } from '@/types'
import { getYouTubeVideoId, getYouTubeWatchUrl } from '@/lib/video-embed'

const DOCUMENT_MAX_BYTES = 50 * 1024 * 1024
const VIDEO_MAX_BYTES = 2 * 1024 * 1024 * 1024
const documents = '.pdf,.png,.jpg,.jpeg,.webp'
const buttonClass = 'inline-flex min-h-10 items-center justify-center gap-2 rounded-md border border-slate-300 bg-white px-3 text-sm font-medium text-[#1c3873] hover:bg-blue-50 disabled:cursor-not-allowed disabled:opacity-50'
const primaryButton = 'inline-flex min-h-10 items-center justify-center gap-2 rounded-md border border-transparent bg-[#1c3873] px-3 text-sm font-medium text-white hover:bg-[#294a8c] disabled:cursor-not-allowed disabled:opacity-50'
type UploadTarget = { kind: 'video' | 'primary' | 'additional' | 'replace'; resource?: AdminLessonResource }

function uploadDetails(file: File, video: boolean, pdfOnly = false) {
  const extension = file.name.split('.').pop()?.toLowerCase() ?? ''
  const types: Record<string,string> = video ? {mp4:'video/mp4',webm:'video/webm',mov:'video/quicktime'} : {pdf:'application/pdf',png:'image/png',jpg:'image/jpeg',jpeg:'image/jpeg',webp:'image/webp'}
  const contentType = types[extension]
  if (!contentType || (pdfOnly && extension !== 'pdf')) throw new Error(video ? 'Choose an MP4, WebM or MOV video.' : pdfOnly ? 'The main lesson file must be a PDF.' : 'Choose PDF, PNG, JPEG or WebP resources.')
  if (!file.size || file.size > (video ? VIDEO_MAX_BYTES : DOCUMENT_MAX_BYTES)) throw new Error(video ? 'Videos must be between 1 byte and 2 GB.' : 'Each resource must be between 1 byte and 50 MB.')
  const basename = file.name.slice(0, -(extension.length + 1)).replace(/[^a-z0-9._-]+/gi,'-').replace(/^[^a-z0-9]+/i,'').slice(0,100) || 'lesson-file'
  return { filename: `${basename}.${extension}`, contentType, sizeBytes:file.size }
}

export function LessonResourceManager({ lesson, refetch, onBusyChange }: { lesson: AdminLessonDetail; refetch?: () => Promise<unknown>; onBusyChange?: (busy: boolean) => void }) {
  const inputRef = useRef<HTMLInputElement>(null)
  const target = useRef<UploadTarget>({kind:'additional'})
  const queryClient = useQueryClient()
  const [busy, setBusy] = useState(false)
  const [progress, setProgress] = useState<number | null>(null)
  const [activeFile, setActiveFile] = useState('')
  const [error, setError] = useState('')
  const [editResource, setEditResource] = useState<AdminLessonResource>()
  const [editVideo, setEditVideo] = useState(false)
  const upload = useLessonResourceUpload()
  const videoUpload = useRequestLessonVideoUpload()
  const create = useCreateLessonResource()
  const update = useUpdateLessonResource()
  const createMedia = useCreateMediaAsset()
  const updateMedia = useUpdateMediaAsset()
  const remove = useDeleteLessonResource()
  const download = useLessonResourceDownload()
  const resources = (lesson.resources ?? []).filter(resource => resource.purpose !== 'PRIMARY_CONTENT').slice().sort((a,b) => (a.position ?? 0) - (b.position ?? 0))
  const mainPdf = lesson.primaryResource ?? lesson.resources?.find(resource => resource.purpose === 'PRIMARY_CONTENT')
  const allResources = mainPdf ? [mainPdf,...resources] : resources
  const video = lesson.mediaAsset
  const pendingUpload = lesson.videoUpload && ['WAITING','PROCESSING'].includes(lesson.videoUpload.status ?? '')
  const youtube = lesson.isFree === true && lesson.lessonType === 'VIDEO'
  const isPublished = lesson.status === 'PUBLISHED'

  async function refresh() {
    await Promise.all([refetch?.(),queryClient.invalidateQueries({queryKey:['admin','courses']}),queryClient.invalidateQueries({queryKey:['instructor','courses']})])
  }
  async function perform(action: () => Promise<void>, success?: string) {
    setBusy(true); onBusyChange?.(true); setError('')
    try { await action(); await refresh(); if (success) toast.success(success) }
    catch (cause) { const message = staffErrorMessage(cause); setError(message); toast.error(message); await refetch?.() }
    finally { setBusy(false); onBusyChange?.(false); setProgress(null); setActiveFile('') }
  }
  function chooseFile(value: UploadTarget) {
    target.current = value
    if (!inputRef.current) return
    inputRef.current.accept = value.kind === 'video' ? '.mp4,.webm,.mov' : value.kind === 'primary' || value.resource?.purpose === 'PRIMARY_CONTENT' ? '.pdf' : documents
    inputRef.current.multiple = value.kind === 'additional'
    inputRef.current.value = ''
    inputRef.current.click()
  }
  async function uploadBytes(url: string, method: string, file: File, contentType: string) {
    await new Promise<void>((resolve,reject) => {
      const request = new XMLHttpRequest()
      request.open(method,url); request.setRequestHeader('Content-Type',contentType)
      request.upload.onprogress = event => { if (event.lengthComputable) setProgress(Math.round(event.loaded / event.total * 100)) }
      request.onload = () => request.status >= 200 && request.status < 300 ? resolve() : reject(new Error(`Upload failed for ${file.name} (HTTP ${request.status}).`))
      request.onerror = () => reject(new Error(`Unable to upload ${file.name}. Check your connection and try again.`))
      request.send(file)
    })
  }
  async function addFiles(files: File[], selection: UploadTarget) {
    await perform(async () => {
      const prepared = files.map(file => ({file,data:uploadDetails(file,selection.kind === 'video',selection.kind === 'primary' || selection.resource?.purpose === 'PRIMARY_CONTENT')}))
      let position = Math.max(0,...allResources.map(resource => resource.position ?? 0)) + 1
      for (const {file,data} of prepared) {
        setActiveFile(file.name); setProgress(0)
        if (selection.kind === 'video') {
          const signed = await videoUpload.mutateAsync({lessonId:lesson.lessonId!,data})
          if (!signed.uploadUrl) throw new Error('The video upload URL was not returned.')
          await uploadBytes(signed.uploadUrl,signed.method ?? 'PUT',file,data.contentType)
        } else {
          const signed = await upload.mutateAsync({lessonId:lesson.lessonId!,data})
          if (!signed.uploadUrl || !signed.objectKey) throw new Error('The resource upload URL was not returned.')
          await uploadBytes(signed.uploadUrl,signed.method ?? 'PUT',file,data.contentType)
          const resourceType = data.contentType === 'application/pdf' ? 'PDF' as const : 'IMAGE' as const
          if (selection.kind === 'replace' && selection.resource?.resourceId) {
            await update.mutateAsync({id:selection.resource.resourceId,data:{objectKey:signed.objectKey,mimeType:data.contentType,resourceType}})
          } else {
            await create.mutateAsync({lessonId:lesson.lessonId!,data:{title:file.name.replace(/\.[^.]+$/,''),resourceType,purpose:selection.kind === 'primary' ? 'PRIMARY_CONTENT' : 'SUPPLEMENTARY',mimeType:data.contentType,objectKey:signed.objectKey,position:position++}})
          }
        }
      }
    },selection.kind === 'video' ? 'Video uploaded. Processing has started; this window will update when it is ready.' : selection.kind === 'replace' ? 'File replaced.' : `${files.length} file${files.length === 1 ? '' : 's'} attached.`)
  }
  async function deleteResource(resource: AdminLessonResource) {
    if (!resource.resourceId || !window.confirm(`Remove “${resource.title || 'this file'}” from this lesson?`)) return
    await perform(async () => { await remove.mutateAsync(resource.resourceId!) },'Resource removed.')
  }
  async function deleteVideo() {
    if (!window.confirm('Remove the main video and any pending replacement upload from this lesson? Other lessons are unchanged.')) return
    await perform(async () => { await adminService.removeLessonVideo(lesson.lessonId!); setEditVideo(false) },'Video removed from this lesson.')
  }
  async function downloadResource(resource: AdminLessonResource) {
    await perform(async () => {
      const result = await download.mutateAsync(resource.resourceId!)
      if (!result.downloadUrl) throw new Error('The download link is unavailable.')
      const link = document.createElement('a'); link.href = result.downloadUrl; link.target = '_blank'; link.rel = 'noopener noreferrer'; link.click()
    })
  }
  function renderResource(resource: AdminLessonResource, primary = false) {
    const Icon = resource.resourceType === 'PDF' ? FileText : FileImage
    return <li key={resource.resourceId} className='py-4 first:pt-0 last:pb-0'>
      <div className='flex flex-wrap items-start justify-between gap-3'>
        <div className='flex min-w-0 flex-1 basis-48 items-start gap-3'><Icon className='mt-1 h-5 w-5 shrink-0 text-[#1c3873]' aria-hidden /><div className='min-w-0'><p className='break-words text-sm font-medium text-slate-900'>{resource.title || 'Untitled file'}</p><p className='mt-1 text-xs text-slate-600'>{resource.resourceType === 'PDF' ? 'PDF' : 'Image'} · {primary ? 'Main lesson content' : 'Additional resource'}</p></div></div>
        <div className='flex flex-wrap gap-2'>
          <button type='button' disabled={busy} className={buttonClass} onClick={() => setEditResource(resource)}><Pencil className='h-4 w-4' aria-hidden />Edit</button>
          <button type='button' disabled={busy} className={buttonClass} onClick={() => chooseFile({kind:'replace',resource})}><RefreshCw className='h-4 w-4' aria-hidden />Replace</button>
          <button type='button' disabled={busy} className={buttonClass} onClick={() => void downloadResource(resource)} aria-label={`Download ${resource.title || 'resource'}`}><Download className='h-4 w-4' aria-hidden /><span className='sr-only'>Download</span></button>
          <button type='button' disabled={busy || (primary && isPublished)} title={primary && isPublished ? 'Unpublish the lesson before removing its main PDF.' : undefined} className={`${buttonClass} text-red-700`} onClick={() => void deleteResource(resource)} aria-label={`Remove ${resource.title || 'resource'}`}><Trash2 className='h-4 w-4' aria-hidden /><span className='sr-only'>Remove</span></button>
        </div>
      </div>
      {editResource?.resourceId === resource.resourceId && <ResourceEditor key={resource.resourceId} resource={resource} busy={busy} onCancel={() => setEditResource(undefined)} onSave={data => void perform(async () => { await update.mutateAsync({id:resource.resourceId!,data}); setEditResource(undefined) },'Resource details updated.')} />}
    </li>
  }

  return <div className='grid gap-7'>
    <div className='border-b border-slate-200 pb-4'><p className='break-words text-base font-semibold text-[#1c3873]'>{lesson.title}</p><p className='mt-1 text-sm text-slate-600'>{lesson.lessonType === 'VIDEO' ? 'Video lesson' : lesson.lessonType === 'PDF' ? 'PDF lesson' : 'Reading lesson'} · {isPublished ? 'Published' : 'Draft'}</p></div>
    <input ref={inputRef} type='file' hidden onChange={event => { const files = Array.from(event.target.files ?? []); const selection = target.current; if (files.length) void addFiles(files,selection) }} />
    {error && <p role='alert' className='rounded-md border border-red-200 bg-red-50 p-3 text-sm text-red-800'>{error}</p>}
    {busy && <div role='status' className='grid gap-2 text-sm text-slate-700'><span className='flex items-center gap-2'><Loader2 className='h-4 w-4 animate-spin' aria-hidden />{progress === null ? 'Saving changes…' : `${activeFile} · ${progress}%`}</span>{progress !== null && <progress max={100} value={progress} className='h-2 w-full accent-[#1c3873]' />}<span className='text-xs'>Keep this window open until the upload finishes.</span></div>}
    {lesson.lessonType === 'VIDEO' && <section aria-labelledby='main-video-heading' className='grid gap-4'>
      <div><h3 id='main-video-heading' className='text-base font-semibold text-[#1c3873]'>Main video</h3><p className='mt-1 text-sm leading-6 text-slate-600'>One video plays at the top of this lesson. PDFs and images belong in Additional resources below.</p></div>
      {video ? <div className='flex flex-wrap items-start justify-between gap-3'><div className='flex min-w-0 flex-1 basis-48 items-start gap-3'><Video className='mt-1 h-5 w-5 shrink-0 text-[#1c3873]' aria-hidden /><div><p className='break-words text-sm font-medium text-slate-900'>{video.title || 'Lesson video'}</p><p className='mt-1 text-xs text-slate-600'>{video.provider === 'YOUTUBE' ? 'YouTube' : video.provider} · {video.status === 'READY' ? 'Ready to play' : video.status ?? 'Attached'}{video.durationSec ? ` · ${Math.floor(video.durationSec / 60)}m ${video.durationSec % 60}s` : ''}</p></div></div><div className='flex flex-wrap gap-2'><button type='button' disabled={busy} className={buttonClass} onClick={() => setEditVideo(value => !value)}><Pencil className='h-4 w-4' aria-hidden />Edit video</button>{!youtube && <button type='button' disabled={busy || !!pendingUpload} className={buttonClass} onClick={() => chooseFile({kind:'video'})}><RefreshCw className='h-4 w-4' aria-hidden />Replace video</button>}<button type='button' disabled={busy || isPublished} className={`${buttonClass} text-red-700`} onClick={() => void deleteVideo()}><Trash2 className='h-4 w-4' aria-hidden />Remove video</button></div></div> : !pendingUpload && <div className='flex flex-wrap items-center justify-between gap-3'><p className='text-sm text-slate-600'>No video attached.</p>{!youtube && <button type='button' disabled={busy} className={primaryButton} onClick={() => chooseFile({kind:'video'})}><Upload className='h-4 w-4' aria-hidden />Add video</button>}</div>}
      {pendingUpload && <div role='status' className='grid gap-2 rounded-md border border-blue-200 bg-blue-50 p-3 text-sm text-[#1c3873]'><p>{lesson.videoUpload?.filename} · {lesson.videoUpload?.status === 'WAITING' ? 'Upload received; waiting for video processing.' : 'Video processing in progress.'}</p><p>{video ? 'The current video remains available until the replacement is ready.' : 'The video will appear here when processing finishes.'}</p>{!video && <button type='button' disabled={busy || isPublished} onClick={() => void deleteVideo()} className={`${buttonClass} w-fit text-red-700`}>Remove pending upload</button>}</div>}
      {lesson.videoUpload && ['FAILED','EXPIRED'].includes(lesson.videoUpload.status ?? '') && <p role='status' className='text-sm text-red-700'>The last video upload {lesson.videoUpload.status === 'EXPIRED' ? 'expired' : 'failed'}. Upload the video again.{video ? ' Your current video is still attached.' : ''}</p>}
      {(editVideo || (youtube && !video)) && <VideoEditor key={video?.mediaAssetId ?? 'new'} lesson={lesson} busy={busy} youtube={youtube || video?.provider === 'YOUTUBE'} onCancel={video ? () => setEditVideo(false) : undefined} onSave={(title,titleEn,url) => void perform(async () => {
        const sourceId = url ? getYouTubeVideoId(url) : undefined
        if ((youtube || video?.provider === 'YOUTUBE') && !sourceId) throw new Error('Enter a valid YouTube URL or video ID.')
        const data = sourceId ? {title,titleEn,provider:'YOUTUBE' as const,assetType:'VIDEO' as const,providerAssetId:sourceId,playbackId:sourceId,playbackPolicy:'PUBLIC' as const,preferredPlaybackMode:'IFRAME'} : {title,titleEn}
        if (video?.mediaAssetId) await updateMedia.mutateAsync({id:video.mediaAssetId,data})
        else if (sourceId) await createMedia.mutateAsync({lessonId:lesson.lessonId!,...data,provider:'YOUTUBE',providerAssetId:sourceId,assetType:'VIDEO'})
        setEditVideo(false)
      },'Video details saved.')} />}
      {!youtube && <p className='text-xs text-slate-600'>MP4, WebM or MOV · up to 2 GB. Replacing a video starts a new upload.</p>}
      {isPublished && video && <p className='text-xs text-slate-600'>Unpublish the lesson before removing its main video.</p>}
    </section>}
    {(lesson.lessonType === 'PDF' || mainPdf) && <section aria-labelledby='main-pdf-heading' className='grid gap-4'><div><h3 id='main-pdf-heading' className='text-base font-semibold text-[#1c3873]'>Main lesson PDF</h3><p className='mt-1 text-sm leading-6 text-slate-600'>This PDF opens in the main lesson reader in place of a video. Choose one main PDF.</p></div>{mainPdf ? <ul>{renderResource(mainPdf,true)}</ul> : <div className='flex flex-wrap items-center justify-between gap-3'><p className='text-sm text-slate-600'>No main PDF attached. Add one before publishing.</p><button type='button' disabled={busy} className={primaryButton} onClick={() => chooseFile({kind:'primary'})}><Upload className='h-4 w-4' aria-hidden />Add main PDF</button></div>}{isPublished && mainPdf && <p className='text-xs text-slate-600'>Unpublish the lesson before removing its main PDF. You can replace the file while keeping this lesson.</p>}</section>}
    <section aria-labelledby='additional-resources-heading' className='grid gap-4 border-t border-slate-200 pt-6'>
      <header className='flex flex-wrap items-start justify-between gap-3'><div className='min-w-0 flex-1 basis-48'><h3 id='additional-resources-heading' className='text-base font-semibold text-[#1c3873]'>Additional resources <span className='font-normal text-slate-600'>({resources.length})</span></h3><p className='mt-1 text-sm leading-6 text-slate-600'>{lesson.lessonType === 'VIDEO' ? 'Students can choose these files in the reader below the video.' : 'Students can choose these files alongside the main lesson in the reader.'} Add several PDFs or images at once.</p></div><button type='button' disabled={busy} className={buttonClass} onClick={() => chooseFile({kind:'additional'})}><Upload className='h-4 w-4' aria-hidden />Add resources</button></header>
      {resources.length ? <ul className='divide-y divide-slate-200'>{resources.map(resource => renderResource(resource))}</ul> : <p className='text-sm text-slate-600'>No additional resources attached.</p>}
      <p className='text-xs text-slate-600'>PDF, PNG, JPEG or WebP · up to 50 MB per file.</p>
    </section>
  </div>
}

function ResourceEditor({ resource, busy, onCancel, onSave }: { resource: AdminLessonResource; busy: boolean; onCancel: () => void; onSave: (data: UpdateLessonResourceRequest) => void }) {
  const [title,setTitle] = useState(resource.title ?? '')
  const [titleEn,setTitleEn] = useState(resource.titleEn ?? '')
  return <form onSubmit={event => { event.preventDefault(); onSave({title:title.trim(),titleEn:titleEn.trim()}) }} className='mt-4 grid gap-3 rounded-md bg-slate-50 p-4 sm:grid-cols-2'><label className='grid gap-1.5 text-sm font-medium'>Display title<input required maxLength={500} value={title} onChange={event => setTitle(event.target.value)} className='h-11 min-w-0 rounded-md border border-slate-300 bg-white px-3' /></label><label className='grid gap-1.5 text-sm font-medium'>Title (English, optional)<input maxLength={500} value={titleEn} onChange={event => setTitleEn(event.target.value)} className='h-11 min-w-0 rounded-md border border-slate-300 bg-white px-3' /></label><div className='flex flex-wrap justify-end gap-2 sm:col-span-2'><button type='button' disabled={busy} onClick={onCancel} className={buttonClass}>Cancel</button><button disabled={busy || !title.trim()} className={primaryButton}>Save details</button></div></form>
}

function VideoEditor({ lesson, busy, youtube, onCancel, onSave }: { lesson: AdminLessonDetail; busy: boolean; youtube: boolean; onCancel?: () => void; onSave: (title:string,titleEn:string,url:string) => void }) {
  const video = lesson.mediaAsset
  const [title,setTitle] = useState(video?.title ?? lesson.title ?? '')
  const [titleEn,setTitleEn] = useState(video?.titleEn ?? '')
  const [url,setUrl] = useState(video?.provider === 'YOUTUBE' ? getYouTubeWatchUrl(video.providerAssetId ?? video.playbackId ?? video.fileUrl) : '')
  return <form onSubmit={event => { event.preventDefault(); onSave(title.trim(),titleEn.trim(),url) }} className='grid gap-3 rounded-md bg-slate-50 p-4 sm:grid-cols-2'>
    <label className='grid gap-1.5 text-sm font-medium'>Video title<input required value={title} onChange={event => setTitle(event.target.value)} className='h-11 min-w-0 rounded-md border border-slate-300 bg-white px-3' /></label><label className='grid gap-1.5 text-sm font-medium'>Title (English, optional)<input value={titleEn} onChange={event => setTitleEn(event.target.value)} className='h-11 min-w-0 rounded-md border border-slate-300 bg-white px-3' /></label>
    {youtube && <label className='grid gap-1.5 text-sm font-medium sm:col-span-2'>YouTube URL or video ID<input required value={url} onChange={event => setUrl(event.target.value)} placeholder='https://www.youtube.com/watch?v=…' className='h-11 min-w-0 rounded-md border border-slate-300 bg-white px-3' /></label>}
    <div className='flex flex-wrap justify-end gap-2 sm:col-span-2'>{onCancel && <button type='button' disabled={busy} onClick={onCancel} className={buttonClass}>Cancel</button>}<button disabled={busy || !title.trim()} className={primaryButton}>Save video</button></div>
  </form>
}

export function LessonResourceLauncher({ lessonId, onBusyChange }: { lessonId: string; onBusyChange?: (busy: boolean) => void }) {
  const query = useAdminLesson(lessonId,true)
  if (query.isLoading) return <p role='status' className='flex items-center gap-2 py-6 text-sm text-slate-600'><Loader2 className='h-4 w-4 animate-spin' aria-hidden />Loading lesson content…</p>
  if (query.isError || !query.data) return <div role='alert' className='grid justify-items-start gap-3 py-6 text-sm text-red-700'><p>Unable to load lesson content.</p><button type='button' onClick={() => void query.refetch()} className={buttonClass}>Try again</button></div>
  return <LessonResourceManager key={lessonId} lesson={query.data} refetch={() => query.refetch()} onBusyChange={onBusyChange} />
}

export function LessonContentDialog({ lessonId, onClose }: { lessonId: string; onClose: () => void }) {
  const [busy,setBusy] = useState(false)
  return <Dialog open onOpenChange={open => { if (!open && !busy) onClose() }}><DialogContent showCloseButton={!busy} className='max-h-[90dvh] overflow-y-auto sm:max-w-3xl'>
    <DialogHeader className='pr-8'><DialogTitle className='text-xl text-[#1c3873]'>Lesson content</DialogTitle><DialogDescription>Manage the main lesson content and the files students can read alongside it.</DialogDescription></DialogHeader>
    <LessonResourceLauncher lessonId={lessonId} onBusyChange={setBusy} />
  </DialogContent></Dialog>
}
