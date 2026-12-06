import type { CourseDetails } from '@/types'

const WEEKDAY_ORDER = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun']

export interface ClassSchedule {
  days: string
  time: string
}

export function deriveClassSchedule(course: CourseDetails): ClassSchedule[] {
  if (course.weeklyTimetable?.length) {
    const formatter = new Intl.DateTimeFormat('en-US', { hour: 'numeric', minute: '2-digit', hour12: true, timeZone: 'UTC' })
    const groups = new Map<string, Set<string>>()
    for (const slot of course.weeklyTimetable) {
      if (!slot.dayOfWeek || !slot.startsAt || !slot.endsAt) continue
      const day = slot.dayOfWeek[0] + slot.dayOfWeek.slice(1, 3).toLowerCase()
      const start = new Date(`2000-01-01T${slot.startsAt}Z`)
      const end = new Date(`2000-01-01T${slot.endsAt}Z`)
      if (!WEEKDAY_ORDER.includes(day) || !Number.isFinite(start.getTime()) || !Number.isFinite(end.getTime())) continue
      const time = `${formatter.format(start)} – ${formatter.format(end)}`
      const days = groups.get(time) ?? new Set<string>()
      days.add(day)
      groups.set(time, days)
    }
    if (groups.size) return [...groups].map(([time, days]) => ({ days: WEEKDAY_ORDER.filter(day => days.has(day)).join(' & '), time }))
  }
  const timeZone = course.timezone || 'UTC'
  const liveClasses = (course.sections ?? [])
    .flatMap((section) => section.items ?? [])
    .filter((item) => item.itemType === 'LIVE_CLASS' && item.liveClass?.scheduled && item.liveClass.startsAt && item.liveClass.endsAt)
    .map((item) => item.liveClass!)

  if (liveClasses.length === 0) return []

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

  if (sortedDays.length === 0 || !mostCommonTime) return []

  return [{ days: sortedDays.join(' & '), time: mostCommonTime }]
}

export function formatCourseDate(iso: string | undefined, timeZone: string): string {
  if (!iso) return ''
  const date = new Date(iso)
  if (!Number.isFinite(date.getTime())) return ''
  return new Intl.DateTimeFormat('en-US', { month: 'short', day: 'numeric', year: 'numeric', timeZone }).format(date)
}
