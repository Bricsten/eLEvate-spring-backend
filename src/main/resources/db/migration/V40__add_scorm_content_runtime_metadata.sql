ALTER TABLE scorm_content
    ADD COLUMN IF NOT EXISTS manifest_identifier VARCHAR(255),
    ADD COLUMN IF NOT EXISTS launch_file VARCHAR(255),
    ADD COLUMN IF NOT EXISTS resource_count INTEGER;
