import Image from 'next/image'
import { ArticleBody } from './ArticleBody'
import type { BlogPost } from '@/services/blog.service'
export function BlogArticle({
  post,
  locale = 'bn',
  preview = false,
}: {
  post: BlogPost
  locale?: string
  preview?: boolean
}) {
  const Title = preview ? 'h2' : 'h1'
  return (
    <article className="mx-auto max-w-4xl break-words [overflow-wrap:anywhere]">
      {post.coverUrl && (
        <div className="relative mb-8 aspect-[16/9] overflow-hidden rounded-xl bg-slate-100">
          <Image
            src={post.coverUrl}
            alt={post.title}
            fill
            sizes="(max-width: 896px) 100vw, 896px"
            className="object-cover"
            priority
          />
        </div>
      )}
      {post.topicTag && (
        <p className="mb-3 text-sm font-medium text-[#8c7355]">
          {post.topicTag}
        </p>
      )}
      <Title className="text-balance font-heading text-3xl font-semibold leading-tight text-[#1c3873] md:text-4xl">
        {post.title}
      </Title>
      <div className="mt-4 mb-8 flex flex-wrap gap-x-4 gap-y-2 text-sm text-slate-600">
        <span>{post.authorName}</span>
        {post.updatedAt && (
          <time dateTime={post.updatedAt}>
            {new Intl.DateTimeFormat(locale, {
              dateStyle: 'long',
              timeZone: 'Asia/Dhaka',
            }).format(new Date(post.updatedAt))}
          </time>
        )}
      </div>
      <ArticleBody document={post.body} />
    </article>
  )
}
