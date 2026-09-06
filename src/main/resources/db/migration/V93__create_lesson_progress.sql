-- Course progress was a single integer on the enrolment, and the browser derived
-- "which lessons are done" by dividing it by the lesson count. That made the two
-- mutually dependent: marking a lesson complete wrote a percentage computed from
-- the lesson's position, and the lesson list was then re-derived from that
-- percentage. Revisiting an earlier lesson moved progress backwards, and the
-- write was capped below 100, so a learner could never finish a course from the
-- lesson player at all -- the "stuck in a loop" report.
--
-- Completion is now recorded per lesson, and the percentage is derived from these
-- rows rather than the other way round.
CREATE TABLE IF NOT EXISTS lesson_progress (
    id           UUID PRIMARY KEY,
    learner_id   UUID      NOT NULL,
    course_id    UUID      NOT NULL,
    -- A native course's "lessons" are its modules; this is the module id.
    lesson_id    UUID      NOT NULL,
    completed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    -- Completing a lesson twice is the same fact, not two facts. The unique
    -- constraint makes the write idempotent, so a double click or a replayed
    -- request cannot inflate progress.
    CONSTRAINT uq_lesson_progress_learner_lesson UNIQUE (learner_id, lesson_id)
);

-- The read on every course page is "what has this learner finished here".
CREATE INDEX IF NOT EXISTS idx_lesson_progress_learner_course
    ON lesson_progress (learner_id, course_id);
