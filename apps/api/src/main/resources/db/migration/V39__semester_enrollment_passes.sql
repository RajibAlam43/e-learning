ALTER TABLE academic_semesters
    ADD COLUMN enrollment_enabled boolean NOT NULL DEFAULT false,
    ADD COLUMN enrollment_price_bdt numeric(12,2),
    ADD COLUMN course_limit integer NOT NULL DEFAULT 6 CHECK (course_limit BETWEEN 1 AND 6),
    ADD CONSTRAINT chk_semester_enrollment_price CHECK (
        (enrollment_price_bdt IS NULL OR enrollment_price_bdt >= 0)
        AND (NOT enrollment_enabled OR enrollment_price_bdt IS NOT NULL));

ALTER TABLE order_items
    ADD COLUMN semester_id uuid REFERENCES academic_semesters(id),
    ADD COLUMN semester_course_limit integer CHECK (semester_course_limit BETWEEN 1 AND 6),
    DROP CONSTRAINT chk_order_items_type,
    DROP CONSTRAINT chk_order_items_course_or_collection;
ALTER TABLE order_items
    ADD CONSTRAINT chk_order_items_type CHECK (item_type IN ('COURSE','COLLECTION','SEMESTER')),
    ADD CONSTRAINT chk_order_items_target CHECK (
        (item_type='COURSE' AND course_offering_id IS NOT NULL AND collection_id IS NULL AND semester_id IS NULL AND semester_course_limit IS NULL)
        OR (item_type='COLLECTION' AND collection_id IS NOT NULL AND course_offering_id IS NULL AND semester_id IS NULL AND semester_course_limit IS NULL)
        OR (item_type='SEMESTER' AND semester_id IS NOT NULL AND semester_course_limit IS NOT NULL AND course_offering_id IS NULL AND collection_id IS NULL));
CREATE UNIQUE INDEX uk_order_semester ON order_items(order_id,semester_id) WHERE semester_id IS NOT NULL;

CREATE TABLE semester_enrollments (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES users(id),
    semester_id uuid NOT NULL REFERENCES academic_semesters(id),
    source_order_item_id uuid NOT NULL REFERENCES order_items(id),
    course_limit integer NOT NULL CHECK (course_limit BETWEEN 1 AND 6),
    status varchar(30) NOT NULL CHECK (status IN ('ACTIVE','REVOKED','REFUNDED')),
    enrolled_at timestamptz NOT NULL,
    revoked_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    UNIQUE(user_id,semester_id)
);
CREATE INDEX idx_semester_enrollment_order ON semester_enrollments(source_order_item_id);

CREATE TABLE semester_course_registrations (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    semester_enrollment_id uuid NOT NULL REFERENCES semester_enrollments(id) ON DELETE CASCADE,
    course_template_id uuid NOT NULL REFERENCES course_templates(id),
    course_offering_id uuid NOT NULL REFERENCES course_offerings(id),
    enrollment_id uuid NOT NULL REFERENCES enrollments(id) ON DELETE CASCADE,
    status varchar(20) NOT NULL CHECK (status IN ('ACTIVE','WITHDRAWN')),
    access_expires_at timestamptz,
    registered_by uuid NOT NULL REFERENCES users(id),
    withdrawn_at timestamptz,
    withdrawn_by uuid REFERENCES users(id),
    withdrawal_reason text,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CHECK ((status='ACTIVE' AND withdrawn_at IS NULL AND withdrawn_by IS NULL AND withdrawal_reason IS NULL)
        OR (status='WITHDRAWN' AND withdrawn_at IS NOT NULL AND withdrawn_by IS NOT NULL AND withdrawal_reason IS NOT NULL))
);
CREATE UNIQUE INDEX uk_active_semester_course ON semester_course_registrations(semester_enrollment_id,course_template_id) WHERE status='ACTIVE';
CREATE INDEX idx_semester_registration_enrollment ON semester_course_registrations(enrollment_id);
CREATE INDEX idx_semester_registration_history ON semester_course_registrations(semester_enrollment_id,created_at);

CREATE FUNCTION protect_semester_order_snapshot() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.semester_id IS DISTINCT FROM OLD.semester_id
        OR NEW.semester_course_limit IS DISTINCT FROM OLD.semester_course_limit THEN
        RAISE EXCEPTION 'Semester purchase terms are immutable';
    END IF;
    RETURN NEW;
END $$;
CREATE TRIGGER trg_semester_order_snapshot BEFORE UPDATE ON order_items
    FOR EACH ROW EXECUTE FUNCTION protect_semester_order_snapshot();
