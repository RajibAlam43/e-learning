import assert from 'node:assert/strict'
import { test } from 'node:test'
import { deriveClassSchedule } from '../src/lib/course-schedule.ts'

test('shows saved weekly class times without requiring scheduled live classes', () => {
  assert.deepEqual(deriveClassSchedule({ timezone: 'Asia/Dhaka', weeklyTimetable: [
    { dayOfWeek: 'FRIDAY', startsAt: '08:00', endsAt: '09:00' },
  ] }), [{ days: 'Fri', time: '8:00 AM – 9:00 AM' }])
})

test('groups shared times and keeps different times attached to their own days', () => {
  assert.deepEqual(deriveClassSchedule({ weeklyTimetable: [
    { dayOfWeek: 'FRIDAY', startsAt: '08:00', endsAt: '09:00' },
    { dayOfWeek: 'MONDAY', startsAt: '08:00', endsAt: '09:00' },
    { dayOfWeek: 'WEDNESDAY', startsAt: '18:00', endsAt: '19:00' },
  ] }), [
    { days: 'Mon & Fri', time: '8:00 AM – 9:00 AM' },
    { days: 'Wed', time: '6:00 PM – 7:00 PM' },
  ])
})

test('older courses still derive their schedule from published live classes', () => {
  assert.deepEqual(deriveClassSchedule({ timezone: 'Asia/Dhaka', sections: [{ items: [{
    itemType: 'LIVE_CLASS', liveClass: { scheduled: true, startsAt: '2026-12-11T02:00:00Z', endsAt: '2026-12-11T03:00:00Z' },
  }] }] }), [{ days: 'Fri', time: '8:00 AM – 9:00 AM' }])
  assert.deepEqual(deriveClassSchedule({}), [])
})
