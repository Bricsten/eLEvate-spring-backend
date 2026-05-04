DO $$
BEGIN

    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name  = 'payments'
          AND column_name = 'student_id'
    ) THEN
        ALTER TABLE payments
            DROP CONSTRAINT IF EXISTS fk_payments_student;
        ALTER TABLE payments
            DROP CONSTRAINT IF EXISTS fk_payments_student_id;

        ALTER TABLE payments
            RENAME COLUMN student_id TO user_id;

        RAISE NOTICE 'payments.student_id renamed to user_id';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name  = 'payments'
          AND column_name = 'user_id'
    ) THEN
        ALTER TABLE payments
            ADD COLUMN user_id UUID;

        ALTER TABLE payments
            ALTER COLUMN user_id SET NOT NULL;

        RAISE NOTICE 'payments.user_id added fresh';
    END IF;


    IF NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints
        WHERE table_name       = 'payments'
          AND constraint_name  = 'fk_payments_user'
          AND constraint_type  = 'FOREIGN KEY'
    ) THEN
        ALTER TABLE payments
            ADD CONSTRAINT fk_payments_user
                FOREIGN KEY (user_id)
                    REFERENCES users (id)
                    ON DELETE RESTRICT;

        RAISE NOTICE 'fk_payments_user constraint added';
    END IF;

    -- Ensure NOT NULL is set
    ALTER TABLE payments
        ALTER COLUMN user_id SET NOT NULL;

END
$$;

CREATE INDEX IF NOT EXISTS idx_payments_user_id ON payments (user_id);
