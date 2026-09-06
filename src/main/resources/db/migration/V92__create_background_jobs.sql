-- Publishing a SCORM package ran inside the HTTP request: the browser held a
-- connection open while the server uploaded to MinIO, parsed the manifest and
-- wrote the package rows. Anything past the proxy's read timeout surfaced to the
-- author as a hung spinner and then "the server did not respond within 60s",
-- with no way to know whether the package had actually been created.
--
-- Work is now enqueued here and drained by a worker, so the request returns as
-- soon as the bytes are received and the author can watch real progress.
CREATE TABLE IF NOT EXISTS background_jobs (
    id              UUID PRIMARY KEY,
    job_type        VARCHAR(64)  NOT NULL,
    status          VARCHAR(24)  NOT NULL,
    progress        INTEGER      NOT NULL DEFAULT 0,
    stage           VARCHAR(255),
    -- What the job produced (e.g. the new package id), once it succeeds.
    resource_id     UUID,
    -- Shown in the progress tray so a queued job is identifiable before it runs.
    resource_label  VARCHAR(512),
    owner_id        UUID,
    payload_json    TEXT,
    result_json     TEXT,
    error_message   TEXT,
    attempts        INTEGER      NOT NULL DEFAULT 0,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    started_at      TIMESTAMP,
    finished_at     TIMESTAMP,
    -- Doubles as the worker's heartbeat: a RUNNING job that stops being touched
    -- was interrupted, and the reaper fails it rather than leaving it spinning.
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- The tray asks for "my recent jobs" on every poll.
CREATE INDEX IF NOT EXISTS idx_background_jobs_owner
    ON background_jobs (owner_id, created_at DESC);

-- The worker asks for "the oldest queued job" every couple of seconds.
CREATE INDEX IF NOT EXISTS idx_background_jobs_status_created
    ON background_jobs (status, created_at);
