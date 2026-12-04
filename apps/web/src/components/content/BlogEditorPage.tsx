'use client'

import { staffErrorMessage } from '@/lib/staff-errors'
import Link from 'next/link'
import { useState } from 'react'
import { useRouter } from 'next/navigation'
import { useQuery, useQueryClient } from '@tanstack/react-query'
import { toast } from 'sonner'
import { ArticleEditor } from './ArticleEditor'
import { BlogArticle } from './BlogArticle'
import { articleHasText, emptyArticle } from './article-document'
import {
  blogService,
  type BlogDraft,
  type BlogPost,
} from '@/services/blog.service'
import { useAuthStore } from '@/store/auth.store'
import { ThumbnailUploader } from '@/components/admin/shared/ThumbnailUploader'
import { blogStatus } from './BlogWorkspace'
export function BlogEditorPage({
  id,
  basePath,
}: {
  id: string
  basePath: string
}) {
  const query = useQuery({
    queryKey: ['blogs', 'edit', id],
    queryFn: () => blogService.get(id),
    enabled: id !== 'new',
    refetchOnWindowFocus: false,
  })
  return (
    <div className="mx-auto max-w-5xl pb-8">
      <Link
        href={basePath}
        className="text-sm text-[#1c3873] underline underline-offset-4"
      >
        Back to blog
      </Link>
      {id !== 'new' && query.isLoading ? (
        <p className="mt-6" role="status">
          Loading article…
        </p>
      ) : query.isError ? (
        <p className="mt-6" role="alert">
          The article could not be loaded.{' '}
          <button className="underline" onClick={() => query.refetch()}>
            Retry
          </button>
        </p>
      ) : (
        <BlogEditorForm
          key={`${id}-${query.data?.revision ?? 0}`}
          post={query.data}
          basePath={basePath}
        />
      )}
    </div>
  )
}
function BlogEditorForm({
  post,
  basePath,
}: {
  post?: BlogPost
  basePath: string
}) {
  const user = useAuthStore((s) => s.user),
    router = useRouter(),
    cache = useQueryClient()
  const admin = !!user?.roles.some((r) => r === 'ADMIN' || r === 'SUPER_ADMIN')
  const initial: BlogDraft = {
    title: post?.title ?? '',
    titleEn: post?.titleEn ?? '',
    slug: post?.slug ?? '',
    authorName: post?.authorName ?? user?.fullName ?? '',
    topicTag: post?.topicTag ?? '',
    excerpt: post?.excerpt ?? '',
    excerptEn: post?.excerptEn ?? '',
    coverObjectKey: post?.coverObjectKey ?? '',
    body: post?.body ?? emptyArticle(),
    bodyEn: post?.bodyEn ?? emptyArticle(),
    revision: post?.revision ?? 0,
  }
  const [form, setForm] = useState(initial),
    [busy, setBusy] = useState(false),
    [uploading, setUploading] = useState(false),
    [error, setError] = useState(''),
    [preview, setPreview] = useState(false),
    [english, setEnglish] = useState(false),
    [note, setNote] = useState(''),
    [coverUrl, setCoverUrl] = useState(post?.coverUrl ?? '')
  const dirty = JSON.stringify(form) !== JSON.stringify(initial)
  const independent =
    admin &&
    !!post &&
    ![post.authorId, post.lastEditorId, post.submitterId].includes(
      user?.id ?? '',
    )
  const input =
    'h-11 w-full min-w-0 rounded-md border border-slate-300 bg-white px-3 text-sm'
  async function save(e: React.FormEvent) {
    e.preventDefault()
    setBusy(true)
    setError('')
    try {
      const result = await blogService.save(post?.id, {
        ...form,
        bodyEn: articleHasText(form.bodyEn) ? form.bodyEn : null,
      })
      cache.setQueryData(['blogs', 'edit', result.id], result)
      cache.invalidateQueries({ queryKey: ['blogs', 'editor'] })
      toast.success('Draft saved. Submit it for approval when ready.')
      if (!post) router.replace(`${basePath}/${result.id}`)
    } catch (cause) {
      staffErrorMessage(cause)

      setError(
        cause instanceof Error ? cause.message : 'Unable to save article.',
      )
    } finally {
      setBusy(false)
    }
  }
  async function action(value: string) {
    if (!post) return
    setBusy(true)
    setError('')
    try {
      const result = await blogService.action(post, value, note)
      cache.setQueryData(['blogs', 'edit', post.id], result)
      cache.invalidateQueries({ queryKey: ['blogs', 'editor'] })
      toast.success(
        value === 'approve'
          ? 'Article published.'
          : value === 'submit'
            ? 'Submitted for approval.'
            : value === 'unpublish'
              ? 'Article unpublished.'
              : 'Changes requested.',
      )
    } catch (cause) {
      staffErrorMessage(cause)

      setError(
        cause instanceof Error ? cause.message : 'Unable to update article.',
      )
    } finally {
      setBusy(false)
    }
  }
  const previewPost: BlogPost = {
    ...post,
    id: post?.id ?? 'preview',
    status: post?.status ?? 'DRAFT',
    authorId: post?.authorId ?? '',
    updatedAt: post?.updatedAt ?? '',
    ...form,
    title: english ? form.titleEn || form.title : form.title,
    authorName: form.authorName,
    body: english ? form.bodyEn : form.body,
    coverUrl,
  }
  return (
    <div className="mt-6 grid gap-6">
      <header>
        <h1 className="font-heading text-3xl text-[#1c3873]">
          {post ? 'Edit article' : 'Write an article'}
        </h1>
        <p className="mt-2 text-sm text-slate-600">
          {post ? blogStatus[post.status] : 'New draft'} · A different admin
          must approve publication.
        </p>
        {post?.status === 'PUBLISHED' && (
          <p className="mt-3 text-sm text-amber-800">
            Saving changes takes this article offline until the revised article
            is approved.
          </p>
        )}
        {post?.reviewNote && (
          <p className="mt-3 rounded-lg bg-white p-4 text-sm">
            Review note: {post.reviewNote}
          </p>
        )}
      </header>
      <div className="flex flex-wrap gap-3">
        <button
          type="button"
          aria-pressed={!english}
          onClick={() => setEnglish(false)}
          className="rounded border bg-white px-3 py-2 text-sm aria-pressed:bg-[#dce7fa]"
        >
          Bangla
        </button>
        <button
          type="button"
          aria-pressed={english}
          onClick={() => setEnglish(true)}
          className="rounded border bg-white px-3 py-2 text-sm aria-pressed:bg-[#dce7fa]"
        >
          English (optional)
        </button>
        <button
          type="button"
          aria-pressed={preview}
          onClick={() => setPreview(!preview)}
          className="ml-auto rounded border bg-white px-3 py-2 text-sm"
        >
          {preview ? 'Return to editor' : 'Preview article'}
        </button>
      </div>
      {preview ? (
        <div className="rounded-xl bg-white p-5 sm:p-8">
          <BlogArticle
            preview
            post={previewPost}
            locale={english ? 'en' : 'bn'}
          />
        </div>
      ) : (
        <form
          onSubmit={save}
          className="grid min-w-0 gap-5 rounded-xl bg-white p-5 sm:p-6"
        >
          <div className="grid gap-4 sm:grid-cols-2">
            <label className="grid gap-2 text-sm font-medium">
              {english ? 'Title (English)' : 'Title (Bangla)'}
              <input
                required={!english}
                maxLength={250}
                className={input}
                value={(english ? form.titleEn : form.title) ?? ''}
                onChange={(e) =>
                  setForm({
                    ...form,
                    [english ? 'titleEn' : 'title']: e.target.value,
                  })
                }
              />
            </label>
            <label className="grid gap-2 text-sm font-medium">
              Article URL slug
              <input
                required
                pattern="[a-z0-9]+(-[a-z0-9]+)*"
                maxLength={250}
                className={input}
                placeholder="my-article-title"
                value={form.slug}
                onChange={(e) => setForm({ ...form, slug: e.target.value })}
              />
            </label>
            <label className="grid gap-2 text-sm font-medium">
              Author name
              <input
                maxLength={200}
                className={input}
                value={form.authorName}
                onChange={(e) =>
                  setForm({ ...form, authorName: e.target.value })
                }
              />
            </label>
            <label className="grid gap-2 text-sm font-medium">
              Topic tag (optional)
              <input
                maxLength={100}
                className={input}
                value={form.topicTag ?? ''}
                onChange={(e) => setForm({ ...form, topicTag: e.target.value })}
              />
            </label>
          </div>
          <label className="grid gap-2 text-sm font-medium">
            {english
              ? 'Short introduction (English)'
              : 'Short introduction (Bangla)'}
            <textarea
              rows={3}
              maxLength={1000}
              className="w-full rounded-md border p-3 text-sm"
              value={(english ? form.excerptEn : form.excerpt) ?? ''}
              onChange={(e) =>
                setForm({
                  ...form,
                  [english ? 'excerptEn' : 'excerpt']: e.target.value,
                })
              }
            />
          </label>
          <ThumbnailUploader
            ownerType="ARTICLE"
            label="Cover picture"
            value={form.coverObjectKey ?? undefined}
            previewUrl={coverUrl || undefined}
            onUploadingChange={setUploading}
            onChange={(key) => {
              setForm((f) => ({ ...f, coverObjectKey: key ?? '' }))
              if (!key) setCoverUrl('')
            }}
            onPreviewChange={setCoverUrl}
          />
          <div>
            <h2 className="mb-2 text-sm font-medium">
              {english ? 'Article (English)' : 'Article (Bangla)'}
            </h2>
            <ArticleEditor
              key={english ? 'en' : 'bn'}
              label={
                english ? 'Article body (English)' : 'Article body (Bangla)'
              }
              value={(english ? form.bodyEn : form.body) ?? emptyArticle()}
              onChange={(body) =>
                setForm((f) => ({ ...f, [english ? 'bodyEn' : 'body']: body }))
              }
            />
          </div>
          <p className="text-sm text-slate-600">
            Enter starts a paragraph; Shift+Enter starts a line within it. The
            public date uses the article’s last update.
          </p>
          <div>
            <button
              disabled={busy || uploading}
              className="rounded-lg bg-[#1c3873] px-4 py-3 text-sm font-semibold text-white disabled:opacity-50"
            >
              {busy ? 'Saving…' : 'Save draft'}
            </button>
          </div>
        </form>
      )}
      {post && (
        <section className="grid gap-4 rounded-xl bg-white p-5 sm:p-6">
          <h2 className="font-heading text-xl text-[#1c3873]">
            Publication and approval
          </h2>
          {dirty && (
            <p className="text-sm text-slate-600">
              Save your changes before submitting or reviewing.
            </p>
          )}
          {post.status === 'PENDING_REVIEW' ? (
            independent ? (
              <>
                <label className="grid gap-2 text-sm font-medium">
                  Review note
                  <textarea
                    maxLength={2000}
                    rows={3}
                    value={note}
                    onChange={(e) => setNote(e.target.value)}
                    className="rounded-md border p-3"
                  />
                </label>
                <div className="flex flex-wrap gap-3">
                  <button
                    type="button"
                    disabled={busy || dirty || uploading}
                    onClick={() => action('approve')}
                    className="rounded-lg bg-[#1c3873] px-4 py-3 text-sm font-semibold text-white disabled:opacity-50"
                  >
                    Approve and publish
                  </button>
                  <button
                    type="button"
                    disabled={busy || dirty || uploading || !note.trim()}
                    onClick={() => action('request-changes')}
                    className="rounded-lg border px-4 py-3 text-sm disabled:opacity-50"
                  >
                    Request changes
                  </button>
                </div>
              </>
            ) : (
              <p className="text-sm text-slate-600">
                Awaiting review by another admin. Authors, editors and
                submitters cannot approve their own work.
              </p>
            )
          ) : post.status !== 'PUBLISHED' ? (
            <button
              type="button"
              disabled={busy || dirty || uploading}
              onClick={() => action('submit')}
              className="justify-self-start rounded-lg bg-[#1c3873] px-4 py-3 text-sm font-semibold text-white disabled:opacity-50"
            >
              Submit for approval
            </button>
          ) : (
            <div className="flex flex-wrap items-center gap-4">
              <Link
                href={`/blogs/${post.slug}`}
                className="text-sm text-[#1c3873] underline"
              >
                Read published article
              </Link>
              <button
                type="button"
                disabled={busy || dirty}
                onClick={() => action('unpublish')}
                className="rounded-lg border px-4 py-3 text-sm disabled:opacity-50"
              >
                Unpublish article
              </button>
            </div>
          )}
        </section>
      )}
      {error && (
        <p role="alert" className="text-sm text-red-700">
          {error}
        </p>
      )}
    </div>
  )
}
