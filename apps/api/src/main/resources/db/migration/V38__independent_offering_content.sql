-- Offerings own teaching data. Their template is the shared academic definition only.
ALTER TABLE course_offerings
    ADD COLUMN title text,
    ADD COLUMN title_en text,
    ADD COLUMN thumbnail_object_key text,
    ADD COLUMN youtube_video_id varchar(11),
    ADD COLUMN short_description text,
    ADD COLUMN short_description_en text,
    ADD COLUMN description text,
    ADD COLUMN description_en text,
    ADD COLUMN highlights jsonb,
    ADD COLUMN highlights_en jsonb,
    ADD COLUMN course_outcomes jsonb,
    ADD COLUMN course_outcomes_en jsonb,
    ADD COLUMN requirements jsonb,
    ADD COLUMN requirements_en jsonb,
    ADD COLUMN prerequisites jsonb,
    ADD COLUMN prerequisites_en jsonb,
    ADD COLUMN level varchar(30),
    ADD COLUMN language varchar(20),
    ADD COLUMN lesson_count integer,
    ADD COLUMN video_count integer,
    ADD COLUMN live_session_count integer,
    ADD COLUMN quiz_count integer,
    ADD COLUMN recorded_hours_count integer,
    ADD COLUMN preview_lesson_id uuid REFERENCES lessons(id) ON DELETE SET NULL,
    ADD COLUMN estimated_duration_minutes integer,
    ADD COLUMN target_audience text,
    ADD COLUMN target_audience_en text;
UPDATE course_offerings c SET
    title = t.title,
    title_en = t.title_en,
    thumbnail_object_key = t.thumbnail_object_key,
    youtube_video_id = t.youtube_video_id,
    short_description = t.short_description,
    short_description_en = t.short_description_en,
    description = t.description,
    description_en = t.description_en,
    highlights = t.highlights,
    highlights_en = t.highlights_en,
    course_outcomes = t.course_outcomes,
    course_outcomes_en = t.course_outcomes_en,
    requirements = t.requirements,
    requirements_en = t.requirements_en,
    prerequisites = t.prerequisites,
    prerequisites_en = t.prerequisites_en,
    level = t.level,
    language = t.language,
    lesson_count = t.lesson_count,
    video_count = t.video_count,
    live_session_count = t.live_session_count,
    quiz_count = t.quiz_count,
    recorded_hours_count = t.recorded_hours_count,
    preview_lesson_id = t.preview_lesson_id,
    estimated_duration_minutes = t.estimated_duration_minutes,
    target_audience = t.target_audience,
    target_audience_en = t.target_audience_en
FROM course_templates t WHERE t.id = c.course_template_id;
ALTER TABLE course_offerings ALTER COLUMN title SET NOT NULL;
ALTER TABLE course_offerings ALTER COLUMN level SET NOT NULL;
ALTER TABLE course_offerings ALTER COLUMN language SET NOT NULL;
ALTER TABLE course_offerings ALTER COLUMN lesson_count SET NOT NULL;
ALTER TABLE course_offerings ALTER COLUMN video_count SET NOT NULL;
ALTER TABLE course_offerings ALTER COLUMN live_session_count SET NOT NULL;
ALTER TABLE course_offerings ALTER COLUMN quiz_count SET NOT NULL;
ALTER TABLE course_offerings ALTER COLUMN recorded_hours_count SET NOT NULL;
ALTER TABLE course_offerings ADD CONSTRAINT chk_offering_advertised_counts
    CHECK (lesson_count >= 0 AND video_count >= 0 AND quiz_count >= 0 AND live_session_count >= 0 AND recorded_hours_count >= 0);
ALTER TABLE course_offerings ADD CONSTRAINT chk_offering_duration
    CHECK (estimated_duration_minutes IS NULL OR estimated_duration_minutes >= 0);
ALTER TABLE course_categories RENAME TO course_template_categories;
CREATE TABLE course_categories (
    course_offering_id uuid NOT NULL REFERENCES course_offerings(id) ON DELETE CASCADE,
    category_id uuid NOT NULL REFERENCES categories(id) ON DELETE CASCADE,
    PRIMARY KEY(course_offering_id, category_id)
);
INSERT INTO course_categories SELECT c.id, cc.category_id FROM course_offerings c
    JOIN course_template_categories cc ON cc.course_template_id = c.course_template_id;
ALTER TABLE course_sections ADD COLUMN course_offering_id uuid REFERENCES course_offerings(id) ON DELETE CASCADE;
ALTER TABLE course_sections DROP CONSTRAINT uk_course_sections_template_position;
ALTER TABLE course_sections DROP CONSTRAINT uk_course_sections_template_slug;
ALTER TABLE course_sections ADD CONSTRAINT uk_course_sections_offering_position UNIQUE(course_offering_id, position);
ALTER TABLE course_sections ADD CONSTRAINT uk_course_sections_offering_slug UNIQUE(course_offering_id, slug);
CREATE UNIQUE INDEX uk_blueprint_section_position ON course_sections(course_template_id, position) WHERE course_offering_id IS NULL;
CREATE UNIQUE INDEX uk_blueprint_section_slug ON course_sections(course_template_id, slug) WHERE course_offering_id IS NULL;
CREATE INDEX idx_sections_offering ON course_sections(course_offering_id);
-- Pending uploads must finish before content snapshots are separated. Ready media are reusable.
DO $$ BEGIN
    IF EXISTS(SELECT 1 FROM media_assets WHERE status IN ('UPLOADING','PROCESSING')) THEN
        RAISE EXCEPTION 'Finish in-flight video uploads before separating offering content';
    END IF;
END $$;
CREATE FUNCTION pg_temp.copy_content_row(table_name text, source_id uuid, target_id uuid, changes jsonb)
RETURNS void LANGUAGE plpgsql AS $$
BEGIN
    EXECUTE format(
        'INSERT INTO %I SELECT (jsonb_populate_record(NULL::%I, to_jsonb(source) || $2 || jsonb_build_object(''id'', $3))).* FROM %I source WHERE id = $1',
        table_name, table_name, table_name)
        USING source_id, changes, target_id;
END $$;

CREATE TEMP TABLE offering_content_map(old_id uuid PRIMARY KEY, new_id uuid NOT NULL) ON COMMIT DROP;
DO $$
DECLARE
    offering record;
    row_data record;
    mapped_item uuid;
    new_id uuid;
BEGIN
    FOR offering IN SELECT id, course_template_id FROM course_offerings
    LOOP
        TRUNCATE offering_content_map;
        FOR row_data IN SELECT id FROM course_sections WHERE course_template_id = offering.course_template_id AND course_offering_id IS NULL LOOP
            new_id := gen_random_uuid();
            INSERT INTO offering_content_map VALUES(row_data.id, new_id);
            PERFORM pg_temp.copy_content_row('course_sections', row_data.id, new_id,
                jsonb_build_object('course_offering_id', offering.id));
        END LOOP;
        FOR row_data IN SELECT l.id, m.new_id AS section_id FROM lessons l JOIN offering_content_map m ON m.old_id = l.section_id LOOP
            new_id := gen_random_uuid();
            INSERT INTO offering_content_map VALUES(row_data.id, new_id);
            PERFORM pg_temp.copy_content_row('lessons', row_data.id, new_id,
                jsonb_build_object('section_id', row_data.section_id));
        END LOOP;
        FOR row_data IN SELECT r.id, m.new_id AS lesson_id FROM lesson_resources r JOIN offering_content_map m ON m.old_id = r.lesson_id LOOP
            PERFORM pg_temp.copy_content_row('lesson_resources', row_data.id, gen_random_uuid(),
                jsonb_build_object('lesson_id', row_data.lesson_id));
        END LOOP;
        FOR row_data IN SELECT a.id, m.new_id AS lesson_id FROM media_assets a JOIN offering_content_map m ON m.old_id = a.lesson_id LOOP
            PERFORM pg_temp.copy_content_row('media_assets', row_data.id, gen_random_uuid(),
                jsonb_build_object('lesson_id', row_data.lesson_id));
        END LOOP;
        FOR row_data IN SELECT q.id, m.new_id AS section_id FROM quizzes q JOIN offering_content_map m ON m.old_id = q.section_id LOOP
            new_id := gen_random_uuid();
            INSERT INTO offering_content_map VALUES(row_data.id, new_id);
            PERFORM pg_temp.copy_content_row('quizzes', row_data.id, new_id,
                jsonb_build_object('section_id', row_data.section_id));
        END LOOP;
        FOR row_data IN SELECT q.id, m.new_id AS quiz_id FROM quiz_questions q JOIN offering_content_map m ON m.old_id = q.quiz_id LOOP
            new_id := gen_random_uuid();
            INSERT INTO offering_content_map VALUES(row_data.id, new_id);
            PERFORM pg_temp.copy_content_row('quiz_questions', row_data.id, new_id,
                jsonb_build_object('quiz_id', row_data.quiz_id));
        END LOOP;
        FOR row_data IN SELECT c.id, m.new_id AS question_id FROM quiz_choices c JOIN offering_content_map m ON m.old_id = c.question_id LOOP
            new_id := gen_random_uuid();
            INSERT INTO offering_content_map VALUES(row_data.id, new_id);
            PERFORM pg_temp.copy_content_row('quiz_choices', row_data.id, new_id,
                jsonb_build_object('question_id', row_data.question_id));
        END LOOP;
        FOR row_data IN SELECT l.id, m.new_id AS section_id FROM live_class_slots l JOIN offering_content_map m ON m.old_id = l.section_id LOOP
            new_id := gen_random_uuid();
            INSERT INTO offering_content_map VALUES(row_data.id, new_id);
            PERFORM pg_temp.copy_content_row('live_class_slots', row_data.id, new_id,
                jsonb_build_object('section_id', row_data.section_id));
        END LOOP;
        FOR row_data IN SELECT i.*, m.new_id AS mapped_section FROM section_items i JOIN offering_content_map m ON m.old_id = i.section_id LOOP
            SELECT m.new_id INTO STRICT mapped_item FROM offering_content_map m WHERE m.old_id = row_data.item_id;
            PERFORM pg_temp.copy_content_row('section_items', row_data.id, gen_random_uuid(),
                jsonb_build_object('section_id', row_data.mapped_section, 'item_id', mapped_item));
        END LOOP;
        UPDATE course_offerings c SET preview_lesson_id = m.new_id
            FROM offering_content_map m WHERE c.id = offering.id AND m.old_id = c.preview_lesson_id;
        UPDATE lesson_progress p SET lesson_id = m.new_id
            FROM enrollments e, offering_content_map m
            WHERE p.enrollment_id = e.id AND e.course_offering_id = offering.id AND p.lesson_id = m.old_id;
        UPDATE quiz_attempt_answers a SET question_id = q.new_id, choice_id = c.new_id
            FROM quiz_attempts attempt, enrollments e, offering_content_map q, offering_content_map c
            WHERE a.attempt_id = attempt.id AND attempt.enrollment_id = e.id
                AND e.course_offering_id = offering.id AND a.question_id = q.old_id AND a.choice_id = c.old_id;
        UPDATE quiz_attempts a SET quiz_id = m.new_id
            FROM enrollments e, offering_content_map m
            WHERE a.enrollment_id = e.id AND e.course_offering_id = offering.id AND a.quiz_id = m.old_id;
        UPDATE live_classes l SET live_class_slot_id = m.new_id
            FROM offering_content_map m WHERE l.course_offering_id = offering.id AND l.live_class_slot_id = m.old_id;
    END LOOP;
END $$;
