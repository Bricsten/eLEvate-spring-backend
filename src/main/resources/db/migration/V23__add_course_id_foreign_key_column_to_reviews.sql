ALTER TABLE reviews
    ADD COLUMN course_id UUID NOT NULL,
    ADD CONSTRAINT fk_reviews_course
        FOREIGN KEY (course_id)
        REFERENCES courses (id)
        ON DELETE CASCADE;

CREATE INDEX idx_reviews_course_id ON reviews (course_id);