ALTER TABLE order_items
  ADD COLUMN coverage_program_enrollment_id uuid REFERENCES collection_enrollments(id),
  ADD COLUMN coverage_semester_enrollment_id uuid REFERENCES semester_enrollments(id),
  ADD COLUMN coverage_credits numeric(6,1);

ALTER TABLE order_items ADD CONSTRAINT chk_course_coverage
  CHECK (
    (coverage_program_enrollment_id IS NULL AND coverage_semester_enrollment_id IS NULL)
    OR (item_type = 'COURSE' AND coverage_credits > 0 AND discount_bdt = price_bdt
      AND num_nonnulls(coverage_program_enrollment_id, coverage_semester_enrollment_id) = 1)
  );
CREATE INDEX idx_order_items_program_coverage ON order_items(coverage_program_enrollment_id)
  WHERE coverage_program_enrollment_id IS NOT NULL;
CREATE INDEX idx_order_items_semester_coverage ON order_items(coverage_semester_enrollment_id)
  WHERE coverage_semester_enrollment_id IS NOT NULL;
