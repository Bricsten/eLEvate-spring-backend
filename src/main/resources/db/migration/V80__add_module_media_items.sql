-- A module previously stored only one video (upload_video) and one document (content_url).
-- media_items holds the full ordered list of a module's media as JSON ([{type,url,title}, ...])
-- so learners can navigate every uploaded video/PDF as separate lessons.
ALTER TABLE modules ADD COLUMN IF NOT EXISTS media_items TEXT;
