import Image from 'next/image'
import Link from 'next/link'
import { Briefcase, Clock, GraduationCap, Users, ChevronRight } from 'lucide-react'
import { useTranslations } from 'next-intl'
import type { FacultyMember } from '@/services/faculty.service'

export function FacultyPersonCard({ person }: { person: FacultyMember }) {
  const t = useTranslations('faculty')
  return <article className="group flex min-w-0 flex-1 flex-col items-start overflow-hidden rounded-lg bg-white transition-all duration-300 hover:shadow-[0px_8px_24px_rgba(16,24,40,0.12)] hover:-translate-y-1 motion-reduce:transform-none motion-reduce:transition-none">
    <div className="relative h-[200px] w-full shrink-0 overflow-hidden sm:h-[220px] md:h-[230px]">
      {person.photoUrl
        ? <Image src={person.photoUrl} alt={person.name ?? ''} fill sizes="(max-width: 639px) 100vw, (max-width: 1023px) 50vw, 33vw" className="object-cover object-top transition-transform duration-500 group-hover:scale-105" />
        : <div className="grid h-full w-full place-items-center bg-[#edf2fc] text-5xl font-semibold text-[#1c3873]" aria-hidden="true">{person.name?.trim().charAt(0) ?? '?'}</div>}
      {person.expertiseArea && <span className="absolute top-4 left-4 z-10 inline-flex items-center justify-center rounded-[4px] bg-[#f4f9ff] px-2 py-1 font-sans text-xs font-medium leading-5 text-[#3b82f6]">{person.expertiseArea}</span>}
    </div>
    <div className="flex w-full flex-1 flex-col items-start gap-3 p-4 sm:p-5 md:gap-4 md:p-6">
      <header className="flex w-full flex-col items-start gap-1">
        {person.title && <div className="inline-flex items-center gap-1"><Briefcase className="h-4 w-4 text-[#af840b]" aria-hidden="true" /><span className="font-sans text-sm leading-[150%] text-[#1c3873]">{person.title}</span></div>}
        <h3 className="self-stretch break-words font-heading text-lg font-medium leading-7 text-[#1c3873] sm:text-xl sm:leading-8">{person.instructorId ? <Link href={`/instructors/${person.instructorId}`} aria-label={`${t('viewProfile')}: ${person.name}`} className="no-underline transition-colors duration-300 hover:text-[#3b82f6] focus-visible:outline-2 focus-visible:outline-offset-4">{person.name}</Link> : person.name}</h3>
        {person.institution && <div className="inline-flex items-center gap-1"><GraduationCap className="h-4 w-4 text-[#6b6b68]" aria-hidden="true" /><span className="font-sans text-sm leading-[150%] text-[#6b6b68]">{person.institution}</span></div>}
      </header>
      {(person.yearsExperience != null || person.studentsCount != null) && (
        <dl className="flex flex-wrap items-start content-start gap-x-3 gap-y-2 self-stretch">
          {person.yearsExperience != null && <div className="inline-flex items-center gap-1"><Clock className="h-4 w-4 text-[#6b6b68]" aria-hidden="true" /><span className="font-sans text-sm leading-[150%] text-[#6b6b68]">{t('yearsExperience', { count: person.yearsExperience })}</span></div>}
          {person.studentsCount != null && <div className="inline-flex items-center gap-1"><Users className="h-4 w-4 text-[#6b6b68]" aria-hidden="true" /><span className="font-sans text-sm leading-[150%] text-[#6b6b68]">{t('studentsCount', { count: person.studentsCount })}</span></div>}
        </dl>
      )}
      {person.bio && <p className="whitespace-pre-line break-words font-sans text-sm leading-6 text-[#5e5f5c] line-clamp-3">{person.bio}</p>}
      <div className="mt-auto flex w-full flex-wrap items-center justify-between gap-x-3 gap-y-2 self-stretch pt-1">
        {person.specialties && person.specialties.length > 0
          ? <div className="flex flex-wrap gap-1.5">{person.specialties.slice(0, 2).map(s => <span key={s} className="rounded-full bg-[#fffbeb] px-2.5 py-1 font-sans text-xs font-semibold text-[#876103]">{s}</span>)}</div>
          : <span />}
        {person.instructorId
          ? <Link href={`/instructors/${person.instructorId}`} className="inline-flex h-10 shrink-0 items-center justify-center gap-2 rounded-[6px] bg-[linear-gradient(20deg,#4f67d8_0%,#3a4fc2_46.8%,#2e3fa8_78%)] px-4 py-2.5 font-sans text-sm font-semibold leading-6 text-white no-underline shadow-[inset_0_1px_0_rgba(255,255,255,0.12),inset_0_-1px_0_rgba(0,0,0,0.18)] transition-all duration-300 hover:brightness-110 hover:shadow-[0px_4px_12px_rgba(79,103,216,0.4)] sm:h-[46px] sm:text-base">{t('viewProfile')}<ChevronRight className="h-5 w-5 transition-transform duration-300 group-hover:translate-x-0.5 sm:h-6 sm:w-6" aria-hidden="true" /></Link>
          : <span className="font-sans text-sm text-[#a3a3a3]">{t('noPublicProfile')}</span>}
      </div>
    </div>
  </article>
}
