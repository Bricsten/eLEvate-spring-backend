CREATE TABLE reviews
(
    id          UUID         NOT NULL DEFAULT gen_random_uuid(),
    student_id  UUID         NOT NULL,
    image_url   VARCHAR(500),
    description TEXT,
    rating      INTEGER      NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL,

    CONSTRAINT pk_reviews PRIMARY KEY (id),

    CONSTRAINT fk_reviews_student
        FOREIGN KEY (student_id)
        REFERENCES users (id)
        ON DELETE CASCADE
);

CREATE INDEX idx_reviews_student_id ON reviews (student_id);
CREATE INDEX idx_reviews_rating     ON reviews (rating);
CREATE INDEX idx_reviews_created_at ON reviews (created_at);