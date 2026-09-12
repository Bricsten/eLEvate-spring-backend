package com.scorm.elevate.dtos.courseLesson;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import java.util.List;
import java.util.UUID;

/**
 * A lesson inside a module, used for both authoring and reading.
 *
 * <p>The id is absent when authoring a new lesson and present when reading one
 * back, which is what lets the learner player address a specific lesson for
 * progress.
 */
public record CourseLessonDto(
		UUID id,

		@NotBlank(message = "Lesson title is required")
		String title,

		String summary,
		String contentHtml,
		String mediaUrl,
		String mediaType,

		/** A WebVTT caption track for the video, when the author has one. */
		String captionsUrl,

		Integer durationMinutes,
		Integer orderIndex,

		@Valid
		List<CourseLessonBlockDto> blocks
) {}
