'use client'

import Image from 'next/image'

export interface ProgramHighlightItem {
  key: string
  icon: string
  value: string
  label: string
}

interface ProgramHighlightsProps {
  title: string
  subtitle?: string
  items: ProgramHighlightItem[]
}

export function ProgramHighlights({ title, subtitle, items }: ProgramHighlightsProps) {
  if (items.length === 0) return null

  return (
    <section aria-labelledby="program-highlights-heading" className="w-full bg-[#fdfcf8] py-20 max-[450px]:py-12">
      <div className="container mx-auto flex flex-col items-start gap-6 px-5">
        <header className="flex flex-col items-start gap-1">
          <h2
            id="program-highlights-heading"
            className="mt-[-1px] text-[36px] font-semibold leading-[44px] tracking-[0px] text-[#1c3873] font-heading max-[450px]:text-[28px] max-[450px]:leading-[34px]"
          >
            {title}
          </h2>
          {subtitle && <p className="font-sans text-base text-[#5e5f5c]">{subtitle}</p>}
        </header>

        <div className="grid w-full grid-cols-2 gap-4 sm:grid-cols-3 lg:grid-cols-5">
          {items.map(({ key, icon, value, label }) => (
            <article
              key={key}
              className="flex flex-col items-center justify-center gap-6 rounded-xl bg-[#1c3873] px-6 py-10 shadow-[inset_0px_8px_24px_0px_#2d60cb]"
            >
              <div className="flex h-12 w-12 items-center justify-center rounded-xl bg-[linear-gradient(to_bottom,#ffffff_62.5%,rgba(255,255,255,0)_100%)]">
                <Image src={icon} alt="" width={32} height={32} className="h-8 w-8" />
              </div>
              <div className="flex flex-col items-center gap-1 text-center">
                <span className="font-sans text-lg font-semibold leading-6 text-white">{value}</span>
                <span className="font-sans text-xs font-normal uppercase tracking-wide text-[#e3e2df]">{label}</span>
              </div>
            </article>
          ))}
        </div>
      </div>
    </section>
  )
}

export const PROGRAM_HIGHLIGHT_ICONS: Record<'degreeType' | 'totalCredits' | 'degreeTitle' | 'duration' | 'payment', string> = {
  degreeType: '/images/program-highlight-degree-type.svg',
  totalCredits: '/images/program-highlight-total-credits.svg',
  degreeTitle: '/images/program-highlight-degree-title.svg',
  duration: '/images/program-highlight-duration.svg',
  payment: '/images/program-highlight-payment.svg',
}
