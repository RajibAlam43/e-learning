# Course definitions and offerings

The admin **Create course** screen creates a course definition (blueprint). Academic
credits, prerequisite relationships and program requirements refer to this definition,
so completing another offering of the same course does not award duplicate credits.

| Data | Blueprint | Offering |
| --- | --- | --- |
| Academic credits and prerequisite relationships | Authoritative | Read from definition |
| Title, descriptions, thumbnail, outcomes, requirements, categories | Starter values | Independent copy |
| Advertised lesson/video/quiz/live-class counts | Starter values | Independently editable |
| Sections, lessons, quizzes, resources, live-class placeholders | Starter curriculum | Independent copy, initially unpublished |
| Instructors, announcements, pricing, access duration | None | Owned by offering |
| Semester, registration window, teaching dates, timezone, capacity | None | Cohort offerings only |

Blueprint changes never update existing offering content. Teachers manage only their
assigned offerings; all assigned teachers have equal access. Pricing, enrollment
settings and academic definition changes remain administrative actions.

Admins and assigned teachers can use **Switch** beside a scheduled live class in
the curriculum or live-class list. Paste one HTTPS meeting URL and save. It replaces
the class's participant and host links, including existing registrants' personal
links, without recreating the class or changing its schedule or registrations.
The meeting uses manual delivery; switching and starting it do not call the meeting
provider. Finished and ongoing classes cannot be switched.

## Cohort courses

Creation opens **Overview**, **Curriculum** and **Offerings** on the blueprint.
No cohort offering is created automatically. In Offerings, choose a semester and
start with blueprint content, no curriculum, or an existing offering's curriculum.
Copied curriculum starts unpublished. Each offering opens its own Overview,
Curriculum, Instructors and Announcements tabs. Its settings include pricing,
registration and teaching dates, timezone, capacity and access duration.

Upcoming/running/past describes the delivery dates; draft/published describes
visibility. These are separate states. Program requirements can include a blueprint
before any offering exists; students register only for actual available offerings.

## Self-paced courses

Creation also makes one internal learning offering. Admins and teachers open that
course directly, with no extra offering-creation step. Semester, cohort dates,
timezone and capacity are prohibited. Pricing and optional access duration belong
to the learning course. Program details show its curriculum and direct Details or
enrollment action, without an **Offerings** section, including when unavailable.

## Validation and preview

Both the creation form and API reject inappropriate fields. Credits are required
and use positive half-credit increments. Drafts may be incomplete. Publishing a new
managed offering requires its description, thumbnail, category, instructor,
pricing/free setting and published curriculum; cohort publication also requires
valid teaching dates and timezone. Preview works on both a blueprint and an
offering. Blueprint preview includes starter drafts; offering preview follows
student publication/release rules. Preview creates no enrollment, progress,
assessment attempt or attendance. All preview notices and management navigation
sit outside the bordered student content.

## Staff error reporting

Admin and instructor API failures show the server's safe business error and field
validation messages in a persistent panel. Copy error details includes the action,
time, status and request reference. The same generated reference appears in the
`X-Request-ID` header, problem response and API logs. A successful retry of that
action clears its prior error. Network errors and timeouts explain the situation
without inventing a server reference. Unexpected failures retain a safe summary
and reference; stack traces, SQL and credentials are not sent to the browser.

## API and migration compatibility

New admin screens use `/admin/course-blueprints` for definition creation/editing
and `/{id}/offerings` for delivery creation. Existing curriculum endpoints accept
the appropriate definition or offering owner ID. Existing `/admin/courses` clients
retain their legacy convenience-creation contract; the new screens do not use it.
Stricter publication rules apply to newly managed courses, preserving legacy
publication behavior during migration.

Flyway V42 backfills definition metadata while preserving existing offerings,
content, assignments and enrollments. Program memberships now have an explicit
definition and optional actual offering reference. Their historical primary-key
column name remains for compatibility and must not be interpreted as an offering
foreign key. Non-credit legacy bundles continue targeting actual offerings.

Apply V42 through the normal migration deployment before deploying the API. No
hosted migration or deployment is performed by local development verification.

## Lesson readers and content management

PDF lessons open their main file directly below the breadcrumb and title. Additional
PDFs and images share the reader's compact file picker. Video lessons keep the existing lesson heading and full content-width video.
Overview and Resources share a tab row beneath it, with an icon-only completion
control. Supplementary files load into a shorter reader when Resources is selected. PDF controls include page
selection, previous/next, zoom and fit to width; images support zoom. The file
picker and reader controls share one 52-pixel toolbar on desktop and mobile. Scroll
chaining lets the page continue toward the video after the reader reaches its top. An external-open
icon provides a separate-tab fallback. Loading and file errors stay within the reader.
The existing signed private URLs and enrollment/release permissions still apply.

PDF rendering uses React-PDF/PDF.js. The exact installed PDF.js worker, fonts, CMaps
and WASM assets are copied locally by `predev`/`prebuild`; no CDN worker is required.
The Docker source build includes this copy script. Private-bucket CORS must permit
browser GET/HEAD from the frontend origin, as documented in the deployment runbook.

The shared admin/teacher Content window separates **Main video / Main lesson PDF**
from **Additional resources**. Staff can edit display titles, replace files and remove
attachments. Additional resources support multiple-file selection (PDF/PNG/JPEG/WebP,
50 MB each); videos accept MP4/WebM/MOV up to 2 GB. Main PDFs are attached explicitly
as primary content. Replacing a resource preserves its ID, title, ordering and purpose.
Free YouTube lessons can attach supplementary files too.

The window remains open during uploads, displays progress, and polls video processing
status after upload. `DELETE /admin/lessons/{lessonId}/video` removes the lesson's media
attachment and tracked pending uploads, with assignment-scoped authorization. A
published lesson must be unpublished before its main video or PDF is removed.
Late processing callbacks cannot recreate removed video attachments. Removing a video
from a lesson does not delete provider files shared by other copied offerings.


The learner keeps the existing GII typography, colors, header and floating navigation.
Course content stays in the right sidebar on wide screens. Below 1280 pixels, the
left dashboard navigation moves into its existing drawer first. Course content stays
on the right until the viewport is below 960 pixels, then becomes a tab beside
Overview and Resources. Its width scales from 256 to 384 pixels, and the student
learner uses smaller page gutters to leave more room for the lesson. Other dashboard
pages retain their original breakpoint. The lesson
title remains above the media. There is no lesson Review tab.
