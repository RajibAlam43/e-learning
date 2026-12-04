import type { Metadata } from 'next'
import { notFound } from 'next/navigation'
import { getLocale, getTranslations } from 'next-intl/server'
import { getServerCollection, isNotFoundError } from '@/services/public-server.service'
import { detailMetadata } from '@/lib/detail-metadata'
import { collectionJsonLd, serializeJsonLd } from '@/lib/json-ld'
import { PublicDetailUnavailable } from '@/components/public/PublicDetailUnavailable'
import ProgramDetailClient from './ProgramDetailClient'

type Props = { params: Promise<{ slug: string }> }

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  const { slug } = await params
  const locale = await getLocale()
  const t = await getTranslations('publicDetail')
  try {
    const program = await getServerCollection(slug, locale)
    return detailMetadata(program.title || t('program'), program.shortDescription || program.description, `/programs/${encodeURIComponent(slug)}`, program.thumbnailUrl)
  } catch (error) {
    return { title: isNotFoundError(error) ? t('programNotFound') : t('unavailable'), robots: { index: false, follow: false } }
  }
}

export default async function ProgramDetailPage({ params }: Props) {
  const { slug } = await params
  const locale = await getLocale()
  let program
  try {
    program = await getServerCollection(slug, locale)
  } catch (error) {
    if (isNotFoundError(error)) notFound()
    return <PublicDetailUnavailable />
  }
  if (!program) notFound()
  return (
    <>
      <script type="application/ld+json" dangerouslySetInnerHTML={{ __html: serializeJsonLd(collectionJsonLd(program)) }} />
      <ProgramDetailClient slug={slug} initialData={program} />
    </>
  )
}
