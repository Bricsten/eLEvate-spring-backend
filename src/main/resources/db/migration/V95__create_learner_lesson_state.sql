-- What a learner accumulates while working through a course, as opposed to what
-- they have finished.
--
-- Completion already has a home in lesson_progress, but a learner leaving a
-- course mid-lesson lost everything else: where they had got to in a video, the
-- note they were taking, and which lesson they wanted to come back to. Returning
-- to a course put them at the top of it with no way to find the place they left,
-- which is the single most common thing a learner does between sessions.
--
-- One row per learner per lesson. The state is small, it is read on every course
-- open, and it is written often -- so it is deliberately kept out of
-- lesson_progress, whose rows are immutable facts about completion.
CREATE TABLE IF NOT EXISTS learner_lesson_state (
    id                    UUID PRIMARY KEY,
    learner_id            UUID      NOT NULL,
    course_id             UUID      NOT NULL,
    -- A native course's "lessons" are its modules, matching lesson_progress.
    lesson_id             UUID      NOT NULL,

    -- The learner's own note. TEXT rather than @Lob: a Lob on a String maps to a
    -- Postgres oid and reads back as a number.
    note                  TEXT,

    -- Flagged to come back to. Distinct from "not finished": a learner marks the
    -- thing they did not understand, which is rarely the thing they stopped at.
    bookmarked            BOOLEAN   NOT NULL DEFAULT FALSE,

    -- Seconds into the lesson's video. Resuming a forty minute recording from
    -- zero is why people re-watch instead of continuing.
    last_position_seconds INTEGER   NOT NULL DEFAULT 0,

    last_seen_at          TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at            TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at            TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    -- A learner has one state per lesson. The unique constraint is what lets the
    -- write be a blind upsert from a player that saves every few seconds.
    CONSTRAINT uq_learner_lesson_state UNIQUE (learner_id, lesson_id)
);

-- The read on every course open is "everything this learner has in this course".
CREATE INDEX IF NOT EXISTS idx_learner_lesson_state_learner_course
    ON learner_lesson_state (learner_id, course_id);

-- "Where was I?" is answered by the most recently seen lesson in the course.
CREATE INDEX IF NOT EXISTS idx_learner_lesson_state_resume
    ON learner_lesson_state (learner_id, course_id, last_seen_at DESC);
