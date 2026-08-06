ALTER TABLE certificates
    ADD COLUMN IF NOT EXISTS completion_duration_minutes BIGINT;

-- The backfills below join on source_type/source_id, which historically were
-- only added in V72 — that ordering breaks on a fresh database. Added here
-- idempotently; V72 remains a no-op where this has run.
ALTER TABLE certificates
    ADD COLUMN IF NOT EXISTS learner_id UUID,
    ADD COLUMN IF NOT EXISTS source_type VARCHAR(64),
    ADD COLUMN IF NOT EXISTS source_id UUID;

UPDATE certificates c
SET completion_duration_minutes = COALESCE(
    c.completion_duration_minutes,
    COALESCE(course.time_requirement, course.estimated_duration)
)
FROM course_assignments ca
JOIN courses course ON course.id = ca.course_id
WHERE UPPER(COALESCE(c.source_type, '')) = 'COURSE_ASSIGNMENT'
  AND c.source_id = ca.id
  AND c.completion_duration_minutes IS NULL;

UPDATE certificates c
SET completion_duration_minutes = COALESCE(
    c.completion_duration_minutes,
    scorm.estimated_duration
)
FROM scorm_assignments sa
JOIN scorm_content scorm ON scorm.id = sa.scorm_content_id
WHERE UPPER(COALESCE(c.source_type, '')) = 'SCORM_ASSIGNMENT'
  AND c.source_id = sa.id
  AND c.completion_duration_minutes IS NULL;

UPDATE certificates c
SET completion_duration_minutes = COALESCE(
    c.completion_duration_minutes,
    scorm.estimated_duration
)
FROM scorm_session ss
JOIN scorm_content scorm ON scorm.id = ss.scorm_content_id
WHERE UPPER(COALESCE(c.source_type, '')) = 'SCORM_SESSION'
  AND c.source_id = ss.id
  AND c.completion_duration_minutes IS NULL;
