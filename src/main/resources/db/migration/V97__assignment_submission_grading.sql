-- Homework was write-only. A learner could submit, and that was the end of it:
-- no endpoint let a teacher read submissions, nothing could mark one, and the
-- feedback column on the table was never written by anything. So work went in
-- and no learner ever heard back.
--
-- The status enum had two values, ASSIGNED and SUBMITTED, with no way to say
-- "marked".
ALTER TABLE assignment_submissions
    ADD COLUMN IF NOT EXISTS score          INTEGER,
    ADD COLUMN IF NOT EXISTS graded_at      TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS graded_by_id   UUID;

COMMENT ON COLUMN assignment_submissions.score
    IS 'Percentage awarded, 0-100. Null until marked.';
COMMENT ON COLUMN assignment_submissions.graded_at
    IS 'When it was marked. Null until marked.';
COMMENT ON COLUMN assignment_submissions.graded_by_id
    IS 'The teacher or admin who marked it.';

-- The instructor view is "everything submitted for this assignment".
CREATE INDEX IF NOT EXISTS idx_assignment_submissions_assignment
    ON assignment_submissions (assignment_id, status);
