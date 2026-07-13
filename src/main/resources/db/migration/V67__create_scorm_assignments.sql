CREATE TABLE IF NOT EXISTS scorm_assignments (
    id                  UUID                     NOT NULL DEFAULT gen_random_uuid(),
    scorm_content_id    UUID                     NOT NULL,
    learner_id          UUID                     NOT NULL,
    assigned_by_id      UUID,
    status              VARCHAR(50)              NOT NULL,
    progress            INTEGER                  NOT NULL DEFAULT 0,
    due_date            DATE,
    completed_at        TIMESTAMP WITH TIME ZONE,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    CONSTRAINT pk_scorm_assignments PRIMARY KEY (id),
    CONSTRAINT uq_scorm_assignments_scorm_learner UNIQUE (scorm_content_id, learner_id)
);
