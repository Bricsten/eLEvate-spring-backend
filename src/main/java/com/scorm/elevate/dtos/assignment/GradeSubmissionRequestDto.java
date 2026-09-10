package com.scorm.elevate.dtos.assignment;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * Marks a submission.
 *
 * <p>Feedback without a score is allowed -- a marker often wants to send work
 * back with a comment before deciding on a mark.
 */
public record GradeSubmissionRequestDto(
		@PositiveOrZero(message = "A score cannot be negative")
		@Max(value = 100, message = "A score cannot be above 100")
		Integer score,

		@Size(max = 5000, message = "Feedback can be at most 5,000 characters")
		String feedback
) {}
