-- xAPI State API document store.
-- Enables server-side resume data (cross-device) for exported SCORM packages,
-- replacing the browser-only localStorage store as the source of truth.
CREATE TABLE IF NOT EXISTS xapi_state_document (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    activity_id      TEXT        NOT NULL,
    agent            TEXT        NOT NULL DEFAULT '',
    registration_id  UUID        NOT NULL,
    state_id         TEXT        NOT NULL,
    content_type     TEXT        NOT NULL DEFAULT 'application/json',
    document         TEXT        NOT NULL,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_xapi_state UNIQUE (activity_id, agent, registration_id, state_id)
);

-- Fast lookup/list by the (registration, activity, agent) resume key.
CREATE INDEX IF NOT EXISTS idx_xapi_state_lookup
    ON xapi_state_document (registration_id, activity_id, agent);
