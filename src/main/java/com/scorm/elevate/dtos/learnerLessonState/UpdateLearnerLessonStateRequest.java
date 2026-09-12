package com.scorm.elevate.dtos.learnerLessonState;

import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * A partial update: only the fields present are changed.
 *
 * <p>The player saves a video position every few seconds while the note is being
 * typed elsewhere on the page. If a position save carried a null note it would
 * erase what the learner was writing, so null means "leave this alone".
 */
public record UpdateLearnerLessonStateRequest(
		@Size(max = 20_000, message = "A note can be at most 20,000 characters")
		String note,

		Boolean bookmarked,

		@PositiveOrZero(message = "A position cannot be negative")
		Integer lastPositionSeconds,

		/** The page reached in a PDF lesson. */
		@PositiveOrZero(message = "A page cannot be negative")
		Integer lastPage
) {}
