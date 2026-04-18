CREATE TABLE courses (
    id          UUID        NOT NULL DEFAULT gen_random_uuid(),
    teacher_id  UUID        NOT NULL,
    created_at  TIMESTAMPTZ NOT NULL,
    updated_at  TIMESTAMPTZ NOT NULL,

    CONSTRAINT pk_courses PRIMARY KEY (id),
    CONSTRAINT fk_courses_teacher
        FOREIGN KEY (teacher_id)
        REFERENCES users (id)
        ON DELETE CASCADE
);

CREATE INDEX idx_courses_teacher_id ON courses (teacher_id);