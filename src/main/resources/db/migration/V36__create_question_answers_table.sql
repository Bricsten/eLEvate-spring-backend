CREATE TABLE question_answers (
    question_id    UUID         NOT NULL,
    answer_option  VARCHAR(500) NOT NULL,

    CONSTRAINT fk_question_answers_question FOREIGN KEY (question_id)
        REFERENCES questions (id)
        ON DELETE CASCADE
        ON UPDATE CASCADE
);

CREATE INDEX idx_question_answers_question_id ON question_answers (question_id);