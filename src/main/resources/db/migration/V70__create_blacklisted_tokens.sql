CREATE TABLE IF NOT EXISTS blacklisted_tokens (
    token_hash  VARCHAR(64)  NOT NULL,
    expires_at  TIMESTAMPTZ  NOT NULL,
    CONSTRAINT pk_blacklisted_tokens PRIMARY KEY (token_hash)
    );

CREATE INDEX IF NOT EXISTS idx_blacklisted_tokens_expires_at
    ON blacklisted_tokens (expires_at);