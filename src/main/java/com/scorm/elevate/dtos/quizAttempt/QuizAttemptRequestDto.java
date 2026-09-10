package com.scorm.elevate.dtos.quizAttempt;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

/**
 * An attempt at a quiz: what the learner chose, not what they scored.
 *
 * <p>This used to carry the score, computed in the browser, and the server
 * stored whatever number arrived. Anyone could post a hundred for any quiz --
 * and since passing the assessment completes the course and issues the
 * certificate, every certificate was forgeable from the developer console.
 */
public record QuizAttemptRequestDto(
		@NotNull(message = "courseId is required") UUID courseId,
		@NotBlank(message = "moduleId is required") String moduleId,

		@NotNull(message = "answers are required")
		List<QuizAnswerDto> answers
) {}
