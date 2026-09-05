-- Quiz attempt limits were enforced only in the browser, so refreshing the page
-- reset them. Recording attempts server-side makes the configured limit real.
CREATE TABLE IF NOT EXISTS quiz_attempts (
    id             UUID PRIMARY KEY,
    course_id      UUID        NOT NULL,
    module_id      VARCHAR(191) NOT NULL,
    learner_id     UUID        NOT NULL,
    attempt_number INTEGER     NOT NULL,
    score          INTEGER     NOT NULL,
    passed         BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at     TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- The lookup on every submission is "this learner's attempts at this quiz".
CREATE INDEX IF NOT EXISTS idx_quiz_attempts_learner_module
    ON quiz_attempts (learner_id, course_id, module_id);
