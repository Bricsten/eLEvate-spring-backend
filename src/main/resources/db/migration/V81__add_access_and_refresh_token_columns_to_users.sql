-- Access/refresh token persistence for users.
-- Renumbered from V73 (which collided with V73__add_package_size_bytes_to_scorm_content.sql).
ALTER TABLE users
    ADD COLUMN IF NOT EXISTS access_token TEXT,
    ADD COLUMN IF NOT EXISTS refresh_token TEXT,
    ADD COLUMN IF NOT EXISTS access_token_expiration_date TIMESTAMP,
    ADD COLUMN IF NOT EXISTS refresh_token_expiration_date TIMESTAMP;
