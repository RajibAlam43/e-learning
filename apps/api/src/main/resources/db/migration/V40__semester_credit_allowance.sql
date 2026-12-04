-- Convert the unpublished six-course semester model to an academic credit budget.
DROP TRIGGER trg_semester_order_snapshot ON order_items;

ALTER TABLE academic_semesters DROP CONSTRAINT academic_semesters_course_limit_check;
ALTER TABLE academic_semesters RENAME COLUMN course_limit TO credit_limit;
ALTER TABLE academic_semesters ALTER COLUMN credit_limit TYPE numeric(4,1) USING credit_limit * 3;
ALTER TABLE academic_semesters ALTER COLUMN credit_limit SET DEFAULT 18;
ALTER TABLE academic_semesters ADD CONSTRAINT chk_semester_credit_limit CHECK (credit_limit > 0 AND credit_limit <= 18);

ALTER TABLE order_items DROP CONSTRAINT order_items_semester_course_limit_check;
ALTER TABLE order_items RENAME COLUMN semester_course_limit TO semester_credit_limit;
ALTER TABLE order_items ALTER COLUMN semester_credit_limit TYPE numeric(4,1) USING semester_credit_limit * 3;
ALTER TABLE order_items ADD CONSTRAINT chk_order_semester_credit_limit CHECK (semester_credit_limit > 0 AND semester_credit_limit <= 18);

ALTER TABLE semester_enrollments DROP CONSTRAINT semester_enrollments_course_limit_check;
ALTER TABLE semester_enrollments RENAME COLUMN course_limit TO credit_limit;
ALTER TABLE semester_enrollments ALTER COLUMN credit_limit TYPE numeric(4,1) USING credit_limit * 3;
ALTER TABLE semester_enrollments ADD CONSTRAINT chk_enrollment_credit_limit CHECK (credit_limit > 0 AND credit_limit <= 18);

ALTER TABLE semester_course_registrations ADD COLUMN credits numeric(4,1);
UPDATE semester_course_registrations r SET credits = c.credits FROM course_templates c WHERE c.id = r.course_template_id;
ALTER TABLE semester_course_registrations ALTER COLUMN credits SET NOT NULL;
ALTER TABLE semester_course_registrations ADD CONSTRAINT chk_semester_registration_credits CHECK (credits >= 0);

CREATE OR REPLACE FUNCTION protect_semester_order_snapshot() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.semester_id IS DISTINCT FROM OLD.semester_id
        OR NEW.semester_credit_limit IS DISTINCT FROM OLD.semester_credit_limit THEN
        RAISE EXCEPTION 'Semester purchase terms are immutable';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_semester_order_snapshot BEFORE UPDATE ON order_items
    FOR EACH ROW EXECUTE FUNCTION protect_semester_order_snapshot();
