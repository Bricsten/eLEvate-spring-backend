ALTER TABLE users
    ADD COLUMN IF NOT EXISTS invalidated_token TEXT,
