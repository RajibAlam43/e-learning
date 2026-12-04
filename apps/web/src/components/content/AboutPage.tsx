'use client'
import Image from 'next/image'
import { useLocale, useTranslations } from 'next-intl'
import { usePublicSettings } from '@/hooks/useSettings'
import { useFaculty } from '@/services/faculty.service'
import { FacultyPersonCard } from '@/components/public/faculty/FacultyPersonCard'
import { ArticleBody } from './ArticleBody'
import type { ArticleDocument } from './article-document'
export interface AboutContent {
  title?: string
  titleEn?: string
  imageUrl?: string
  imageObjectKey?: string
  body?: ArticleDocument
  bodyEn?: ArticleDocument
}
export function AboutPage() {
  const t = useTranslations('aboutPage'),
    ta = useTranslations('about'),
    tf = useTranslations('faculty'),
    locale = useLocale(),
    query = usePublicSettings(),
    people = useFaculty()
  const settings = (query.data?.find((s) => s.key === 'site.about')?.value ??
    {}) as AboutContent
  const english = locale === 'en' && settings.bodyEn
  const title = english ? settings.titleEn || settings.title : settings.title
  return (
    <main className="container mx-auto px-5 py-10 md:py-14">
      <article className="mx-auto max-w-4xl break-words [overflow-wrap:anywhere]">
        <div className="relative mb-8 aspect-[16/9] overflow-hidden rounded-xl bg-slate-100">
          <Image
            src={settings.imageUrl || '/images/about-section-photo.png'}
            alt={title || t('title')}
            fill
            sizes="(max-width:896px) 100vw, 896px"
            className="object-cover"
            priority
          />
        </div>
        <h1 className="mb-8 font-heading text-3xl font-semibold text-[#1c3873] md:text-4xl">
          {title || t('title')}
        </h1>
        {query.isLoading ? (
          <p role="status">{t('loading')}</p>
        ) : query.isError ? (
          <p role="alert">
            {t('error')}{' '}
            <button className="underline" onClick={() => query.refetch()}>
              {tf('retry')}
            </button>
          </p>
        ) : settings.body ? (
          <ArticleBody document={english ? settings.bodyEn : settings.body} />
        ) : (
          <p className="whitespace-pre-line text-base leading-8 text-slate-600">
            {ta('description')}
          </p>
        )}
      </article>
      <div className="mt-16">
        {people.isLoading ? (
          <p role="status">{tf('loading')}</p>
        ) : people.isError ? (
          <p role="alert">
            {tf('error')}{' '}
            <button className="underline" onClick={() => people.refetch()}>
              {tf('retry')}
            </button>
          </p>
        ) : (
          people.data?.map((group) => (
            <section
              key={group.id}
              className="mb-12"
              aria-labelledby={`about-group-${group.id}`}
            >
              <h2
                id={`about-group-${group.id}`}
                className="mb-6 font-heading text-2xl font-semibold text-[#1c3873]"
              >
                {group.name}
              </h2>
              <div className="grid gap-5 sm:grid-cols-2 xl:grid-cols-3">
                {group.members?.map((person) => (
                  <FacultyPersonCard key={person.id} person={person} />
                ))}
              </div>
            </section>
          ))
        )}
      </div>
    </main>
  )
}
