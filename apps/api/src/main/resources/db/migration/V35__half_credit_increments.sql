-- Allows course credits in 0.5 increments (e.g. 1, 1.5, 2) instead of whole numbers
-- only. Every table that stores a copy of a course's credit value needs the same
-- widened type so a half-credit course's credits aren't truncated when copied into
-- an achievement, waiver request, or program registration row.

ALTER TABLE course_templates ALTER COLUMN credits TYPE numeric(4,1) USING credits::numeric(4,1);
ALTER TABLE course_templates DROP CONSTRAINT chk_course_credits_positive;
ALTER TABLE course_templates ADD CONSTRAINT chk_course_credits_positive
    CHECK (credits > 0 AND credits * 2 = trunc(credits * 2));

ALTER TABLE academic_achievements ALTER COLUMN credits TYPE numeric(4,1) USING credits::numeric(4,1);
ALTER TABLE course_waiver_requests ALTER COLUMN requested_credits TYPE numeric(4,1) USING requested_credits::numeric(4,1);
ALTER TABLE program_course_registrations ALTER COLUMN credits TYPE numeric(4,1) USING credits::numeric(4,1);
