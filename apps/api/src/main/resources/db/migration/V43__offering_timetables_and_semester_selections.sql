-- Weekly teaching schedules belong to individual offerings, never to blueprints.
ALTER TABLE course_offerings ADD COLUMN weekly_timetable jsonb NOT NULL DEFAULT '[]'::jsonb;
-- Persist selections with the payment intent so callbacks can enroll the chosen courses.
ALTER TABLE order_items ADD COLUMN semester_course_ids jsonb;
