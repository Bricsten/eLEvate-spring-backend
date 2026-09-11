-- Nothing reminds a learner that work is due.
--
-- Assigning a course says "it is due 3 March" once, at a moment the learner may
-- not be looking, and then the platform never mentions it again. Work goes
-- overdue in silence, and the first anyone hears of it is an administrator
-- asking why it was not done.
--
-- A reminder has to be sent repeatedly to be useful and exactly once to be
-- bearable, and a scheduled job that runs hourly will otherwise re-send the same
-- reminder every hour. The key names the thing being said -- who, about what,
-- in which window -- so a second attempt to say it is rejected by the database
-- rather than by a query the job has to remember to run.
ALTER TABLE notifications
    ADD COLUMN IF NOT EXISTS dedupe_key VARCHAR(200);

-- Partial: everything sent as it happens (a course assigned, work marked) has no
-- key and is free to repeat, because each occurrence is genuinely new.
CREATE UNIQUE INDEX IF NOT EXISTS uq_notifications_dedupe_key
    ON notifications (dedupe_key) WHERE dedupe_key IS NOT NULL;
