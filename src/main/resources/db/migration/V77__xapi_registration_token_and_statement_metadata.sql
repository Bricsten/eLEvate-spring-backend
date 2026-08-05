-- Per-download registration token (replaces global ingest key embedded in packages)
ALTER TABLE scorm_registration
    ADD COLUMN IF NOT EXISTS ingest_token VARCHAR(128);

CREATE UNIQUE INDEX IF NOT EXISTS idx_scorm_registration_ingest_token
    ON scorm_registration (ingest_token)
    WHERE ingest_token IS NOT NULL;

-- xAPI statement metadata for deduplication and future LRS forwarding
ALTER TABLE xapi_statement
    ADD COLUMN IF NOT EXISTS statement_id VARCHAR(64),
    ADD COLUMN IF NOT EXISTS lrs_delivery_status VARCHAR(32) DEFAULT 'pending',
    ADD COLUMN IF NOT EXISTS lrs_response_code INTEGER,
    ADD COLUMN IF NOT EXISTS lrs_error_message TEXT,
    ADD COLUMN IF NOT EXISTS retry_count INTEGER NOT NULL DEFAULT 0;

CREATE UNIQUE INDEX IF NOT EXISTS idx_xapi_statement_statement_id
    ON xapi_statement (statement_id)
    WHERE statement_id IS NOT NULL;

-- Allow anonymous actors when external LMS does not expose learner identity
ALTER TABLE xapi_statement
    ALTER COLUMN actor_identifier DROP NOT NULL;
