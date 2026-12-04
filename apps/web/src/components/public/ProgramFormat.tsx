'use client'

import Image from 'next/image'

interface ProgramFormatProps {
  title: string
  items: string[]
  imageSrc?: string
}

export function ProgramFormat({ title, items, imageSrc = '/images/program-format-photo.png' }: ProgramFormatProps) {
  if (items.length === 0) return null

  return (
    <section aria-labelledby="program-format-heading" className="w-full bg-white py-20 max-[450px]:py-12">
      <div className="container mx-auto px-5">
        <div className="flex w-full items-center gap-[68px] rounded-xl bg-white p-6 shadow-[0px_2px_6px_0px_rgba(16,24,40,0.06)] max-[750px]:flex-col max-[450px]:p-5">
          <div className="relative aspect-[603/630] w-full max-w-[603px] flex-1 shrink-0 overflow-hidden rounded-xl bg-[#1c3873] max-[750px]:aspect-[16/10] max-[750px]:max-w-full">
            <Image src={imageSrc} alt="" fill className="object-cover" sizes="(max-width: 750px) 100vw, 603px" />
            <div className="pointer-events-none absolute left-[22.9%] top-[69.7%] h-[77.3%] w-[87%]" aria-hidden="true">
              <div className="absolute inset-[-62.3%_-57.79%]">
                <Image src="/images/program-format-glow.svg" alt="" fill className="object-contain" />
              </div>
            </div>
          </div>
          <div className="flex w-full max-w-[311px] shrink-0 flex-col items-start gap-6 max-[750px]:max-w-full">
            <h2
              id="program-format-heading"
              className="m-0 text-[36px] font-semibold leading-[44px] tracking-[0px] text-[#1c3873] font-heading"
            >
              {title}
            </h2>
            <ul className="m-0 flex w-full list-none flex-col items-start gap-4 p-0">
              {items.map((item) => (
                <li key={item} className="flex items-center gap-2 font-sans text-lg font-semibold text-[#5e5f5c]">
                  <Image src="/images/program-format-arrow.svg" alt="" width={32} height={32} aria-hidden="true" className="h-8 w-8 shrink-0" />
                  {item}
                </li>
              ))}
            </ul>
          </div>
        </div>
      </div>
    </section>
  )
}
