# Deviations from Figma

Deliberate departures from the Figma design, with the reason for each. Add to this file
whenever a UI decision intentionally diverges from what Figma shows.

## Program title chip strips its trailing type word

The small gold "program" chip (shown on course cards/carousels linking back to the
program) renders the program title with its trailing collection-type word
(Track/Pack/Diploma/Degree) removed, e.g. "Islamic Studies Foundation Track" → "Islamic
Studies Foundation". Figma's chip used the raw title. This is a display-only change — the
underlying `Collection.title` is untouched, and the program page's own `<h1>` still shows
the full title. Implemented in `stripProgramTypeSuffix`
([utils.ts](../apps/web/src/lib/utils.ts)), applied in
[CourseCard.tsx](../apps/web/src/components/public/CourseCard.tsx),
[CourseCarouselSection.tsx](../apps/web/src/components/public/CourseCarouselSection.tsx),
and [SpecialCoursesSection.tsx](../apps/web/src/components/public/SpecialCoursesSection.tsx).

## Course page: Requirements moved below, Prerequisites takes its place

Figma pairs the course page's "Requirements" list side-by-side with the About/Overview
description. It's now moved into its own full-width band positioned just before
Curriculum Structure — the same slot the program page's requirements band occupies. Both
pages now share one component, [RequirementsBand.tsx](../apps/web/src/components/public/RequirementsBand.tsx),
with an `accent` prop (`navy` for programs, `gold` for courses) instead of two
near-identical files. The course variant uses `--color-gold-800` (`#917400`), the darkest
step of the existing Figma-sourced gold token scale in `globals.css` — not an invented hex.

The vacated slot next to the Overview description now shows **Prerequisites** — as actual
hyperlinked prerequisite courses (`course.prerequisiteCourses`), not free text. This is
resolved from the existing `CoursePrerequisite`/`course_prerequisite_links` structured
entity (course template → prerequisite template) via a new `prerequisiteCourses` field on
the public `CourseDetailsResponse`, so each prerequisite links to that course's own
details page (`CourseDetailsService.getPrerequisiteCourses`). The free-text
`CourseTemplate.prerequisites`/`prerequisitesEn` fields are unused by this UI now (they're
unrelated to actual course-to-course prerequisite links).

## Course card badge: self-paced vs. cohort-based

The top-left course card badge no longer shows "Popular"/"Short Course"; it now shows
"Self-paced" or "Cohort-based", driven directly by the course's existing `studyMode`
field. No schema change — `studyMode` was already modeled and already exposed on the
public course list API.

## Course details hero: added cohort-based info chips

For cohort-based courses, the hero now shows (next to the existing level badge, above the
title): a "Cohort-based" chip in the same solid amber (`#b45309`) as the level badge and
the course card's own cohort-based badge, a semester chip (name only — the semester's own
start/end dates were dropped per feedback, since the course's own start/end date chip
already covers dates), a course start/end date chip, and a class-schedule chip (days +
time range).

The first three chips use fields that already existed and were already exposed on the
public course details response (`studyMode`, `semester`, `startsAt`/`endsAt`). The
schedule chip is the one case with no dedicated field anywhere in the schema for "which
days/times classes are held" — rather than adding new schema for it, it's derived on the
frontend from the course's already-published live class items (each one's
`startsAt`/`endsAt`), computed in
[course-schedule.ts](../apps/web/src/lib/course-schedule.ts). This means the schedule
chip only appears once at least one live class has actually been scheduled for the
course, and reflects the pattern of classes scheduled so far rather than a
separately-configured recurring rule.

## Program hero: "Add to cart" → "Enroll"; "Full"/"Term" → "Full"/"Semester"

The program hero's button now says "Enroll" instead of "Add to cart" — label only, for
now; it still adds the program to the cart exactly as before, since a dedicated
enrollment flow hasn't been built. Figma's "Full" vs "Term" price toggle is implemented
as "Full" vs "Semester".

There's no dedicated per-semester price field on `Collection` (only a single total
`priceBdt`), so the "Semester" price is derived by splitting the total price evenly
across the curriculum's distinct terms. The toggle itself only renders when the program's
curriculum actually spans more than one term — a single-term program has nothing to
split, so it only ever shows "Full". Default selection: "Semester" when
`expectedDurationMonths > 12`, otherwise "Full".
