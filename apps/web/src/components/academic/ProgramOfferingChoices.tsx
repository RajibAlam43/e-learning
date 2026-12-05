'use client'

import Link from 'next/link'
import { useLocale, useTranslations } from 'next-intl'
import type { ProgramOffering } from '@/services/program-curriculum.service'

type ClassTime = { startsAt?: string; endsAt?: string }

export function ProgramOfferingChoices({ title, offerings, enrolled = false, embedded = false, schedules, selectedId, disabled = false, onSelect }: { title: string; offerings: ProgramOffering[]; enrolled?: boolean; embedded?: boolean; schedules?: Record<string, ClassTime[]>; selectedId?: string; disabled?: boolean; onSelect: (courseId: string) => void }) {
  const t = useTranslations('purchase')
  const m = useTranslations('courseManagement')
  const waiver = useTranslations('creditWaiverForm')
  const locale = useLocale()
  function date(value: string, timezone: string, includeYear = false) { return new Intl.DateTimeFormat(locale, { year: includeYear ? 'numeric' : undefined, day: 'numeric', month: 'short', timeZone: timezone }).format(new Date(value)) }
  function time(value: string, timezone: string) { return new Intl.DateTimeFormat(locale, { hour: '2-digit', minute: '2-digit', hourCycle: 'h23', timeZone: timezone }).format(new Date(value)) }
  const content = <>
    <ul aria-label={t('offeringsFor', { title })} className="grid grid-cols-2 gap-2 sm:gap-3 lg:grid-cols-3">{offerings.map(offering => {
      const timezone = offering.timezone || 'Asia/Dhaka'
      const next = offering.courseId ? schedules?.[offering.courseId]?.find(slot => slot.startsAt && new Date(slot.startsAt).getTime() >= Date.now()) : undefined
      const starts = next?.startsAt ?? (offering.studyMode !== 'SELF_PACED' ? offering.startsAt : undefined)
      const ends = next?.endsAt
      return <li key={offering.courseId} className="flex min-w-0 flex-col items-start gap-1 rounded-lg border border-slate-200 p-2 sm:p-3">
        <h4 className="break-words text-xs font-semibold text-[#1c3873] sm:text-sm">{offering.name}</h4>
        <p className="text-[11px] text-slate-600">{offering.semester?.name ?? m(offering.studyMode === 'SELF_PACED' ? 'selfPaced' : 'notRunning')}</p>
        {starts && <p className="flex flex-wrap items-baseline gap-x-1 text-[10px] tabular-nums text-slate-700 sm:text-xs"><time dateTime={starts}>{date(starts, timezone)}</time><span className="whitespace-nowrap">{time(starts, timezone)}{ends ? `–${time(ends, timezone)}` : ''}</span></p>}
        {offering.seatsAvailable != null && <p className="text-[11px] text-slate-600">{t('offeringSeats', { count: offering.seatsAvailable })}</p>}
        {offering.accessExpiresAt && <p className="text-[11px] text-slate-600">{t('accessUntil', { date: date(offering.accessExpiresAt, timezone, true) })}</p>}
        {offering.blockedReason && <p className="break-words text-[11px] leading-4 text-slate-700">{offering.blockedReason}</p>}
        {offering.blockedReason && !!offering.missingPrerequisites?.length && <ul className="grid gap-1 text-[11px]">{offering.missingPrerequisites.map(required => <li key={required.courseTemplateId} className="break-words">{required.title} <Link className="text-[#1c3873] underline" href={`/student/waivers?courseTemplateId=${required.courseTemplateId}`}>{waiver('request')}</Link></li>)}</ul>}
        {!enrolled && offering.slug && offering.blockedReason === 'Insufficient elective credit allowance' && <Link href={`/courses/${offering.slug}/checkout`} className="text-[11px] text-[#1c3873] underline">{t('buySeparately')}</Link>}
        <div className="mt-auto pt-2"><button type="button" disabled={!offering.canRegister || !offering.courseId || disabled} onClick={() => onSelect(offering.courseId!)} aria-pressed={selectedId === offering.courseId} aria-label={t('selectOffering', { title: offering.name ?? title })} className="min-h-8 rounded-md bg-[#1c3873] px-3 py-1 text-xs font-semibold text-white disabled:cursor-not-allowed disabled:opacity-50">{t(selectedId === offering.courseId ? 'offeringSelected' : 'select')}</button></div>
      </li>
    })}</ul>
  </>
  return embedded ? <div>{content}</div> : <details className="mt-3 rounded-lg border border-slate-200 p-3"><summary className="cursor-pointer py-1 text-sm font-semibold text-[#1c3873]">{t('offeringsFor', { title })}</summary><div className="mt-3">{content}</div></details>
}
