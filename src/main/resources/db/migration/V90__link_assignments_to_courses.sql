-- Assignments existed only as standalone items, disconnected from the course
-- they belong to, so authors could not place them in a course's sequence.
--
-- course_id is nullable on purpose: assignments created before this, and any
-- that are deliberately standalone, remain valid.
ALTER TABLE assignments
    ADD COLUMN IF NOT EXISTS course_id UUID,
    ADD COLUMN IF NOT EXISTS order_index INTEGER NOT NULL DEFAULT 0;

CREATE INDEX IF NOT EXISTS idx_assignments_course_id
    ON assignments (course_id, order_index);
