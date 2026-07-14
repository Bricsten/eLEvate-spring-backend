ALTER TABLE certificates
    ADD COLUMN IF NOT EXISTS learner_id UUID,
    ADD COLUMN IF NOT EXISTS source_type VARCHAR(64),
    ADD COLUMN IF NOT EXISTS source_id UUID;

CREATE INDEX IF NOT EXISTS idx_certificates_learner_id
    ON certificates (learner_id);

CREATE INDEX IF NOT EXISTS idx_certificates_source_type_source_id
    ON certificates (source_type, source_id);
