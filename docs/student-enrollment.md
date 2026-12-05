# Student enrollment and offering timetables

The student Enrollment page has Semester enroll, Program enroll for purchased
programs, Self enroll, and Credit waiver tabs. Checkout uses a shared page for multiple individual courses,
one full program, or one semester pass, with prices visible before sign-in.

## Semester passes and guided enrollment

A semester pass buys an allowance for a dated academic semester. The default is
18 credits. After confirmed payment, Semester enroll proposes up to 15 credits
for a chosen program, leaving 3 credits for the student's own choices. The program
from checkout is preselected and is remembered with the purchased pass.

The planner follows explicit curriculum semester numbers, then mandatory-course
priority and course position. It skips recognized completed credits, existing
access, unavailable offerings and courses with unmet prerequisites. It can advance
to later curriculum semesters when prerequisites permit, while earlier unfinished
requirements remain outstanding. It tries alternative compatible batches before
skipping a course for timetable conflicts. Unavailable choices are skipped; operational rules are not shown in student copy.

Students review the proposed courses and confirm Sign up for classes. The server
rechecks the exact offering IDs, eligibility, capacity, timetable and remaining
allowance before saving atomically. Existing registrations are preserved, and
repeated guided enrollment does not allocate another fifteen credits. Automatically
assigned credits are tracked separately from manual choices.

## Manual course selection

Self enroll combines the former Semester and Course by course tools. Students
filter by program, curriculum semester, category or study mode, and search courses.
Ineligible courses are hidden by default; a toggle reveals their unmet prerequisites
and other blocking reasons. Filters preserve selections outside the filtered view.

Funding is automatic: purchased program coverage, then an eligible semester pass,
then the listed course price. A semester allowance covers whole courses that fit;
there is no per-credit overage fee. Self enroll and checkout identify the funding
source for each course. The remaining payable total is reviewed in shared checkout.

The server selects compatible offerings and rechecks eligibility, allowance and
seats. Pending course orders reserve covered allowances; payment retries preserve
registration identity. Existing registrations are not silently withdrawn. A class
in any program also makes that program appear in My Programs for progress tracking,
without granting access to its other courses. My Programs details contain progress
and curriculum, with green checks for recognized completed courses.

See [Checkout and login decisions](checkout-decisions.md) for purchase eligibility,
program upgrade discounts and authentication rules, and
[Checkout and enrollment preview](checkout-preview.md) for local testing.

## Timetable and conflict policy

Offering Overview contains a Class timetable editor shared by admins and assigned
teachers. It stores weekly day/start/end times in the offering's IANA timezone,
independent of blueprints, sections and publication of individual lessons. Slots
must end later on the same day and cannot overlap within one offering. For an
overnight class, use separate day slots.

Scheduled/live sessions also count as timetable information, so an offering with
actual future classes can accept enrollment without a separate weekly pattern.
An unscheduled batch cannot accept enrollment; this does not block other courses.

Time overlaps use actual instants, taking timezones and daylight-saving changes into
account, within overlapping teaching dates. A class ending exactly when another
starts is allowed. Self-paced courses do not participate in conflicts. Expired/revoked
access does not block a new enrollment. Active courses and the other choices within
a purchase are both checked, including direct checkout, semester/program/manual
registration, payment initiation and payment activation. Student mutations use the
shared transaction lock and seat checks also account for pending semester selections.

Staff may change a timetable even if it creates a clash for existing students. The
Overview editor and Curriculum tab show affected-student warnings; existing students
are not automatically withdrawn or moved to another batch. A later timetable change
can therefore introduce a conflict despite a valid original enrollment.

Migration V43 adds offering weekly timetables and persisted semester order selections.
It does not invent schedules for existing courses. Configure actual schedules for
legacy cohorts before accepting new enrollments.

## Credit waivers

The student waiver form, file guidance, validation messages, request history, statuses
and download controls have Bangla and English labels. Existing evidence access and
administrator approval rules are unchanged.

## Program enrollment interface

Program enroll reuses the program-details curriculum rows, grouped by curriculum
semester. Completed courses show a green check, including completed course records
without a separate academic-achievement row. Existing course access has a Continue
action. The collapsed plus selects the sole eligible offering; multiple eligible
offerings expand for selection. Offering cards fit two across on phones and show
the next class date and time together. Students review selected courses and credits,
then use Confirm enrollment. Selection does not grant access. Confirmation validates
and registers the whole selection in one transaction; a failure keeps the selection
for correction or retry. Repeated confirmations do not duplicate registrations.

My Programs is a progress view for every student, regardless of payment source. It
shows earned credits, remaining credits, completed and active courses, and curriculum
status by semester. Active courses link to the classroom. It has no purchase,
selection or registration controls; Program details links to the public program page.

## Academic record

The student academic tab is an unofficial transcript: course history and total earned
credits. Cohort-based completions show the semester; self-paced completions show the
completion date, even if a legacy offering has a semester assigned. Credit waivers
remain labeled separately. Awarded credits stay deduplicated by course curriculum.
