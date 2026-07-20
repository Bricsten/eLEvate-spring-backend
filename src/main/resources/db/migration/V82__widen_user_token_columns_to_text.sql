-- Token columns were created as varchar(255) by Hibernate ddl-auto, so V81's
-- "ADD COLUMN IF NOT EXISTS ... TEXT" no-op'd and left them at 255. A JWT access
-- token exceeds 255 chars, causing "value too long for type character varying(255)"
-- on login. Widen every JWT/token-bearing column to TEXT.
ALTER TABLE users
    ALTER COLUMN access_token      TYPE TEXT,
    ALTER COLUMN refresh_token     TYPE TEXT,
    ALTER COLUMN invalidated_token TYPE TEXT,
    ALTER COLUMN invitation_token  TYPE TEXT,
    ALTER COLUMN magic_link_token  TYPE TEXT;
