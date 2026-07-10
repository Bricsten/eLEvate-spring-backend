ALTER TABLE certificate_templates
    ADD COLUMN IF NOT EXISTS certificate_title_x INTEGER,
    ADD COLUMN IF NOT EXISTS certificate_title_y INTEGER,
    ADD COLUMN IF NOT EXISTS certificate_title_font_size INTEGER,
    ADD COLUMN IF NOT EXISTS awarded_to_x INTEGER,
    ADD COLUMN IF NOT EXISTS awarded_to_y INTEGER,
    ADD COLUMN IF NOT EXISTS awarded_to_font_size INTEGER,
    ADD COLUMN IF NOT EXISTS recipient_rule_x INTEGER,
    ADD COLUMN IF NOT EXISTS recipient_rule_y INTEGER,
    ADD COLUMN IF NOT EXISTS recipient_rule_width INTEGER,
    ADD COLUMN IF NOT EXISTS completion_text_x INTEGER,
    ADD COLUMN IF NOT EXISTS completion_text_y INTEGER,
    ADD COLUMN IF NOT EXISTS completion_text_font_size INTEGER;

ALTER TABLE certificates
    ADD COLUMN IF NOT EXISTS certificate_title_x INTEGER,
    ADD COLUMN IF NOT EXISTS certificate_title_y INTEGER,
    ADD COLUMN IF NOT EXISTS certificate_title_font_size INTEGER,
    ADD COLUMN IF NOT EXISTS awarded_to_x INTEGER,
    ADD COLUMN IF NOT EXISTS awarded_to_y INTEGER,
    ADD COLUMN IF NOT EXISTS awarded_to_font_size INTEGER,
    ADD COLUMN IF NOT EXISTS recipient_rule_x INTEGER,
    ADD COLUMN IF NOT EXISTS recipient_rule_y INTEGER,
    ADD COLUMN IF NOT EXISTS recipient_rule_width INTEGER,
    ADD COLUMN IF NOT EXISTS completion_text_x INTEGER,
    ADD COLUMN IF NOT EXISTS completion_text_y INTEGER,
    ADD COLUMN IF NOT EXISTS completion_text_font_size INTEGER;

UPDATE certificate_templates
SET
    certificate_title_x = 699,
    certificate_title_y = 348,
    certificate_title_font_size = 64,
    awarded_to_x = 699,
    awarded_to_y = 410,
    awarded_to_font_size = 22,
    recipient_name_x = 699,
    recipient_name_y = 470,
    recipient_rule_x = 699,
    recipient_rule_y = 495,
    recipient_rule_width = 540,
    completion_text_x = 699,
    completion_text_y = 595,
    completion_text_font_size = 23,
    issue_date_x = 1118,
    issue_date_y = 806,
    course_name_x = 699,
    course_name_y = 646,
    recipient_font_size = 46,
    issue_date_font_size = 22,
    course_font_size = 38,
    updated_at = NOW()
WHERE template_key = 'default-completion';

UPDATE certificates c
SET
    certificate_title_x = t.certificate_title_x,
    certificate_title_y = t.certificate_title_y,
    certificate_title_font_size = t.certificate_title_font_size,
    awarded_to_x = t.awarded_to_x,
    awarded_to_y = t.awarded_to_y,
    awarded_to_font_size = t.awarded_to_font_size,
    recipient_name_x = t.recipient_name_x,
    recipient_name_y = t.recipient_name_y,
    recipient_rule_x = t.recipient_rule_x,
    recipient_rule_y = t.recipient_rule_y,
    recipient_rule_width = t.recipient_rule_width,
    completion_text_x = t.completion_text_x,
    completion_text_y = t.completion_text_y,
    completion_text_font_size = t.completion_text_font_size,
    issue_date_x = t.issue_date_x,
    issue_date_y = t.issue_date_y,
    course_name_x = t.course_name_x,
    course_name_y = t.course_name_y,
    recipient_font_size = t.recipient_font_size,
    issue_date_font_size = t.issue_date_font_size,
    course_font_size = t.course_font_size,
    font_family = t.font_family,
    font_color = t.font_color,
    text_align = t.text_align
FROM certificate_templates t
WHERE c.template_key = t.template_key;

ALTER TABLE certificate_templates
    ALTER COLUMN certificate_title_x SET NOT NULL,
    ALTER COLUMN certificate_title_y SET NOT NULL,
    ALTER COLUMN certificate_title_font_size SET NOT NULL,
    ALTER COLUMN awarded_to_x SET NOT NULL,
    ALTER COLUMN awarded_to_y SET NOT NULL,
    ALTER COLUMN awarded_to_font_size SET NOT NULL,
    ALTER COLUMN recipient_rule_x SET NOT NULL,
    ALTER COLUMN recipient_rule_y SET NOT NULL,
    ALTER COLUMN recipient_rule_width SET NOT NULL,
    ALTER COLUMN completion_text_x SET NOT NULL,
    ALTER COLUMN completion_text_y SET NOT NULL,
    ALTER COLUMN completion_text_font_size SET NOT NULL;

ALTER TABLE certificates
    ALTER COLUMN certificate_title_x SET NOT NULL,
    ALTER COLUMN certificate_title_y SET NOT NULL,
    ALTER COLUMN certificate_title_font_size SET NOT NULL,
    ALTER COLUMN awarded_to_x SET NOT NULL,
    ALTER COLUMN awarded_to_y SET NOT NULL,
    ALTER COLUMN awarded_to_font_size SET NOT NULL,
    ALTER COLUMN recipient_rule_x SET NOT NULL,
    ALTER COLUMN recipient_rule_y SET NOT NULL,
    ALTER COLUMN recipient_rule_width SET NOT NULL,
    ALTER COLUMN completion_text_x SET NOT NULL,
    ALTER COLUMN completion_text_y SET NOT NULL,
    ALTER COLUMN completion_text_font_size SET NOT NULL;
