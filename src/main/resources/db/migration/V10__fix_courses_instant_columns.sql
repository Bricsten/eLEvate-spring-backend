ALTER TABLE courses
    ALTER COLUMN estimated_duration DROP DEFAULT,
    ALTER COLUMN time_requirement   DROP DEFAULT,
    ALTER COLUMN due_date           DROP DEFAULT,
    ALTER COLUMN created_at         DROP DEFAULT,
    ALTER COLUMN updated_at         DROP DEFAULT;