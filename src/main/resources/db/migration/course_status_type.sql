ALTER TABLE courses
    DROP CONSTRAINT IF EXISTS chk_courses_status;

ALTER TABLE courses
    ADD CONSTRAINT chk_courses_status
    CHECK (
        status IN (
            'PUBLISHED',
            'UNPUBLISHING',
            'DRAFT',
            'PUBLIC',
            'PRIVATE'
        )
    );