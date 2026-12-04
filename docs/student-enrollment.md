# Student enrollment and offering timetables

The student Enrollment page has Semester, Course by course, and Credit waiver tabs.

## Curriculum semesters and semester passes

The Semester tab filters a program by its existing curriculum labels (`term_label`,
shown as “Semester 1”, “Semester 2”, etc.). These are groupings of course definitions,
not dated academic semesters. The dated semester with open registration (or the
student's existing open semester pass) funds those choices. Its snapshotted credit
limit still applies; a program choice does not restrict the institution-wide pass.
Self-paced courses can use that pass too.

The initial program-group preview selects available courses. Students can deselect
any course, including all courses when editing an existing pass. Other curriculum
groups keep their registrations. The individual-course tab can edit selections using
an existing open pass, or create a normal course checkout instead. Filters do not
silently drop selections outside the filtered view.

The server chooses one available batch per course, preferring an existing selection
and then finding a set with no class overlap. If no complete solution is found,
checkout is disabled and the student can deselect courses. Exceeding the credit limit
also requires an explicit change rather than silently dropping a course. A full,
unscheduled, closed, prerequisite-blocked or not-running course stays visible.

Before confirmation the client sends the exact batch IDs it previewed. If availability
has changed enough to choose different batches, the server rejects confirmation so
the student can review the new times. Semester purchases persist the chosen IDs on
the order item. Free purchases and paid payment callbacks grant the pass and selected
course registrations together, transactionally and idempotently. An existing pass's
bulk changes are atomic and enforce its original credit limit and registration window.
Course access retains each course's normal duration.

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
