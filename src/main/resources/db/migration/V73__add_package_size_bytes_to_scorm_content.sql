ALTER TABLE scorm_content
    ADD COLUMN IF NOT EXISTS package_size_bytes BIGINT;
