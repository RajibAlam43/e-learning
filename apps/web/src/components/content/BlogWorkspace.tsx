'use client'
import Link from 'next/link'
import { useState } from 'react'
import { useQuery } from '@tanstack/react-query'
import { useAuthStore } from '@/store/auth.store'
import { blogService } from '@/services/blog.service'
export const blogStatus = {
  DRAFT: 'Draft',
  PENDING_REVIEW: 'Awaiting approval',
  CHANGES_REQUESTED: 'Changes requested',
  PUBLISHED: 'Published',
}
export function BlogWorkspace({ basePath }: { basePath: string }) {
  const [section, setSection] = useState<'writing' | 'approvals'>('writing'),
    [page, setPage] = useState(0)
  const admin = useAuthStore((s) =>
    s.user?.roles.some((r) => r === 'ADMIN' || r === 'SUPER_ADMIN'),
  )
  const query = useQuery({
    queryKey: ['blogs', 'editor', section, page],
    queryFn: () => blogService.manage(page, section),
  })
  return (
    <div className="mx-auto grid max-w-5xl gap-6 pb-8">
      <header className="flex flex-wrap items-start justify-between gap-4">
        <div>
          <h1 className="font-heading text-3xl text-[#1c3873]">Blog</h1>
          <p className="mt-2 max-w-prose text-sm text-slate-600">
            Write articles and track their publication. A different admin must
            approve every article.
          </p>
        </div>
        <Link
          href={`${basePath}/new`}
          className="rounded-lg bg-[#1c3873] px-4 py-3 text-sm font-semibold text-white"
        >
          Write an article
        </Link>
      </header>
      <nav aria-label="Blog sections" className="flex gap-2 border-b pb-3">
        {(['writing', 'approvals'] as const).map((value) => (
          <button
            key={value}
            type="button"
            aria-current={section === value ? 'page' : undefined}
            onClick={() => {
              setSection(value)
              setPage(0)
            }}
            className={`min-h-11 rounded-md px-4 text-sm font-medium ${section === value ? 'bg-[#1c3873] text-white' : 'bg-white text-[#1c3873]'}`}
          >
            {value === 'writing' ? 'Writing' : 'Approvals'}
          </button>
        ))}
      </nav>
      <p className="text-sm text-slate-600">
        {section === 'writing'
          ? admin
            ? 'Manage articles and drafts from all authors.'
            : 'Your articles and drafts.'
          : admin
            ? 'Review submitted articles. Your own articles and articles you edited need another admin.'
            : 'Track articles you have submitted to an admin for approval.'}
      </p>
      {query.isLoading ? (
        <p role="status">Loading articles…</p>
      ) : query.isError ? (
        <p role="alert">
          Articles could not be loaded.{' '}
          <button className="underline" onClick={() => query.refetch()}>
            Retry
          </button>
        </p>
      ) : !query.data?.content.length ? (
        <p className="rounded-xl bg-white p-6 text-slate-600">
          {section === 'writing'
            ? 'No articles yet. Start by writing your first draft.'
            : 'No articles awaiting approval.'}
        </p>
      ) : (
        <ul className="divide-y rounded-xl bg-white px-5">
          {query.data.content.map((post) => (
            <li
              key={post.id}
              className="flex flex-wrap items-center justify-between gap-4 py-5"
            >
              <div className="min-w-0">
                <h2 className="break-words font-semibold text-[#1c3873]">
                  {post.title}
                </h2>
                <p className="mt-1 text-sm text-slate-600">
                  {post.authorName} · {blogStatus[post.status]}
                  {post.topicTag ? ` · ${post.topicTag}` : ''}
                </p>
                {post.reviewNote && (
                  <p className="mt-2 max-w-prose text-sm">{post.reviewNote}</p>
                )}
              </div>
              <Link
                href={`${basePath}/${post.id}`}
                className="rounded-md border px-4 py-2 text-sm text-[#1c3873]"
              >
                {section === 'approvals' && admin
                  ? 'Review article'
                  : 'Open article'}
              </Link>
            </li>
          ))}
        </ul>
      )}
      {!!query.data && query.data.totalPages > 1 && (
        <nav
          aria-label="Article pages"
          className="flex items-center justify-center gap-4"
        >
          <button
            disabled={page === 0}
            onClick={() => setPage(page - 1)}
            className="rounded border px-3 py-2 disabled:opacity-40"
          >
            Previous
          </button>
          <span>
            {page + 1} / {query.data.totalPages}
          </span>
          <button
            disabled={page + 1 >= query.data.totalPages}
            onClick={() => setPage(page + 1)}
            className="rounded border px-3 py-2 disabled:opacity-40"
          >
            Next
          </button>
        </nav>
      )}
    </div>
  )
}
