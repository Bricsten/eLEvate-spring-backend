ALTER TABLE courses
    DROP CONSTRAINT IF EXISTS chk_courses_completion_rule;

ALTER TABLE courses
    ADD CONSTRAINT chk_courses_completion_rule
    CHECK (completion_rule IN (
        'COMPLETED',
        'UNCOMPLETED',
        'ALL_MODULES',
        'ALL_QUIZZES',
        'ALL_QUESTIONS',
        'MINIMUM_SCORE',
        'OTHERS'
    ));