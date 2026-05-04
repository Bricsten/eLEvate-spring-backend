CREATE TABLE IF NOT EXISTS scorm_manifest (
    id                 UUID                     NOT NULL DEFAULT gen_random_uuid(),
    scorm_content_id    UUID                     NOT NULL UNIQUE,
    identifier          VARCHAR(255),
    title               VARCHAR(255),
    description         TEXT,
    launch_file         VARCHAR(512),
    scorm_version       VARCHAR(100),
    resource_count      INTEGER                  NOT NULL DEFAULT 0,
    raw_manifest_xml    TEXT,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_scorm_manifest PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS scorm_resource (
    id                  UUID                     NOT NULL DEFAULT gen_random_uuid(),
    scorm_content_id    UUID                     NOT NULL,
    scorm_manifest_id   UUID,
    resource_identifier  VARCHAR(255),
    href                VARCHAR(1024),
    resource_type       VARCHAR(255),
    scorm_type          VARCHAR(100),
    title               VARCHAR(255),
    launchable          BOOLEAN                  NOT NULL DEFAULT FALSE,
    order_index         INTEGER                  NOT NULL DEFAULT 0,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_scorm_resource PRIMARY KEY (id)
);

CREATE TABLE IF NOT EXISTS scorm_package_version (
    id                  UUID                     NOT NULL DEFAULT gen_random_uuid(),
    scorm_content_id    UUID                     NOT NULL,
    version_number      INTEGER                  NOT NULL,
    source_type         VARCHAR(50)              NOT NULL,
    package_url         VARCHAR(1024)            NOT NULL,
    thumbnail_url       VARCHAR(1024),
    manifest_identifier VARCHAR(255),
    launch_file         VARCHAR(512),
    scorm_version       VARCHAR(100),
    status              VARCHAR(50),
    notes               TEXT,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_scorm_package_version PRIMARY KEY (id)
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
