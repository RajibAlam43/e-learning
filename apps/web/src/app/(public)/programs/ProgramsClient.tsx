'use client'

import { useState, useEffect, useCallback } from 'react'
import Image from 'next/image'
import Link from 'next/link'
import { ChevronDown, ChevronRight, Layers, Users, GraduationCap, SlidersHorizontal, X } from 'lucide-react'
import { useTranslations } from 'next-intl'
import { usePublicCollections } from '@/hooks/useCourses'
import { Pagination } from '@/components/shared/Pagination'
import { ErrorState } from '@/components/shared/ErrorState'
import { EmptyState } from '@/components/shared/EmptyState'
import type { CollectionType } from '@/services/collection.service'
import type { CollectionSummary } from '@/types'

const SORT_OPTIONS = [
  { value: 'publishedAt,desc', labelKey: 'newest' },
  { value: 'title,asc', labelKey: 'alphabeticalAZ' },
  { value: 'title,desc', labelKey: 'alphabeticalZA' },
  { value: 'priceBdt,asc', labelKey: 'priceLow' },
  { value: 'priceBdt,desc', labelKey: 'priceHigh' },
] as const

const PROGRAM_TYPES: readonly CollectionType[] = ['PACK', 'TRACK', 'DIPLOMA', 'DEGREE']

function TypeFilterContent({ value, onChange }: { value: CollectionType | ''; onChange: (val: CollectionType | '') => void }) {
  const t = useTranslations('courses')
  const [open, setOpen] = useState(true)

  return (
    <div className="self-stretch rounded-lg bg-white flex flex-col items-start p-4 gap-4 transition-all duration-200 hover:shadow-[0px_2px_6px_rgba(16,24,40,0.04)]">
      <div className="self-stretch flex items-center justify-between gap-5">
        <span className="leading-6 font-semibold text-[#262626] font-sans">{t('programs.filters.type')}</span>
        <button
          type="button"
          onClick={() => setOpen(!open)}
          aria-expanded={open}
          className="cursor-pointer border-none p-0 bg-transparent h-6 w-6 flex items-center justify-center transition-transform duration-200"
        >
          <ChevronDown className={`h-6 w-6 text-[#71717a] transition-transform duration-200 ${open ? '' : '-rotate-90'}`} />
        </button>
      </div>
      <div className="self-stretch h-px bg-[#e8f0ff]" />
      {open && (
        <div className="self-stretch flex flex-col items-start gap-3">
          {PROGRAM_TYPES.map((type) => (
            <button
              key={type}
              type="button"
              onClick={() => onChange(value === type ? '' : type)}
              className="flex items-center gap-3 cursor-pointer border-none bg-transparent p-0 group"
            >
              <input type="radio" name="program-type" checked={value === type} readOnly className="m-0 h-4 w-4 cursor-pointer accent-[#1c3873]" />
              <span className="text-sm leading-[150%] text-[#667085] font-sans transition-colors group-hover:text-[#1c3873]">
                {t(`programs.types.${type}`)}
              </span>
            </button>
          ))}
        </div>
      )}
    </div>
  )
}

interface TypeFilterProps {
  value: CollectionType | ''
  onChange: (val: CollectionType | '') => void
  mobileOpen: boolean
  onMobileClose: () => void
}

// Mirrors CourseFiltersSidebar's responsive pattern: an inline sidebar on
// large screens, collapsing to a slide-in drawer + overlay below `lg` so the
// filter never competes with the card grid for row width on narrow viewports.
function TypeFilter({ value, onChange, mobileOpen, onMobileClose }: TypeFilterProps) {
  const t = useTranslations('courses')

  return (
    <>
      <aside className="hidden w-[220px] shrink-0 flex-col items-start gap-3 text-base text-[#262626] font-sans lg:flex">
        <TypeFilterContent value={value} onChange={onChange} />
        {value && (
          <button type="button" onClick={() => onChange('')} className="self-stretch h-11 flex items-center justify-center gap-2 rounded-lg border border-solid border-[#e5e5e5] bg-white text-sm leading-5 font-medium text-[#667085] cursor-pointer transition-all duration-200 hover:bg-[#f5f5f5] hover:text-[#1c3873] font-sans">
            <X className="h-4 w-4" />{t('filters.clear')}
          </button>
        )}
      </aside>

      {mobileOpen && (
        <div className="fixed inset-0 z-50 bg-black/40 transition-opacity duration-300 lg:hidden" onClick={onMobileClose} />
      )}

      {mobileOpen && (
        <div
          id="mobile-program-filters"
          role="dialog"
          aria-modal="true"
          aria-label={t('filters.title')}
          className="fixed inset-y-0 left-0 z-50 flex w-[280px] flex-col gap-4 overflow-y-auto bg-white p-5 shadow-xl lg:hidden animate-slide-in-left"
        >
          <div className="flex items-center justify-between">
            <span className="font-sans text-base font-semibold text-[#1b1c1a]">{t('filters.title')}</span>
            <button type="button" onClick={onMobileClose} aria-label={`Close ${t('filters.title')}`} className="cursor-pointer transition-colors hover:text-[#1b1c1a] text-[#5e5f5c]">
              <X className="h-5 w-5" />
            </button>
          </div>
          <TypeFilterContent value={value} onChange={onChange} />
          {value && (
            <button type="button" onClick={() => { onChange(''); onMobileClose() }} className="flex w-full items-center justify-center gap-2 rounded-lg border border-[#e5e5e5] px-4 py-2.5 font-sans text-sm font-medium text-[#5e5f5c] transition-colors hover:bg-[#f5f5f5] cursor-pointer">
              <X className="h-4 w-4" />{t('filters.clear')}
            </button>
          )}
        </div>
      )}
    </>
  )
}

function ProgramCard({ program }: { program: CollectionSummary }) {
  const t = useTranslations('courses')

  const priceParts = program.priceBdt === 0
    ? { amount: t('card.free'), unit: '' }
    : program.priceBdt != null
      ? { amount: program.priceBdt.toLocaleString(), unit: ' BDT' }
      : { amount: 'TBA', unit: '' }

  return (
    <article className="group flex flex-1 flex-col items-start relative bg-white overflow-hidden rounded-lg transition-all duration-300 hover:shadow-[0px_8px_24px_rgba(16,24,40,0.12)] hover:-translate-y-1">
      <div className="relative h-[200px] w-full shrink-0 overflow-hidden sm:h-[220px] md:h-[249px]">
        {program.thumbnailUrl ? (
          <Image
            src={program.thumbnailUrl}
            alt={program.title ?? 'Program'}
            fill
            sizes="(max-width: 700px) 100vw, (max-width: 900px) 50vw, 33vw"
            className="object-cover transition-transform duration-500 group-hover:scale-105"
          />
        ) : (
          <div className="flex h-full w-full items-center justify-center bg-[#e5e5e5]">
            <GraduationCap className="h-12 w-12 text-[#a3a3a3]" />
          </div>
        )}
        {program.collectionType && (
          <span className="absolute top-4 left-4 z-[1] rounded-[4px] flex items-center justify-center py-1 px-2 text-xs leading-5 font-medium font-sans bg-[#f5f3ff] text-[#8b5cf6] transition-transform duration-300 group-hover:scale-105">
            {t(`programs.types.${program.collectionType}`)}
          </span>
        )}
      </div>

      <div className="flex w-full flex-col items-start gap-3 p-4 sm:p-5 md:gap-4 md:p-6">
        <header className="flex flex-col items-start gap-1 w-full">
          <h2 className="self-stretch font-heading text-lg font-medium leading-7 text-[#1c3873] sm:text-xl sm:leading-8">
            <Link href={`/programs/${program.slug}`} className="no-underline transition-colors duration-300 hover:text-[#3b82f6]">
              {program.title}
            </Link>
          </h2>
          {program.shortDescription && (
            <p className="self-stretch text-sm leading-[150%] text-[#5e5f5c] font-sans overflow-hidden text-ellipsis line-clamp-2">
              {program.shortDescription}
            </p>
          )}
        </header>

        <dl className="flex flex-wrap items-start content-start gap-x-3 gap-y-2 self-stretch">
          {program.courseCount != null && (
            <div className="inline-flex items-center gap-1">
              <dt className="sr-only">courses</dt>
              <dd className="inline-flex items-center gap-1 m-0">
                <Layers className="h-4 w-4 text-[#6b6b68]" />
                <span className="font-sans text-sm leading-[150%] text-[#6b6b68]">
                  {t('programs.courseCount', { count: program.courseCount })}
                </span>
              </dd>
            </div>
          )}
          {program.instructorNames && program.instructorNames.length > 0 && (
            <div className="inline-flex min-w-0 items-center gap-1">
              <dt className="sr-only">instructors</dt>
              <dd className="inline-flex min-w-0 items-center gap-1 m-0">
                <Users className="h-4 w-4 shrink-0 text-[#6b6b68]" />
                <span className="truncate font-sans text-sm leading-[150%] text-[#6b6b68]">
                  {program.instructorNames.join(', ')}
                </span>
              </dd>
            </div>
          )}
        </dl>

        <div className="flex w-full items-center justify-between gap-3 self-stretch">
          <p className="font-sans text-base font-semibold leading-6 text-[#806600] whitespace-nowrap">
            {priceParts.amount}{priceParts.unit && <span className="font-normal">{priceParts.unit}</span>}
          </p>
          <Link
            href={`/programs/${program.slug}`}
            className="inline-flex h-10 shrink-0 items-center justify-center gap-2 rounded-[6px] px-4 py-2.5 font-sans text-sm font-semibold leading-6 text-white no-underline cursor-pointer transition-all duration-300 hover:shadow-[0px_4px_12px_rgba(79,103,216,0.4)] hover:brightness-110 bg-[linear-gradient(19.99deg,#4f67d8,#3a4fc2_60%,#2e3fa8)] shadow-[inset_0px_-1px_0px_rgba(0,0,0,0.18),inset_0px_1px_0px_rgba(255,255,255,0.12)]"
          >
            {t('card.seeDetails')}
            <ChevronRight className="h-5 w-5 transition-transform duration-300 group-hover:translate-x-0.5" />
          </Link>
        </div>
      </div>
    </article>
  )
}

function ProgramCardSkeleton() {
  return (
    <div className="flex flex-1 flex-col items-start bg-white overflow-hidden min-w-[232px] max-w-[402px]">
      <div className="skeleton-shimmer h-[249px] w-full" />
      <div className="flex flex-col gap-4 p-6 w-full">
        <div className="skeleton-shimmer h-5 w-[220px] rounded" />
        <div className="skeleton-shimmer h-4 w-full rounded" />
        <div className="skeleton-shimmer h-4 w-[160px] rounded" />
        <div className="skeleton-shimmer h-11 w-full rounded-md" />
      </div>
    </div>
  )
}

export default function ProgramsClient() {
  const t = useTranslations('courses')
  const [sortValue, setSortValue] = useState('publishedAt,desc')
  const [sortOpen, setSortOpen] = useState(false)
  const [currentPage, setCurrentPage] = useState(0)
  const ITEMS_PER_PAGE = 9

  const [typeFilter, setTypeFilter] = useState<CollectionType | ''>('')
  const [mobileFiltersOpen, setMobileFiltersOpen] = useState(false)

  // Filter changes reset pagination so users never land on an empty later page.
  // eslint-disable-next-line react-hooks/set-state-in-effect
  useEffect(() => { setCurrentPage(0) }, [typeFilter, sortValue])

  const { data, isLoading, isError, error, refetch } = usePublicCollections({
    page: currentPage,
    size: ITEMS_PER_PAGE,
    type: typeFilter || undefined,
    sort: [sortValue],
  })
  const programs = data?.content ?? []
  const totalPages = data?.totalPages ?? 1
  const totalElements = data?.totalElements ?? 0

  useEffect(() => {
    if (!sortOpen) return
    const handler = () => setSortOpen(false)
    document.addEventListener('click', handler)
    return () => document.removeEventListener('click', handler)
  }, [sortOpen])

  const handlePageChange = useCallback((page: number) => {
    setCurrentPage(page)
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }, [])

  const sortLabel = SORT_OPTIONS.find((s) => s.value === sortValue)
    ? t(`sort.${SORT_OPTIONS.find((s) => s.value === sortValue)!.labelKey}`)
    : t('sort.newest')

  return (
    <div className="w-full relative min-h-screen bg-[#f5f5f5]">
      <div className="w-full h-[200px] bg-cover bg-center bg-no-repeat sm:h-[240px] md:h-[282px]" style={{ backgroundImage: "url('/images/programs-header-bg.png')" }}>
        <div className="mx-auto max-w-[1440px] flex flex-col gap-2 px-4 pt-14 sm:gap-3 sm:px-5 sm:pt-16 md:pt-20 lg:px-10">
          <h1 className="text-[28px] font-medium leading-[34px] tracking-[-1px] text-white font-heading sm:text-[36px] sm:leading-[42px] md:text-[48px] md:leading-[56px]">{t('programs.title')}</h1>
          <p className="text-sm leading-5 text-white/80 font-sans sm:text-base sm:leading-6">{t('programs.subtitle')}</p>
        </div>
      </div>

      <main className="w-full -mt-6 pb-12 sm:-mt-8 md:-mt-10 md:pb-20">
        <div className="mx-auto max-w-[1440px] flex flex-row gap-3 px-4 sm:px-5 lg:px-10">
          <TypeFilter
            value={typeFilter}
            onChange={setTypeFilter}
            mobileOpen={mobileFiltersOpen}
            onMobileClose={() => setMobileFiltersOpen(false)}
          />

          <section className="flex min-w-0 flex-1 flex-col gap-3 md:gap-4">
            <header className="flex w-full items-center justify-between rounded-lg bg-white py-2 pl-4 pr-2 shadow-[0px_2px_6px_rgba(16,24,40,0.06)] sticky top-0 z-10 sm:pl-6">
              <div className="flex items-center gap-2">
                <button
                  type="button"
                  onClick={() => setMobileFiltersOpen(true)}
                  aria-expanded={mobileFiltersOpen}
                  aria-controls="mobile-program-filters"
                  className="flex h-9 items-center justify-center gap-1.5 rounded-lg border border-[#e5e5e5] bg-[#f5f5f5] px-3 font-sans text-sm font-medium text-[#1b1c1a] transition-colors hover:bg-[#e8ebf1] cursor-pointer lg:hidden"
                >
                  <SlidersHorizontal className="h-4 w-4" />
                  <span>{t('filters.title')}</span>
                </button>
                <span className="hidden text-base font-medium leading-6 text-[#71717a] sm:inline">
                  {t('showing', { count: totalElements })}
                </span>
              </div>
              <div className="flex items-center gap-2 sm:gap-3 text-sm font-sans">
                <span className="hidden leading-5 text-[#71717a] sm:inline">{t('sort.label')}</span>
                <div className="relative">
                  <button type="button" onClick={(e) => { e.stopPropagation(); setSortOpen(!sortOpen) }} className="flex items-center gap-2 rounded-lg bg-[#f5f5f5] border border-[#e5e5e5] px-[11px] py-2 text-base text-[#1b1c1a] cursor-pointer transition-colors hover:bg-[#e8ebf1]">
                    {sortLabel}
                    <ChevronDown className={`h-4 w-4 text-[#5e5f5c] transition-transform duration-200 ${sortOpen ? 'rotate-180' : ''}`} />
                  </button>
                  {sortOpen && (
                    <div onClick={(e) => e.stopPropagation()} className="absolute right-0 top-full z-50 mt-1 min-w-[200px] rounded-lg border border-[#e5e5e5] bg-white py-1 shadow-lg">
                      {SORT_OPTIONS.map((opt) => (
                        <button key={opt.value} type="button" onClick={() => { setSortValue(opt.value); setSortOpen(false) }} className={`block w-full px-4 py-2 text-left font-sans text-sm transition-colors cursor-pointer ${sortValue === opt.value ? 'bg-[#1c3873] text-white' : 'text-[#1b1c1a] hover:bg-[#f5f5f5]'}`}>
                          {t(`sort.${opt.labelKey}`)}
                        </button>
                      ))}
                    </div>
                  )}
                </div>
              </div>
            </header>

            {isError && !data ? (
              <ErrorState message={error?.message ?? t('errors.loadFailed')} onRetry={() => refetch()} />
            ) : (
              <>
                <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 md:gap-[12px] xl:grid-cols-3">
                  {isLoading ? Array.from({ length: 6 }).map((_, i) => <ProgramCardSkeleton key={i} />) : programs.map((program) => <ProgramCard key={program.id} program={program} />)}
                </div>
                {!isLoading && programs.length === 0 && (
                  <EmptyState title={t('empty')} />
                )}
                {!isLoading && totalPages > 1 && (
                  <div className="flex justify-center pt-6 md:pt-8">
                    <Pagination currentPage={currentPage} totalPages={totalPages} onPageChange={handlePageChange} />
                  </div>
                )}
              </>
            )}
          </section>
        </div>
      </main>
    </div>
  )
}
