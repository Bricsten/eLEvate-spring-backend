-- Downloading a course took the whole thing offline: outline, notes and media.
-- The endpoint required only that you were signed in, so any learner could pull
-- down any course's material whether or not it had been shared with them, and a
-- learner who finished a course kept a Download button that handed them the
-- entire course to keep.
--
-- SCORM packages already work this way -- an assignment carries can_download and
-- it is off unless granted. Courses now match, defaulting to FALSE so nothing is
-- distributable until somebody decides it should be.
ALTER TABLE course_assignments
    ADD COLUMN IF NOT EXISTS can_download BOOLEAN NOT NULL DEFAULT FALSE;

COMMENT ON COLUMN course_assignments.can_download
    IS 'Whether this learner may download the course material. Off unless granted.';
