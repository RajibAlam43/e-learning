'use client'

import { useLocale, useTranslations } from 'next-intl'

export interface EnrollmentCoverage {
  type: 'PROGRAM' | 'SEMESTER' | 'PAYMENT' | 'FREE'
  enrollmentId?: string; sourceId?: string; name?: string; nameEn?: string; programType?: string; credits?: number
}

export function EnrollmentCoverageNote({ coverage, price }: { coverage?: EnrollmentCoverage; price?: number }) {
  const t = useTranslations('purchase')
  const locale = useLocale()
  if (!coverage) return null
  const name = locale === 'en' ? coverage.nameEn || coverage.name || '' : coverage.name || coverage.nameEn || ''
  return <p className="mt-1 text-xs leading-5 text-[#49608f]">{coverage.type === 'PROGRAM'
    ? t('coveredByProgram', { name, type: t(`programType.${coverage.programType || 'BUNDLE'}`) })
    : coverage.type === 'SEMESTER' ? t('coveredBySemester', { name })
      : coverage.type === 'FREE' ? t('freeCourse')
        : price != null ? t('coursePayment', { amount: `${price.toLocaleString(locale)} BDT` }) : null}</p>
}
