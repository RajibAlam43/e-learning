'use client'

import { staffErrorMessage } from '@/lib/staff-errors'
import { useState } from 'react'
import { toast } from 'sonner'
import { useAdminSettings, useUpsertSetting } from '@/hooks/useAdmin'
import { ArticleEditor } from './ArticleEditor'
import { articleHasText, emptyArticle, type ArticleDocument } from './article-document'
import { ThumbnailUploader } from '@/components/admin/shared/ThumbnailUploader'
import type { AboutContent } from './AboutPage'
import bn from '../../../messages/bn.json'
import en from '../../../messages/en.json'

function defaultArticle(text: string): ArticleDocument {
  return {
    type: 'doc',
    content: text.split(/\n\s*\n/).map(paragraph => ({
      type: 'paragraph',
      content: [{ type: 'text', text: paragraph }],
    })),
  }
}

export function AboutEditor() {
  const query = useAdminSettings()
  if (query.isLoading) return <p role="status">Loading About Us content…</p>
  if (query.isError)
    return (
      <p role="alert">
        About Us content could not be loaded.{' '}
        <button className="underline" onClick={() => query.refetch()}>
          Retry
        </button>
      </p>
    )
  const saved = query.data?.find((s) => s.key === 'site.about')
  return (
    <AboutEditorForm
      key={saved?.updatedAt ?? 'new'}
      initial={(saved?.value ?? {}) as AboutContent}
    />
  )
}
function AboutEditorForm({ initial }: { initial: AboutContent }) {
  const [form, setForm] = useState<AboutContent>(() => ({
      ...initial,
      title: initial.title || bn.aboutPage.title,
      body: initial.body ?? defaultArticle(bn.about.description),
      // Keep English optional once a custom Bangla article exists. Until then,
      // both language tabs start with the defaults shown on the public page.
      titleEn: initial.titleEn || (initial.bodyEn ? initial.title : !initial.body ? en.aboutPage.title : undefined),
      bodyEn: initial.bodyEn ?? (!initial.body ? defaultArticle(en.about.description) : undefined),
    })),
    [english, setEnglish] = useState(false),
    [uploading, setUploading] = useState(false),
    [error, setError] = useState(''),
    save = useUpsertSetting()
  async function submit(e: React.FormEvent) {
    e.preventDefault()
    setError('')
    if (uploading) return
    try {
      await save.mutateAsync({
        key: 'site.about',
        data: {
          value: {
            ...form,
            body: form.body ?? emptyArticle(),
            bodyEn: articleHasText(form.bodyEn) ? form.bodyEn : null,
          },
          isPublic: true,
          description: 'About Us article and cover picture',
        },
      })
      toast.success('About Us page saved.')
    } catch (cause) {
      staffErrorMessage(cause)

      setError(
        cause instanceof Error ? cause.message : 'Unable to save About Us.',
      )
    }
  }
  return (
    <form
      onSubmit={submit}
      className="grid min-w-0 gap-5 rounded-xl bg-white p-5 sm:p-6"
    >
      <div>
        <h2 className="font-heading text-xl text-[#1c3873]">
          About Us article
        </h2>
        <p className="mt-2 text-sm text-slate-600">
          The picture and article appear above the directors, advisors and other
          groups. Homepage content stays separate.
        </p>
      </div>
      <div className="flex gap-3">
        <button
          type="button"
          aria-pressed={!english}
          onClick={() => setEnglish(false)}
          className="rounded border px-3 py-2 text-sm aria-pressed:bg-[#dce7fa]"
        >
          Bangla
        </button>
        <button
          type="button"
          aria-pressed={english}
          onClick={() => setEnglish(true)}
          className="rounded border px-3 py-2 text-sm aria-pressed:bg-[#dce7fa]"
        >
          English (optional)
        </button>
      </div>
      <label className="grid gap-2 text-sm font-medium">
        {english ? 'Page title (English)' : 'Page title (Bangla)'}
        <input
          className="h-11 min-w-0 rounded border px-3"
          value={(english ? form.titleEn : form.title) ?? ''}
          onChange={(e) =>
            setForm({
              ...form,
              [english ? 'titleEn' : 'title']: e.target.value,
            })
          }
        />
      </label>
      <ThumbnailUploader
        ownerType="ARTICLE"
        label="Top picture"
        value={form.imageObjectKey}
        previewUrl={form.imageUrl || '/images/about-section-photo.png'}
        onUploadingChange={setUploading}
        onPreviewChange={(url) => setForm((f) => ({ ...f, imageUrl: url }))}
        onChange={(key) =>
          setForm((f) => ({
            ...f,
            imageObjectKey: key ?? '',
            ...(!key ? { imageUrl: '' } : {}),
          }))
        }
      />
      <ArticleEditor
        key={english ? 'en' : 'bn'}
        label={
          english ? 'About Us article (English)' : 'About Us article (Bangla)'
        }
        value={(english ? form.bodyEn : form.body) ?? emptyArticle()}
        onChange={(body) =>
          setForm((f) => ({ ...f, [english ? 'bodyEn' : 'body']: body }))
        }
      />
      {error && (
        <p role="alert" className="text-sm text-red-700">
          {error}
        </p>
      )}
      <div>
        <button
          disabled={uploading || save.isPending}
          className="rounded-lg bg-[#1c3873] px-4 py-3 text-sm font-semibold text-white disabled:opacity-50"
        >
          {save.isPending ? 'Saving…' : 'Save About Us page'}
        </button>
      </div>
    </form>
  )
}
