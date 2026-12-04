import Link from 'next/link'
import { cache } from 'react'
import { notFound } from 'next/navigation'
import { getLocale, getTranslations } from 'next-intl/server'
import { createServerApiClient } from '@/lib/server-api-client'
import { isNotFoundError } from '@/services/public-server.service'
import { PublicDetailUnavailable } from '@/components/public/PublicDetailUnavailable'
import { BlogArticle } from '@/components/content/BlogArticle'
import { detailMetadata } from '@/lib/detail-metadata'
import type { BlogPost } from '@/services/blog.service'
export const dynamic = 'force-dynamic'
const getPost = cache(
  async (slug: string, locale: string) =>
    (
      await createServerApiClient(undefined, locale).get<BlogPost>(
        `/public/blogs/${encodeURIComponent(slug)}`,
      )
    ).data,
)
type Props = { params: Promise<{ slug: string }> }
export async function generateMetadata({ params }: Props) {
  const { slug } = await params
  const locale = await getLocale()
  try {
    const post = await getPost(slug, locale)
    return detailMetadata(
      post.title,
      post.excerpt ?? undefined,
      `/blogs/${post.slug}`,
      post.coverUrl ?? undefined,
      'article',
    )
  } catch {
    return { robots: { index: false, follow: false } }
  }
}
export default async function Page({ params }: Props) {
  const { slug } = await params,
    locale = await getLocale(),
    t = await getTranslations('blog')
  let post: BlogPost
  try {
    post = await getPost(slug, locale)
  } catch (error) {
    if (isNotFoundError(error)) notFound()
    return <PublicDetailUnavailable />
  }
  return (
    <main className="container mx-auto px-5 py-10 md:py-14">
      <div className="mx-auto mb-8 max-w-4xl">
        <Link
          href="/blogs"
          className="text-sm text-[#1c3873] underline underline-offset-4"
        >
          {t('allArticles')}
        </Link>
      </div>
      <BlogArticle post={post} locale={locale} />
    </main>
  )
}
