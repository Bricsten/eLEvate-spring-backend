ALTER TABLE users
    ADD COLUMN student_id UUID,
    ADD CONSTRAINT fk_reviews_student
        FOREIGN KEY (student_id)
        REFERENCES users (id)
        ON DELETE SET NULL;

CREATE INDEX idx_users_student_id ON users (student_id);