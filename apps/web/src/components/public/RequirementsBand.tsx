'use client'

interface RequirementsBandProps {
  title: string
  requirements?: string[]
  accent?: 'navy' | 'gold'
}

const ACCENT_BG: Record<'navy' | 'gold', string> = {
  navy: 'bg-[#1c3873]',
  gold: 'bg-[var(--color-gold-800)]',
}

// Shared by the program page (navy, Figma's original color) and the course page
// (gold/amber, the course page's own accent) so the two stay one component instead
// of two near-identical copies.
export function RequirementsBand({ title, requirements, accent = 'navy' }: RequirementsBandProps) {
  const safeRequirements = requirements ?? []
  if (safeRequirements.length === 0) return null

  return (
    <section aria-labelledby="requirements-band-heading" className={`w-full ${ACCENT_BG[accent]} py-20 max-[450px]:py-12`}>
      <div className="container mx-auto flex flex-col items-start gap-6 px-5">
        <h2
          id="requirements-band-heading"
          className="m-0 text-[36px] font-semibold leading-[44px] tracking-[0px] text-white font-heading max-[450px]:text-[28px] max-[450px]:leading-[34px]"
        >
          {title}
        </h2>
        <ul className="m-0 flex w-full flex-wrap items-center gap-x-8 gap-y-3 p-0">
          {safeRequirements.map((requirement) => (
            <li key={requirement} className="list-disc ms-[27px] font-sans text-lg font-semibold leading-6 text-white marker:text-white">
              {requirement}
            </li>
          ))}
        </ul>
      </div>
    </section>
  )
}
