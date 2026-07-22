-- Lesson/block/quiz titles and asset names were varchar(255), which crashed publish when a
-- title or name exceeded 255 characters (e.g. a long lesson title or filename). Widen to TEXT
-- so authoring never fails on length. content_html/summary are already TEXT.
ALTER TABLE scorm_lesson ALTER COLUMN title      TYPE TEXT;
ALTER TABLE scorm_block  ALTER COLUMN title      TYPE TEXT;
ALTER TABLE scorm_quiz   ALTER COLUMN title      TYPE TEXT;
ALTER TABLE scorm_asset  ALTER COLUMN asset_name TYPE TEXT;
