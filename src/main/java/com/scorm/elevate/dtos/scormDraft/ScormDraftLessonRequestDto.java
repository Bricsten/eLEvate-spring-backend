package com.scorm.elevate.dtos.scormDraft;

import java.util.List;

public record ScormDraftLessonRequestDto(
		String title,
		String summary,
		String contentHtml,
		Integer orderIndex,
		List<ScormDraftBlockRequestDto> blocks
) {}
