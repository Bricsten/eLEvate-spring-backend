CREATE TABLE modules (
    id           UUID         NOT NULL DEFAULT gen_random_uuid(),
    title        VARCHAR(255) NOT NULL,
    description  TEXT,
    content_url  VARCHAR(500),
    upload_video VARCHAR(500),
    course_id    UUID         NOT NULL,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at   TIMESTAMP WITH TIME ZONE NOT NULL,

    CONSTRAINT pk_modules        PRIMARY KEY (id),
    CONSTRAINT fk_module_course  FOREIGN KEY (course_id)
        REFERENCES courses (id)
        ON DELETE CASCADE
        ON UPDATE CASCADE
);

CREATE INDEX idx_module_course ON modules (course_id);