ALTER TABLE scorm_content
    ALTER COLUMN scorm_version TYPE VARCHAR(20)
    USING scorm_version::VARCHAR;
