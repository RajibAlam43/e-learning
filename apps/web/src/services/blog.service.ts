import { apiClient } from '@/lib/api-client'
import type { ArticleDocument } from '@/components/content/article-document'
export interface BlogPost {
  id: string
  title: string
  titleEn?: string | null
  slug: string
  excerpt?: string | null
  excerptEn?: string | null
  coverObjectKey?: string | null
  coverUrl?: string | null
  body?: ArticleDocument | null
  bodyEn?: ArticleDocument | null
  status: 'DRAFT' | 'PENDING_REVIEW' | 'CHANGES_REQUESTED' | 'PUBLISHED'
  authorId: string
  authorName: string
  topicTag?: string | null
  lastEditorId?: string
  submitterId?: string
  reviewerId?: string
  reviewNote?: string | null
  publishedAt?: string | null
  updatedAt: string
  revision: number
}
export interface BlogPage {
  content: BlogPost[]
  totalPages: number
  totalElements: number
}
export type BlogDraft = Pick<
  BlogPost,
  | 'title'
  | 'titleEn'
  | 'slug'
  | 'excerpt'
  | 'excerptEn'
  | 'coverObjectKey'
  | 'body'
  | 'bodyEn'
  | 'revision'
  | 'authorName'
  | 'topicTag'
>
export const blogService = {
  list: async (page = 0, size = 12, locale = 'bn') =>
    (
      await apiClient.get<BlogPage>('/public/blogs', {
        params: { page, size },
        headers: { 'Accept-Language': locale },
      })
    ).data,
  manage: async (page = 0, section = 'writing') =>
    (
      await apiClient.get<BlogPage>('/editor/blogs', {
        params: { page, size: 24, section },
      })
    ).data,
  get: async (id: string) =>
    (await apiClient.get<BlogPost>(`/editor/blogs/${id}`)).data,
  save: async (id: string | undefined, data: BlogDraft) =>
    (
      await (id
        ? apiClient.put<BlogPost>(`/editor/blogs/${id}`, data)
        : apiClient.post<BlogPost>('/editor/blogs', data))
    ).data,
  action: async (post: BlogPost, action: string, note = '') =>
    (
      await apiClient.post<BlogPost>(`/editor/blogs/${post.id}/${action}`, {
        revision: post.revision,
        note,
      })
    ).data,
}
