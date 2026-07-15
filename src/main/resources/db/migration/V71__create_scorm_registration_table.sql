CREATE TABLE scorm_registration (
                                    id                UUID PRIMARY KEY,
                                    scorm_content_id  UUID NOT NULL,
                                    version_number    INTEGER NOT NULL,
                                    issued_at         TIMESTAMPTZ NOT NULL,
                                    issued_to         VARCHAR(255),

                                    CONSTRAINT fk_scorm_registration_scorm_content
                                        FOREIGN KEY (scorm_content_id)
                                            REFERENCES scorm_content (id)
                                            ON DELETE CASCADE
);

CREATE INDEX idx_scorm_registration_content_id
    ON scorm_registration (scorm_content_id);

CREATE INDEX idx_scorm_registration_content_version
    ON scorm_registration (scorm_content_id, version_number);