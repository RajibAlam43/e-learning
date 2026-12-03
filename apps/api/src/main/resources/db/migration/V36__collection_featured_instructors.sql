-- Admin-controlled, ordered list of instructor (user) ids to feature in a teacher
-- carousel on the program's public page, independent of which instructors teach the
-- program's courses.

ALTER TABLE collections ADD COLUMN featured_instructor_ids jsonb NOT NULL DEFAULT '[]'::jsonb;
