-- Preserve all existing offerings, ownership, content and enrollments.
ALTER TABLE course_templates ADD COLUMN slug text;
ALTER TABLE course_templates ADD COLUMN study_mode varchar(30) NOT NULL DEFAULT 'COHORT_BASED';
ALTER TABLE course_templates ADD COLUMN status varchar(30) NOT NULL DEFAULT 'DRAFT';
ALTER TABLE course_templates ADD COLUMN managed_workflow boolean NOT NULL DEFAULT false;
UPDATE course_templates t SET slug = COALESCE((SELECT c.slug FROM course_offerings c WHERE c.course_template_id=t.id ORDER BY c.created_at,c.id LIMIT 1), 'course-' || t.id),
 study_mode = CASE WHEN EXISTS(SELECT 1 FROM course_offerings c WHERE c.course_template_id=t.id AND c.study_mode='COHORT_BASED') THEN 'COHORT_BASED' ELSE 'SELF_PACED' END,
 status = CASE WHEN EXISTS(SELECT 1 FROM course_offerings c WHERE c.course_template_id=t.id AND c.status='PUBLISHED') THEN 'PUBLISHED' ELSE 'DRAFT' END;
CREATE UNIQUE INDEX uk_course_templates_slug ON course_templates(slug);

-- Program membership may refer to a definition before any offering exists.
-- Preserve historical membership primary keys and explicit legacy bundle targets.
ALTER TABLE collection_courses ADD COLUMN linked_course_offering_id uuid REFERENCES course_offerings(id);
ALTER TABLE collection_courses ADD COLUMN course_template_id uuid REFERENCES course_templates(id);
UPDATE collection_courses cc SET linked_course_offering_id=cc.course_offering_id, course_template_id=c.course_template_id FROM course_offerings c WHERE c.id=cc.course_offering_id;
ALTER TABLE collection_courses ALTER COLUMN course_template_id SET NOT NULL;
DO $$ DECLARE constraint_name text; BEGIN
 FOR constraint_name IN SELECT conname FROM pg_constraint WHERE conrelid='collection_courses'::regclass AND confrelid='course_offerings'::regclass AND conname NOT IN (SELECT conname FROM pg_constraint WHERE conrelid='collection_courses'::regclass AND conkey=ARRAY[(SELECT attnum FROM pg_attribute WHERE attrelid='collection_courses'::regclass AND attname='linked_course_offering_id')]::smallint[]) LOOP
  EXECUTE format('ALTER TABLE collection_courses DROP CONSTRAINT %I', constraint_name);
 END LOOP;
END $$;
CREATE INDEX ix_collection_courses_template ON collection_courses(course_template_id);
