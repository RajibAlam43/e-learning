ALTER TABLE collections
    ADD COLUMN outcomes jsonb,
    ADD COLUMN outcomes_en jsonb,
    ADD COLUMN requirements jsonb,
    ADD COLUMN requirements_en jsonb;
