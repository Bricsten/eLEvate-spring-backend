ALTER TABLE courses
    ADD COLUMN price NUMERIC(10, 2) NOT NULL DEFAULT 0.00;

COMMENT ON COLUMN courses.price IS
    'Course list price in the platform base currency (USD). 0.00 = free.';