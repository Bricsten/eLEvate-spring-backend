-- Administrators cannot tell learners anything.
--
-- The platform notifies people about courses, deadlines, marks and
-- certificates, and every one of those is raised by the software reacting to
-- something. There is no way for a person to say a thing: no "the building is
-- closed on Friday", no "the deadline for the compliance course has moved", no
-- "the video in module 3 is being replaced". An administrator with something to
-- tell 200 learners has to leave the platform and use email they compose
-- themselves, which is why the platform's own notifications are the only ones
-- anybody sees here.
--
-- Kept as its own record rather than only as the notifications it produces,
-- because "what did we send, to whom, and when" is a question asked long after
-- the individual notifications have been read and forgotten.
CREATE TABLE IF NOT EXISTS announcements (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),

    title         VARCHAR(200) NOT NULL,
    body          TEXT         NOT NULL,

    -- Null means everyone; set means the learners on one course.
    course_id     UUID,

    -- Copied in rather than joined: the sender may later be deleted and the
    -- record must still say who sent it.
    sent_by_id    UUID,
    sent_by_email VARCHAR(255),

    -- How many people it actually reached, which is not always how many were
    -- expected to.
    recipient_count INTEGER     NOT NULL DEFAULT 0,

    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_announcements_created ON announcements (created_at DESC);
