import { BlogCatalogue } from '@/components/content/BlogCatalogue'
import { getTranslations } from 'next-intl/server'
export async function generateMetadata() {
  const t = await getTranslations('blog')
  return { title: t('title'), description: t('intro') }
}
export default function Page() {
  return <BlogCatalogue />
}
