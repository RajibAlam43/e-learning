import { AboutPage } from '@/components/content/AboutPage'
import { getTranslations } from 'next-intl/server'
export async function generateMetadata() {
  const t = await getTranslations('aboutPage')
  return { title: t('title') }
}
export default function Page() {
  return <AboutPage />
}
