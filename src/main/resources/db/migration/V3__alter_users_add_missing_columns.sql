ALTER TABLE users
    ADD COLUMN IF NOT EXISTS invitation_token          VARCHAR,
    ADD COLUMN IF NOT EXISTS invitation_expiration_date TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS magic_link_token           VARCHAR,
    ADD COLUMN IF NOT EXISTS magic_link_expiration_date TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS otp_code                   VARCHAR,
    ADD COLUMN IF NOT EXISTS otp_expiration_date        TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS locked_until               TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS last_login_at              TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS failed_login_attempts      INTEGER NOT NULL DEFAULT 0;