-- The platform never told anybody anything.
--
-- Assigning a course or a piece of homework took a notifyLearners flag that no
-- service ever read: the API accepted it, the browser sent it as true, and
-- nothing happened. Marking work told the learner nothing either, so the
-- feedback a teacher wrote sat in the database until the learner happened to
-- reopen the assignment. Certificates were issued silently.
--
-- The only mail the platform sends is about signing in -- invitations, magic
-- links, password resets -- so there was no channel for any of this.
CREATE TABLE IF NOT EXISTS notifications (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID         NOT NULL,

    -- What happened, so the UI can pick an icon and the reader can filter.
    type       VARCHAR(48)  NOT NULL,

    title      VARCHAR(200) NOT NULL,
    body       TEXT,

    -- Where to go when it is clicked. Relative, e.g. /course/{id}.
    link       VARCHAR(500),

    read_at    TIMESTAMPTZ,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

-- The read on every page load is "my unread notifications, newest first".
CREATE INDEX IF NOT EXISTS idx_notifications_user_created
    ON notifications (user_id, created_at DESC);

-- The badge count is read far more often than the list.
CREATE INDEX IF NOT EXISTS idx_notifications_user_unread
    ON notifications (user_id) WHERE read_at IS NULL;
