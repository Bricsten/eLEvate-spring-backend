ALTER TABLE payments DROP CONSTRAINT IF EXISTS fk_payments_student;
DROP INDEX IF EXISTS idx_payments_student_id;
ALTER TABLE payments DROP COLUMN IF EXISTS student_id;

DELETE FROM flyway_schema_history WHERE version = '29';