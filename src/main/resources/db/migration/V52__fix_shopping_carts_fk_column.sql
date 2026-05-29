DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'shopping_carts'
        AND column_name  = 'student_id'
    ) THEN
        ALTER TABLE shopping_carts
            RENAME COLUMN student_id TO user_id;

        ALTER TABLE shopping_carts
            DROP CONSTRAINT IF EXISTS fk_shopping_carts_student;

        ALTER TABLE shopping_carts
            ADD CONSTRAINT fk_shopping_carts_user
                FOREIGN KEY (user_id)
                    REFERENCES users (id)
                    ON DELETE CASCADE;

        DROP INDEX IF EXISTS idx_shopping_carts_student_id;

        CREATE INDEX idx_shopping_carts_user_id ON shopping_carts (user_id);
    END IF;
END
$$;
