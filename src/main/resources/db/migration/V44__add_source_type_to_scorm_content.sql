ALTER TABLE scorm_content
    ADD COLUMN IF NOT EXISTS source_type VARCHAR(32);

UPDATE scorm_content
SET source_type = COALESCE(source_type, 'IMPORT');

ALTER TABLE scorm_content
    ALTER COLUMN source_type SET DEFAULT 'IMPORT';

ALTER TABLE scorm_content
    ALTER COLUMN source_type SET NOT NULL;

