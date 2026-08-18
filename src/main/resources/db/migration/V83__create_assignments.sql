-- Homework-style assignments: an admin creates an assignment (with optional file
-- attachments) and sends it to one or more learners; each learner gets a submission
-- row where they enter a text answer and/or upload files.
CREATE TABLE IF NOT EXISTS assignments (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    title            TEXT NOT NULL,
    instructions     TEXT,
    due_date         DATE,
    created_by_id    UUID NOT NULL,
    attachments_json TEXT,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX IF NOT EXISTS idx_assignments_created_by ON assignments (created_by_id);

CREATE TABLE IF NOT EXISTS assignment_submissions (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    assignment_id    UUID NOT NULL REFERENCES assignments (id) ON DELETE CASCADE,
    learner_id       UUID NOT NULL,
    status           VARCHAR(32) NOT NULL DEFAULT 'ASSIGNED',
    answer_text      TEXT,
    attachments_json TEXT,
    feedback         TEXT,
    submitted_at     TIMESTAMPTZ,
    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uk_assignment_submissions_assignment_learner UNIQUE (assignment_id, learner_id)
);
CREATE INDEX IF NOT EXISTS idx_assignment_submissions_assignment_id ON assignment_submissions (assignment_id);
CREATE INDEX IF NOT EXISTS idx_assignment_submissions_learner_id ON assignment_submissions (learner_id);
