CREATE TABLE scorm_package_draft (
    id UUID PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    package_version INTEGER NOT NULL,
    scorm_version VARCHAR(50) NOT NULL,
    category VARCHAR(50) NOT NULL,
    difficulty VARCHAR(50) NOT NULL,
    estimated_duration BIGINT NOT NULL,
    tags TEXT NOT NULL,
    author_name VARCHAR(255) NOT NULL,
    organization VARCHAR(255) NOT NULL,
    language VARCHAR(50) NOT NULL,
    keywords TEXT NOT NULL,
    thumbnail VARCHAR(1024),
    status VARCHAR(50) NOT NULL DEFAULT 'DRAFT',
    source_type VARCHAR(50) NOT NULL DEFAULT 'AUTHORED',
    passing_score INTEGER NOT NULL DEFAULT 80,
    max_attempts INTEGER NOT NULL DEFAULT 3,
    completion_rule VARCHAR(50) NOT NULL DEFAULT 'score',
    allow_review BOOLEAN NOT NULL DEFAULT TRUE,
    track_time BOOLEAN NOT NULL DEFAULT TRUE,
    launch_file VARCHAR(255) NOT NULL DEFAULT 'content/index.html',
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE scorm_lesson (
    id UUID PRIMARY KEY,
    scorm_package_draft_id UUID NOT NULL,
    title VARCHAR(255) NOT NULL,
    summary TEXT,
    content_html TEXT,
    order_index INTEGER NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_scorm_lesson_draft FOREIGN KEY (scorm_package_draft_id) REFERENCES scorm_package_draft (id) ON DELETE CASCADE
);

CREATE INDEX idx_scorm_lesson_draft ON scorm_lesson (scorm_package_draft_id);

CREATE TABLE scorm_block (
    id UUID PRIMARY KEY,
    scorm_lesson_id UUID NOT NULL,
    block_type VARCHAR(50) NOT NULL,
    title VARCHAR(255),
    content_html TEXT,
    asset_url VARCHAR(1024),
    order_index INTEGER NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_scorm_block_lesson FOREIGN KEY (scorm_lesson_id) REFERENCES scorm_lesson (id) ON DELETE CASCADE
);

CREATE INDEX idx_scorm_block_lesson ON scorm_block (scorm_lesson_id);

CREATE TABLE scorm_quiz (
    id UUID PRIMARY KEY,
    scorm_package_draft_id UUID NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    passing_score INTEGER NOT NULL DEFAULT 80,
    shuffle_questions BOOLEAN NOT NULL DEFAULT FALSE,
    order_index INTEGER NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_scorm_quiz_draft FOREIGN KEY (scorm_package_draft_id) REFERENCES scorm_package_draft (id) ON DELETE CASCADE
);

CREATE INDEX idx_scorm_quiz_draft ON scorm_quiz (scorm_package_draft_id);

CREATE TABLE scorm_quiz_question (
    id UUID PRIMARY KEY,
    scorm_quiz_id UUID NOT NULL,
    prompt TEXT NOT NULL,
    question_type VARCHAR(50) NOT NULL,
    correct_answer TEXT,
    points INTEGER NOT NULL DEFAULT 1,
    order_index INTEGER NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_scorm_quiz_question_quiz FOREIGN KEY (scorm_quiz_id) REFERENCES scorm_quiz (id) ON DELETE CASCADE
);

CREATE INDEX idx_scorm_quiz_question_quiz ON scorm_quiz_question (scorm_quiz_id);

CREATE TABLE scorm_quiz_answer (
    id UUID PRIMARY KEY,
    scorm_quiz_question_id UUID NOT NULL,
    answer_text TEXT NOT NULL,
    is_correct BOOLEAN NOT NULL DEFAULT FALSE,
    order_index INTEGER NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_scorm_quiz_answer_question FOREIGN KEY (scorm_quiz_question_id) REFERENCES scorm_quiz_question (id) ON DELETE CASCADE
);

CREATE INDEX idx_scorm_quiz_answer_question ON scorm_quiz_answer (scorm_quiz_question_id);

CREATE TABLE scorm_asset (
    id UUID PRIMARY KEY,
    scorm_package_draft_id UUID NOT NULL,
    asset_name VARCHAR(255) NOT NULL,
    mime_type VARCHAR(255),
    asset_url VARCHAR(1024),
    asset_size_bytes BIGINT,
    description TEXT,
    order_index INTEGER NOT NULL,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_scorm_asset_draft FOREIGN KEY (scorm_package_draft_id) REFERENCES scorm_package_draft (id) ON DELETE CASCADE
);

CREATE INDEX idx_scorm_asset_draft ON scorm_asset (scorm_package_draft_id);
