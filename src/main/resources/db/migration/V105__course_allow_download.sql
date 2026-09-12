-- Downloading was on for everybody, everywhere, by default.
--
-- The lesson player rendered a Download button next to every lesson with no
-- check of any kind: any learner on any course could take a copy of any video
-- or document in it. The per-enrolment can_download flag added earlier gated
-- the whole-course pack and nothing else, and was written but never read for
-- anything the learner could reach directly.
--
-- Off unless the course says otherwise. A course is the thing whose licensing,
-- confidentiality or examination rules decide whether its material may leave
-- the platform, so that is where the switch belongs. The per-enrolment flag
-- stays as a way to grant one learner an offline copy of a course that is
-- otherwise not downloadable.
ALTER TABLE courses
    ADD COLUMN IF NOT EXISTS allow_download BOOLEAN NOT NULL DEFAULT FALSE;
