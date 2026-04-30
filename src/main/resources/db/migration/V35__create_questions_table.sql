CREATE TABLE questions (
    id             UUID    NOT NULL DEFAULT gen_random_uuid(),
    question_text  TEXT    NOT NULL,
    correct_answer TEXT    NOT NULL,
    module_id      UUID    NOT NULL,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at     TIMESTAMP WITH TIME ZONE NOT NULL,

    CONSTRAINT pk_questions       PRIMARY KEY (id),
    CONSTRAINT fk_question_module FOREIGN KEY (module_id)
        REFERENCES modules (id)
        ON DELETE CASCADE
        ON UPDATE CASCADE
);

CREATE INDEX idx_question_module ON questions (module_id);