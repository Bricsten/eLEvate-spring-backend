CREATE TABLE quizzes (
    id                  UUID         NOT NULL DEFAULT gen_random_uuid(),
    title               VARCHAR(255) NOT NULL,
    description         TEXT         NOT NULL,
    passing_score       INTEGER      NOT NULL DEFAULT 70,
    time_limit_minutes  INTEGER,
    module_id           UUID         NOT NULL,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL,

    CONSTRAINT pk_quizzes       PRIMARY KEY (id),
    CONSTRAINT fk_quiz_module   FOREIGN KEY (module_id)
        REFERENCES modules (id)
        ON DELETE CASCADE
        ON UPDATE CASCADE,
    CONSTRAINT chk_passing_score CHECK (passing_score BETWEEN 0 AND 100)
);

CREATE INDEX idx_quiz_module ON quizzes (module_id);