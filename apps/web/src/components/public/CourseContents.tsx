'use client'

import { useTranslations } from 'next-intl'
import { BookOpen, CircleHelp, Clock, MonitorPlay, Users } from 'lucide-react'

interface CourseContentsProps {
  lessonCount?: number
  videoCount?: number
  quizCount?: number
  recordedHoursCount?: number
  liveSessionCount?: number
}

export function CourseContents({
  lessonCount = 0,
  videoCount = 0,
  quizCount = 0,
  recordedHoursCount,
  liveSessionCount,
}: CourseContentsProps) {
  const t = useTranslations('courses.detail')
  const hours = recordedHoursCount ?? 0
  const liveSessions = liveSessionCount ?? 0

  const hasContent = lessonCount > 0 || videoCount > 0 || quizCount > 0 || hours > 0 || liveSessions > 0
  if (!hasContent) return null

  const items = [
    { key: 'lessons', title: t('contentsTitle.lessonsTotal', { count: lessonCount }), description: t('contentsTitle.learnAtYourPace'), Icon: BookOpen },
    { key: 'videos', title: t('contentsTitle.videosTotal', { count: videoCount }), description: t('contentsTitle.learnAtYourPace'), Icon: MonitorPlay },
    { key: 'quizzes', title: t('contentsTitle.quizSets', { quizzes: quizCount }), description: t('contentsTitle.practiceWhatYouLearn'), Icon: CircleHelp },
    { key: 'live', title: t('contentsTitle.liveSession', { liveSessions }), description: t('contentsTitle.interactiveSession'), Icon: Users },
    ...(hours > 0 ? [{ key: 'hours', title: t('contentsTitle.hoursLectures', { hours }), description: t('contentsTitle.learnAtYourPace'), Icon: Clock }] : []),
  ]

  return (
    <section className="flex w-full py-20 bg-[#fdfcf8] max-[450px]:py-12">
      <div className="container mx-auto px-5 flex-col items-start">
        <div className="flex w-full flex-col gap-6">
          <header className="flex w-full flex-col gap-2">
            <h2 className="mt-[-1px] text-[36px] font-normal leading-[44px] tracking-[0px] text-[#1c3873] font-heading max-[450px]:text-[28px] max-[450px]:leading-[34px]">
              {t('contentsTitle.title')}
            </h2>
          </header>

          <div
            className="flex w-full flex-wrap gap-4 max-[450px]:flex-col rounded-2xl"
            style={{
              boxShadow:
                '0px 3px 8px #6e5f0d40, 0px 14px 14px #6e5f0d36, 0px 31px 19px #6e5f0d21, 0px 55px 22px #6e5f0d0a, 0px 86px 24px transparent',
            }}
            role="list"
            aria-label="Course content highlights"
          >
            {items.map(({ key, title, description, Icon }, i) => (
              <article
                key={key}
                className="group flex min-w-[180px] flex-1 flex-col items-center gap-4 rounded-xl bg-[#735c00] px-6 py-8 shadow-[inset_0px_8px_24px_#d4af37] max-[450px]:min-w-0 max-[450px]:py-6 transition-all duration-300 hover:brightness-110 opacity-0 animate-fade-in-up"
                role="listitem"
                style={{ animationDelay: `${i * 100}ms` }}
              >
                <div className="flex h-12 w-12 items-center justify-center rounded-xl bg-[linear-gradient(180deg,rgba(255,255,255,1)_0%,rgba(255,255,255,0)_100%)] transition-transform duration-300 group-hover:scale-110">
                  <Icon aria-hidden="true" className="h-[25px] w-[25px] text-[#735c00]" />
                </div>
                <div className="flex flex-col items-center gap-1">
                  <h3 className="text-center text-lg font-medium leading-7 text-white font-sans">
                    {title}
                  </h3>
                  <p className="text-center text-xs font-normal leading-5 text-white/90 font-sans">
                    {description}
                  </p>
                </div>
              </article>
            ))}
          </div>
        </div>
      </div>
    </section>
  )
}
