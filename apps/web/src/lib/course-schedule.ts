import type { CourseDetails } from '@/types'

const WEEKDAY_ORDER = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun']

export interface ClassSchedule {
  days: string
  time: string
}

// Deviates from Figma: there is no dedicated "class days/times" field anywhere in the
// schema. This derives the recurring day/time pattern from the course's already-published
// live class items (each section item's liveClass.startsAt/endsAt), which the public course
// details API already returns, instead of adding new schema for it.
export function deriveClassSchedule(course: CourseDetails): ClassSchedule | null {
  const timeZone = course.timezone || 'UTC'
  const liveClasses = (course.sections ?? [])
    .flatMap((section) => section.items ?? [])
    .filter((item) => item.itemType === 'LIVE_CLASS' && item.liveClass?.scheduled && item.liveClass.startsAt && item.liveClass.endsAt)
    .map((item) => item.liveClass!)

  if (liveClasses.length === 0) return null

  const dayFormatter = new Intl.DateTimeFormat('en-US', { weekday: 'short', timeZone })
  const timeFormatter = new Intl.DateTimeFormat('en-US', { hour: 'numeric', minute: '2-digit', hour12: true, timeZone })

  const days = new Set<string>()
  const timeRangeCounts = new Map<string, number>()

  for (const liveClass of liveClasses) {
    const start = new Date(liveClass.startsAt!)
    const end = new Date(liveClass.endsAt!)
    days.add(dayFormatter.format(start))
    const range = `${timeFormatter.format(start)} – ${timeFormatter.format(end)}`
    timeRangeCounts.set(range, (timeRangeCounts.get(range) ?? 0) + 1)
  }

  const sortedDays = WEEKDAY_ORDER.filter((day) => days.has(day))
  const mostCommonTime = [...timeRangeCounts.entries()].sort((a, b) => b[1] - a[1])[0]?.[0] ?? ''

  if (sortedDays.length === 0 || !mostCommonTime) return null

  return { days: sortedDays.join(' & '), time: mostCommonTime }
}

export function formatCourseDate(iso: string | undefined, timeZone: string): string {
  if (!iso) return ''
  const date = new Date(iso)
  if (!Number.isFinite(date.getTime())) return ''
  return new Intl.DateTimeFormat('en-US', { month: 'short', day: 'numeric', year: 'numeric', timeZone }).format(date)
}
