-- Advertised totals are set by administrators and shared by every offering of a
-- curriculum. They deliberately do not track publication or completion counts.
ALTER TABLE course_templates
    ADD COLUMN lesson_count integer NOT NULL DEFAULT 0,
    ADD COLUMN video_count integer NOT NULL DEFAULT 0,
    ADD CONSTRAINT chk_course_advertised_counts_non_negative
        CHECK (lesson_count >= 0 AND video_count >= 0);
