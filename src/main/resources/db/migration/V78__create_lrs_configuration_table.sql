CREATE TABLE IF NOT EXISTS lrs_configuration (
    id                      UUID PRIMARY KEY,
    endpoint_url            VARCHAR(2000) NOT NULL,
    auth_type               VARCHAR(32) NOT NULL DEFAULT 'basic',
    username                VARCHAR(255),
    password_encrypted      TEXT,
    bearer_token_encrypted  TEXT,
    enabled                 BOOLEAN NOT NULL DEFAULT FALSE,
    last_test_at            TIMESTAMPTZ,
    last_test_status        VARCHAR(32),
    last_test_message       TEXT,
    created_at              TIMESTAMPTZ NOT NULL,
    updated_at              TIMESTAMPTZ NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_lrs_configuration_enabled
    ON lrs_configuration (enabled);
