ALTER TABLE users
    ADD COLUMN access_token TEXT,
    ADD COLUMN refresh_token TEXT,
    ADD COLUMN access_token_expiration_date TIMESTAMP,
    ADD COLUMN refresh_token_expiration_date TIMESTAMP;