CREATE TABLE IF NOT EXISTS scorm_session (
    id                  UUID                     NOT NULL DEFAULT gen_random_uuid(),
    scorm_content_id    UUID                     NOT NULL,
    learner_id          UUID                     NOT NULL,
    mode                VARCHAR(100)             NOT NULL,
    status              VARCHAR(50)              NOT NULL,
    progress            INTEGER                  NOT NULL DEFAULT 0,
    score               INTEGER,
    location            TEXT,
    suspend_data        TEXT,
    success_status      VARCHAR(50),
    completion_status   VARCHAR(50),
    duration_seconds    BIGINT,
    attempt_number      INTEGER                  NOT NULL DEFAULT 1,
    started_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    last_accessed_at    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    completed_at        TIMESTAMP WITH TIME ZONE,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_scorm_session PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS scorm_enrollment (
    id                  UUID                     NOT NULL DEFAULT gen_random_uuid(),
    scorm_content_id    UUID                     NOT NULL,
    learner_id          UUID                     NOT NULL,
    current_session_id  UUID,
    status              VARCHAR(50)              NOT NULL,
    progress            INTEGER                  NOT NULL DEFAULT 0,
    score               INTEGER,
    attempt_count       INTEGER                  NOT NULL DEFAULT 0,
    started_at          TIMESTAMP WITH TIME ZONE,
    last_launch_at      TIMESTAMP WITH TIME ZONE,
    completed_at        TIMESTAMP WITH TIME ZONE,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_scorm_enrollment PRIMARY KEY (id),
    CONSTRAINT uq_scorm_enrollment UNIQUE (scorm_content_id, learner_id)
);

CREATE TABLE IF NOT EXISTS scorm_progress (
    id                  UUID                     NOT NULL DEFAULT gen_random_uuid(),
    scorm_session_id    UUID                     NOT NULL,
    progress            INTEGER,
    score               INTEGER,
    location            TEXT,
    suspend_data        TEXT,
    success_status      VARCHAR(50),
    completion_status   VARCHAR(50),
    duration_seconds    BIGINT,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_scorm_progress PRIMARY KEY (id)
);
