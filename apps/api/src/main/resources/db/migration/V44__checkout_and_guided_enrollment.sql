ALTER TABLE collection_courses ADD COLUMN curriculum_semester integer NOT NULL DEFAULT 1;
WITH groups AS (
  SELECT collection_id, COALESCE(term_label, '') AS label, MIN(position) AS first_position
  FROM collection_courses GROUP BY collection_id, COALESCE(term_label, '')
), ordered AS (
  SELECT collection_id, label, DENSE_RANK() OVER
    (PARTITION BY collection_id ORDER BY first_position, label) AS semester_order FROM groups
)
UPDATE collection_courses cc SET curriculum_semester = ordered.semester_order
FROM ordered WHERE cc.collection_id = ordered.collection_id
  AND COALESCE(cc.term_label, '') = ordered.label;
ALTER TABLE collection_courses ADD CONSTRAINT ck_curriculum_semester_positive CHECK (curriculum_semester > 0);
ALTER TABLE semester_course_registrations ADD COLUMN automatically_assigned boolean NOT NULL DEFAULT false;
ALTER TABLE orders ADD COLUMN preferred_program_id uuid REFERENCES collections(id);
CREATE TABLE auth_entry_limits (
  bucket varchar(128) PRIMARY KEY,
  window_start timestamptz NOT NULL,
  attempts integer NOT NULL
);
