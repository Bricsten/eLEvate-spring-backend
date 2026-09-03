-- Platform settings previously had no storage at all: the settings screen was a
-- mockup whose save button reported success without persisting anything.
--
-- A key/value table keeps this open-ended so new settings can be added from the
-- UI without a migration each time. Values are stored as text; structured
-- settings (such as role permission sets) are held as JSON strings.
CREATE TABLE IF NOT EXISTS platform_settings (
    setting_key   VARCHAR(191) PRIMARY KEY,
    setting_value TEXT,
    updated_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by    VARCHAR(255)
);

CREATE INDEX IF NOT EXISTS idx_platform_settings_updated_at
    ON platform_settings (updated_at);
