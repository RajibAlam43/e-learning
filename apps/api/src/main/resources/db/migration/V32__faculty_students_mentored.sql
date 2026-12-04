ALTER TABLE faculty_members
    ADD COLUMN students_count integer CHECK (students_count >= 0);

ALTER TABLE instructor_profiles
    ADD COLUMN students_count integer CHECK (students_count >= 0);
