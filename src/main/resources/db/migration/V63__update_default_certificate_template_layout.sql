UPDATE certificate_templates
SET
    template_image_url = '/ChatGPT%20Image%20May%2030,%202026,%2010_32_47%20AM.png',
    canvas_width = 1398,
    canvas_height = 1125,
    recipient_name_x = 699,
    recipient_name_y = 550,
    issue_date_x = 1110,
    issue_date_y = 1000,
    course_name_x = 699,
    course_name_y = 478,
    recipient_font_size = 46,
    issue_date_font_size = 35,
    course_font_size = 38,
    font_family = 'Georgia, serif',
    font_color = '#111111',
    text_align = 'center',
    updated_at = NOW()
WHERE template_key = 'default-completion';
