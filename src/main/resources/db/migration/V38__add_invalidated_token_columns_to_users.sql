ALTER TABLE users
    ADD COLUMN IF NOT EXISTS invalidated_token            TEXT        NULL,
    ADD COLUMN IF NOT EXISTS invalidated_token_expires_at TIMESTAMPTZ NULL;

CREATE INDEX IF NOT EXISTS idx_users_invalidated_token
    ON users (invalidated_token)
    WHERE invalidated_token IS NOT NULL;