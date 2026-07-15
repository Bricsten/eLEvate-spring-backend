CREATE TABLE xapi_statement (
                                id                  UUID PRIMARY KEY,
                                scorm_content_id    UUID NOT NULL,
                                version_number      INTEGER NOT NULL,
                                registration_id     UUID NOT NULL,
                                verb                VARCHAR(100) NOT NULL,
                                actor_identifier    TEXT NOT NULL,
                                raw_statement_json  TEXT,
                                completion          BOOLEAN,
                                score_scaled        DOUBLE PRECISION,
                                host_origin         VARCHAR(500),
                                recorded_at         TIMESTAMPTZ NOT NULL,

                                CONSTRAINT fk_xapi_statement_scorm_content
                                    FOREIGN KEY (scorm_content_id)
                                        REFERENCES scorm_content (id)
                                        ON DELETE CASCADE,

                                CONSTRAINT fk_xapi_statement_registration
                                    FOREIGN KEY (registration_id)
                                        REFERENCES scorm_registration (id)
                                        ON DELETE CASCADE
);

CREATE INDEX idx_xapi_statement_content_id
    ON xapi_statement (scorm_content_id);

CREATE INDEX idx_xapi_statement_content_version_verb
    ON xapi_statement (scorm_content_id, version_number, verb);

CREATE INDEX idx_xapi_statement_registration_id
    ON xapi_statement (registration_id);

CREATE INDEX idx_xapi_statement_host_origin
    ON xapi_statement (host_origin);

CREATE INDEX idx_xapi_statement_recorded_at
    ON xapi_statement (recorded_at);