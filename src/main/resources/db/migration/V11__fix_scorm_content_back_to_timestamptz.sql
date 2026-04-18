ALTER TABLE scorm_content
    ALTER COLUMN estimated_duration TYPE TIMESTAMP WITH TIME ZONE
        USING TO_TIMESTAMP(estimated_duration / 1000.0),
    ALTER COLUMN created_at TYPE TIMESTAMP WITH TIME ZONE
        USING TO_TIMESTAMP(created_at / 1000.0),
    ALTER COLUMN updated_at TYPE TIMESTAMP WITH TIME ZONE
        USING TO_TIMESTAMP(updated_at / 1000.0);