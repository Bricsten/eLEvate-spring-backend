ALTER TABLE certificates
    ADD COLUMN IF NOT EXISTS completion_duration_minutes BIGINT;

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
FROM scorm_sessions ss
JOIN scorm_content scorm ON scorm.id = ss.scorm_content_id
WHERE UPPER(COALESCE(c.source_type, '')) = 'SCORM_SESSION'
  AND c.source_id = ss.id
  AND c.completion_duration_minutes IS NULL;
