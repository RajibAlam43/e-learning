import { BlogEditorPage } from '@/components/content/BlogEditorPage'
export default async function Page({
  params,
}: {
  params: Promise<{ id: string }>
}) {
  const { id } = await params
  return <BlogEditorPage id={id} basePath="/instructor/blogs" />
}
