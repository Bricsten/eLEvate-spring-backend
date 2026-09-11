-- A certificate could never be withdrawn. The only way to undo one was DELETE,
-- which destroys the record: the public verification URL then reports the number
-- as unknown rather than as revoked, so a holder can claim the checker is broken
-- and nobody can prove the certificate ever existed.
--
-- This matters now more than it did. Quizzes were graded in the browser until
-- today and the score was taken on trust, so certificates already issued may
-- rest on marks nobody earned, and there was no way to withdraw one.
ALTER TABLE certificates
    ADD COLUMN IF NOT EXISTS revoked_at        TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS revoked_by_id     UUID,
    ADD COLUMN IF NOT EXISTS revocation_reason TEXT;

COMMENT ON COLUMN certificates.revoked_at
    IS 'When it was withdrawn. Null while the certificate stands.';
COMMENT ON COLUMN certificates.revocation_reason
    IS 'Why, shown on the public verification page so the holder is not left guessing.';
