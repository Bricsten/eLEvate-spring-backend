-- A learner who finds a problem has nowhere to say so from where they found it.
--
-- Feedback could only be sent from the dashboard, about a whole course, which
-- means the person who has just watched a video fail to load has to leave the
-- lesson, find the course in a list, and describe in prose which lesson and
-- which video they meant. Most will not bother, so broken material stays broken
-- and the people who could fix it never hear about it.
--
-- The lesson is recorded alongside the course, and a category so a broken video
-- can be told apart from a disagreement with a quiz answer without reading
-- every message.
ALTER TABLE feedback
    ADD COLUMN IF NOT EXISTS lesson_id    VARCHAR(64),
    ADD COLUMN IF NOT EXISTS lesson_title VARCHAR(255),
    ADD COLUMN IF NOT EXISTS category     VARCHAR(32);
