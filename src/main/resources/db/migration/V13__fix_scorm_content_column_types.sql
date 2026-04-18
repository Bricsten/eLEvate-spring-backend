ALTER TABLE scorm_content
    ALTER COLUMN estimated_duration DROP DEFAULT;

ALTER TABLE scorm_content
    ALTER COLUMN estimated_duration TYPE BIGINT
        USING (EXTRACT(EPOCH FROM estimated_duration) * 1000)::BIGINT;