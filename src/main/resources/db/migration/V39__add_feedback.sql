DROP TABLE IF EXISTS feedback CASCADE;

CREATE TABLE feedback (
    id UUID PRIMARY KEY,

    full_name VARCHAR(255) NOT NULL,

    email VARCHAR(255) NOT NULL UNIQUE,

    message TEXT NOT NULL,

    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_feedback_email
ON feedback(email);

CREATE INDEX IF NOT EXISTS idx_feedback_created_at
ON feedback(created_at);