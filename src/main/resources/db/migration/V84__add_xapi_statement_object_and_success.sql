-- Per-lesson / per-question analytics: the SCO now emits `progressed` (per lesson)
-- and `answered` (per question) statements carrying the lesson/question id + name in
-- result.extensions, and result.success for correctness. Persist those so package
-- quality reports (drop-off by lesson, per-question correct %) can be computed.
ALTER TABLE xapi_statement
    ADD COLUMN IF NOT EXISTS success     BOOLEAN,
    ADD COLUMN IF NOT EXISTS object_id   TEXT,
    ADD COLUMN IF NOT EXISTS object_name TEXT;

CREATE INDEX IF NOT EXISTS idx_xapi_statement_content_verb
    ON xapi_statement (scorm_content_id, verb);
