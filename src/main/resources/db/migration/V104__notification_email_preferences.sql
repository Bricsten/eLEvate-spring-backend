-- Notifications never leave the application.
--
-- Everything the platform has to tell a learner -- work assigned, work marked,
-- a due date approaching, a due date missed, access withdrawn, a certificate
-- issued -- is written to a table and shown behind a bell. The only mail the
-- platform has ever sent is about signing in.
--
-- That makes a reminder useless to exactly the person it is for. Somebody who
-- has not opened the platform this week is the one who needs telling that their
-- assignment is due on Friday, and they are the one guaranteed not to see it.
--
-- Email that cannot be turned off becomes email that gets filtered, so the
-- preference arrives with the feature rather than after the complaints. Grouped
-- rather than per-type: nobody wants nine switches, and the groups are the
-- distinctions people actually make.
CREATE TABLE IF NOT EXISTS user_notification_preferences (
    user_id          UUID PRIMARY KEY,

    -- New work: a course, a package or an assignment given to you.
    email_new_work   BOOLEAN     NOT NULL DEFAULT TRUE,

    -- Due soon, and overdue.
    email_reminders  BOOLEAN     NOT NULL DEFAULT TRUE,

    -- Marks, certificates, access changes.
    email_results    BOOLEAN     NOT NULL DEFAULT TRUE,

    created_at       TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at       TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- A learner reading a PDF lesson always starts again at page one.
--
-- The place in a video is saved every few seconds and restored on return, and
-- the equivalent for a document was never stored -- so a two hundred page
-- handbook reopens at the beginning every time, and finding your place is the
-- learner's job.
ALTER TABLE learner_lesson_state
    ADD COLUMN IF NOT EXISTS last_page INTEGER NOT NULL DEFAULT 0;
