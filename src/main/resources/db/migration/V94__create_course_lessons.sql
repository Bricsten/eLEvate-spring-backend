-- A native course was two levels deep -- Course -> Module -- and the browser
-- presented each module as a single "lesson". That conflated the unit an author
-- organises (a module) with the unit a learner sits down and finishes (a lesson),
-- so a module could hold only one piece of content and course structure could not
-- match the SCORM authoring model, where a lesson is a first-class thing.
--
-- Modules can now hold lessons. Existing modules simply have none, and continue
-- to behave as they did, so this is additive for every course already published.
CREATE TABLE IF NOT EXISTS course_lessons (
    id               UUID PRIMARY KEY,
    module_id        UUID         NOT NULL REFERENCES modules (id) ON DELETE CASCADE,
    title            VARCHAR(500) NOT NULL,
    summary          TEXT,
    -- Rich text authored in the same editor the SCORM lesson builder uses.
    content_html     TEXT,
    -- A single primary video or document for the lesson; richer media lives in blocks.
    media_url        TEXT,
    media_type       VARCHAR(64),
    duration_minutes INTEGER,
    order_index      INTEGER      NOT NULL DEFAULT 0,
    created_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Lessons are always read as "this module's lessons, in order".
CREATE INDEX IF NOT EXISTS idx_course_lessons_module
    ON course_lessons (module_id, order_index);

-- Content blocks within a lesson, mirroring the SCORM lesson builder so the two
-- authoring surfaces behave the same way.
CREATE TABLE IF NOT EXISTS course_lesson_blocks (
    id           UUID PRIMARY KEY,
    lesson_id    UUID         NOT NULL REFERENCES course_lessons (id) ON DELETE CASCADE,
    block_type   VARCHAR(64)  NOT NULL,
    title        TEXT,
    content_html TEXT,
    asset_url    VARCHAR(1024),
    order_index  INTEGER      NOT NULL DEFAULT 0,
    created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_course_lesson_blocks_lesson
    ON course_lesson_blocks (lesson_id, order_index);
