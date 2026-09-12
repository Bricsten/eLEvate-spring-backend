-- The video player advertises captions it does not have.
--
-- Every lesson video renders a <track kind="captions"> element with no source,
-- which is worse than omitting it: the browser offers a captions control that
-- turns nothing on. A deaf or hard-of-hearing learner, or anyone working
-- somewhere they cannot use sound, is told the accommodation exists and finds
-- that it does not.
--
-- A caption track is a file the author already has or can produce (WebVTT), so
-- what was missing was somewhere to put it.
ALTER TABLE course_lessons
    ADD COLUMN IF NOT EXISTS captions_url VARCHAR(1000);
