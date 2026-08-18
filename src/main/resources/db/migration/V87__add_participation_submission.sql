-- Learner responses submitted through the in-course "participation" activity.
CREATE TABLE IF NOT EXISTS participation_submission (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    scorm_content_id  UUID        NOT NULL,
    registration_id   UUID        NOT NULL,
    actor_identifier  TEXT,
    learner_name      TEXT,
    response_text     TEXT,
    uploaded_file_url TEXT,
    submitted_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_participation_content ON participation_submission (scorm_content_id);
