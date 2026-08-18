-- Per-package xAPI activity configuration (live-editable without re-downloading packages).
-- Controls the certificate-claim button and the participation / submission activities.
CREATE TABLE IF NOT EXISTS scorm_package_features (
    scorm_content_id      UUID PRIMARY KEY,
    certificate_enabled   BOOLEAN     NOT NULL DEFAULT TRUE,
    participation_enabled BOOLEAN     NOT NULL DEFAULT FALSE,
    participation_prompt  TEXT,
    submission_enabled    BOOLEAN     NOT NULL DEFAULT FALSE,
    submission_label      TEXT,
    submission_url        TEXT,
    created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at            TIMESTAMPTZ NOT NULL DEFAULT now()
);
