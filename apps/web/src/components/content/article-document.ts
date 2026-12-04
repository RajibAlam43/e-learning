import type { JSONContent } from '@tiptap/core'
export type ArticleDocument = JSONContent
export const emptyArticle = (): ArticleDocument => ({
  type: 'doc',
  content: [{ type: 'paragraph' }],
})
export function articleHasText(doc?: ArticleDocument | null): boolean {
  return !!doc && (!!doc.text?.trim() || !!doc.content?.some(articleHasText))
}
export function safeArticleLink(value: unknown): string | undefined {
  if (
    typeof value !== 'string' ||
    value.length > 2000 ||
    /[\u0000-\u001f]/.test(value)
  )
    return
  try {
    const url = new URL(value)
    if (['https:', 'http:', 'mailto:'].includes(url.protocol)) return value
  } catch {}
}
export const articleStyles =
  'article-content max-w-[75ch] text-base leading-7 text-[#434a54] [&_p]:my-4 [&_h2]:mb-4 [&_h2]:mt-8 [&_h2]:font-heading [&_h2]:text-2xl [&_h2]:font-semibold [&_h2]:text-[#1c3873] [&_h3]:mb-3 [&_h3]:mt-6 [&_h3]:font-heading [&_h3]:text-xl [&_h3]:font-semibold [&_h3]:text-[#1c3873] [&_ul]:my-4 [&_ul]:list-disc [&_ul]:pl-6 [&_ol]:my-4 [&_ol]:list-decimal [&_ol]:pl-6 [&_li]:my-1 [&_li_p]:my-1 [&_blockquote]:my-6 [&_blockquote]:border-l [&_blockquote]:border-[#8c7355] [&_blockquote]:pl-5 [&_blockquote]:italic [&_a]:text-blue-700 [&_a]:underline [&_a]:underline-offset-4 [&_hr]:my-8 [&_[data-spacing=compact]]:my-2 [&_[data-spacing=normal]]:my-4 [&_[data-spacing=spacious]]:my-8 [&_strong]:font-bold [&_em]:italic [&_u]:underline [&_s]:line-through'
