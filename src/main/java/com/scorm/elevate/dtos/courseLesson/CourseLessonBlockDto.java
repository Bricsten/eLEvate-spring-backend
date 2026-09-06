package com.scorm.elevate.dtos.courseLesson;

import java.util.UUID;

/** One content block within a lesson, mirroring the SCORM lesson builder. */
public record CourseLessonBlockDto(
		UUID id,
		String blockType,
		String title,
		String contentHtml,
		String assetUrl,
		Integer orderIndex
) {}
