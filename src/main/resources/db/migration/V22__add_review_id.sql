ALTER TABLE courses
    ADD COLUMN review_id UUID,
    ADD CONSTRAINT fk_courses_review
        FOREIGN KEY (review_id)
        REFERENCES reviews (id)
        ON DELETE SET NULL;

CREATE INDEX idx_courses_review_id ON courses (review_id);