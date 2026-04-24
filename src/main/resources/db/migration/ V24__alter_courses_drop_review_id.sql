ALTER TABLE courses
    DROP CONSTRAINT IF EXISTS fk_courses_review,
    DROP COLUMN IF EXISTS review_id;

DROP INDEX IF EXISTS idx_courses_review_id;