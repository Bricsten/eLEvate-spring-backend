CREATE TABLE IF NOT EXISTS scorm_content (
    id                  UUID                     NOT NULL DEFAULT gen_random_uuid(),
    title               VARCHAR(255)             NOT NULL,
    description         VARCHAR(255)             NOT NULL,
    package_version     INTEGER                  NOT NULL,
    scorm_version       VARCHAR(100)             NOT NULL,
    category            VARCHAR(100),
    difficulty          VARCHAR(100),
    estimated_duration  TIMESTAMP WITH TIME ZONE NOT NULL,
    tags                VARCHAR(255)             NOT NULL,
    upload_packages     VARCHAR(255)             NOT NULL,
    author_name         VARCHAR(255)             NOT NULL,
    organization        VARCHAR(255)             NOT NULL,
    language            VARCHAR(100),
    keywords            VARCHAR(255)             NOT NULL,
    thumbnail           VARCHAR(255)             NOT NULL,
    status              VARCHAR(50),
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_scorm_content PRIMARY KEY (id)
);