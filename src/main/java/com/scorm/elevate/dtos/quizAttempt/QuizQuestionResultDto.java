package com.scorm.elevate.dtos.quizAttempt;

import java.util.UUID;

/**
 * How one question went.
 *
 * <p>The correct answer is included only once the learner has no attempts left
 * or has already passed -- handing it over while they can still retry turns a
 * retake into a copying exercise.
 */
public record QuizQuestionResultDto(
		UUID questionId,
		String questionText,
		String selectedOption,
		boolean correct,
		String correctOption
) {}
