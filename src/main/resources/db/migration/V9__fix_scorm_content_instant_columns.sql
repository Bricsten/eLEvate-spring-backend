ALTER TABLE scorm_content
    ALTER COLUMN estimated_duration DROP DEFAULT,
    ALTER COLUMN created_at         DROP DEFAULT,
    ALTER COLUMN updated_at         DROP DEFAULT;

ALTER TABLE scorm_content
    ALTER COLUMN estimated_duration TYPE BIGINT
        USING (EXTRACT(EPOCH FROM estimated_duration) * 1000)::BIGINT,
    ALTER COLUMN created_at TYPE BIGINT
        USING (EXTRACT(EPOCH FROM created_at) * 1000)::BIGINT,
    ALTER COLUMN updated_at TYPE BIGINT
        USING (EXTRACT(EPOCH FROM updated_at) * 1000)::BIGINT;