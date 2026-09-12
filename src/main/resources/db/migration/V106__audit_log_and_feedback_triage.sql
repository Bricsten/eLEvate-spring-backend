-- Nobody can say who did anything.
--
-- Withdrawing a learner's access, changing somebody's role, withdrawing a
-- certificate, deleting a course, opening a course's material for download --
-- all of it happens and leaves no record of who did it or when. When a learner
-- asks why they lost access to a course they were halfway through, the honest
-- answer today is that we do not know.
--
-- Deliberately append-only in use: a record that can be edited by the people it
-- records is not a record. Nothing in the application updates or deletes these
-- rows.
CREATE TABLE IF NOT EXISTS audit_log (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    -- Who acted. Kept as an id plus the email as it was at the time, because
    -- the account may later be renamed or deleted and the record must still
    -- mean something.
    actor_id      UUID,
    actor_email   VARCHAR(255),

    -- What happened, e.g. COURSE_ACCESS_REVOKED, USER_ROLE_CHANGED.
    action        VARCHAR(64)  NOT NULL,

    -- What it happened to: a type and an id, so this table needs no foreign
    -- keys into things that are allowed to be deleted.
    target_type   VARCHAR(48),
    target_id     UUID,
    -- The target as it read at the time, for the same reason as actor_email.
    target_label  VARCHAR(255),

    -- Anything worth knowing that is not the above: the old and new value, the
    -- reason given, how many learners were affected.
    detail        TEXT,

    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- The two questions asked of it: "what happened lately" and "what happened to
-- this thing".
CREATE INDEX IF NOT EXISTS idx_audit_log_created ON audit_log (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_log_target  ON audit_log (target_type, target_id, created_at DESC);

-- Feedback is a write-only inbox.
--
-- A learner reports that a video will not play, somebody fixes it, and there is
-- nowhere to say so. The only action available on a report is to delete it,
-- which loses the report and tells the learner nothing. Now that reports carry
-- the lesson they came from, the volume goes up and so does the cost of having
-- no way to work through them.
ALTER TABLE feedback
    ADD COLUMN IF NOT EXISTS status        VARCHAR(16)  NOT NULL DEFAULT 'OPEN',
    ADD COLUMN IF NOT EXISTS resolution    TEXT,
    ADD COLUMN IF NOT EXISTS resolved_at   TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS resolved_by_id UUID;

CREATE INDEX IF NOT EXISTS idx_feedback_status ON feedback (status, created_at DESC);
