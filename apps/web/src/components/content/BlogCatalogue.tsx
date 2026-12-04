'use client'
import Image from 'next/image'
import Link from 'next/link'
import { useState } from 'react'
import { useLocale, useTranslations } from 'next-intl'
import { useQuery } from '@tanstack/react-query'
import { blogService } from '@/services/blog.service'
import { PageHeader } from '@/components/shared/PageHeader'
export function BlogCatalogue() {
  const [page, setPage] = useState(0),
    locale = useLocale(),
    t = useTranslations('blog')
  const query = useQuery({
    queryKey: ['blogs', 'public', locale, page],
    queryFn: () => blogService.list(page, 12, locale),
  })
  return (
    <main className="min-h-screen bg-white pb-16">
      <PageHeader title={t('title')} description={t('intro')} />
      <div className="container mx-auto px-5 py-10">
        {query.isLoading ? (
          <p role="status">{t('loading')}</p>
        ) : query.isError ? (
          <p role="alert">
            {t('error')}{' '}
            <button className="underline" onClick={() => query.refetch()}>
              {t('retry')}
            </button>
          </p>
        ) : !query.data?.content.length ? (
          <p>{t('empty')}</p>
        ) : (
          <div className="grid gap-x-6 gap-y-10 sm:grid-cols-2 lg:grid-cols-3">
            {query.data.content.map((post) => (
              <article key={post.id} className="min-w-0 break-words [overflow-wrap:anywhere]">
                <Link
                  href={`/blogs/${post.slug}`}
                  className="group block no-underline"
                >
                  <div className="relative mb-4 aspect-[16/10] overflow-hidden rounded-lg bg-[#edf2fc]">
                    {post.coverUrl && (
                      <Image
                        src={post.coverUrl}
                        alt={post.title}
                        fill
                        sizes="(max-width:640px) 100vw, (max-width:1024px) 50vw, 33vw"
                        className="object-cover transition-transform group-hover:scale-105 motion-reduce:transform-none"
                      />
                    )}
                  </div>
                  {post.topicTag && (
                    <p className="mb-2 text-sm text-[#8c7355]">
                      {post.topicTag}
                    </p>
                  )}
                  <h2 className="break-words font-heading text-2xl font-semibold text-[#1c3873] group-hover:underline">
                    {post.title}
                  </h2>
                  <p className="mt-2 text-sm text-slate-600">
                    {post.authorName} ·{' '}
                    <time dateTime={post.updatedAt}>
                      {new Intl.DateTimeFormat(locale, {
                        dateStyle: 'medium',
                        timeZone: 'Asia/Dhaka',
                      }).format(new Date(post.updatedAt))}
                    </time>
                  </p>
                  {post.excerpt && (
                    <p className="mt-3 line-clamp-3 text-sm leading-6 text-slate-600">
                      {post.excerpt}
                    </p>
                  )}
                  <span className="mt-3 inline-block text-sm font-semibold text-[#1c3873]">
                    {t('readArticle')}
                  </span>
                </Link>
              </article>
            ))}
          </div>
        )}
        {!!query.data && query.data.totalPages > 1 && (
          <nav
            aria-label={t('pages')}
            className="mt-10 flex items-center justify-center gap-4"
          >
            <button
              disabled={page === 0}
              onClick={() => setPage(page - 1)}
              className="rounded border px-3 py-2 disabled:opacity-40"
            >
              {t('previous')}
            </button>
            <span>
              {page + 1} / {query.data.totalPages}
            </span>
            <button
              disabled={page + 1 >= query.data.totalPages}
              onClick={() => setPage(page + 1)}
              className="rounded border px-3 py-2 disabled:opacity-40"
            >
              {t('next')}
            </button>
          </nav>
        )}
      </div>
    </main>
  )
}
