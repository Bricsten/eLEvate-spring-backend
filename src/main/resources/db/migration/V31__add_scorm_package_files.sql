CREATE TABLE IF NOT EXISTS scorm_package_file (
    id                  UUID                     NOT NULL DEFAULT gen_random_uuid(),
    scorm_content_id    UUID                     NOT NULL,
    version_number      INTEGER                  NOT NULL,
    source_type         VARCHAR(50)              NOT NULL,
    file_name           VARCHAR(512)             NOT NULL,
    content_type        VARCHAR(255),
    file_size_bytes     BIGINT,
    file_url            VARCHAR(1024)            NOT NULL,
    original_archive    BOOLEAN                  NOT NULL DEFAULT FALSE,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_scorm_package_file PRIMARY KEY (id)
);
