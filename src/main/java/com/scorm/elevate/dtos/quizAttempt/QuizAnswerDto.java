package com.scorm.elevate.dtos.quizAttempt;

import java.util.UUID;

/** One question and what the learner chose for it. */
public record QuizAnswerDto(
		UUID questionId,
		/** The option text they selected, or null if they left it blank. */
		String selectedOption
) {}
