package com.scorm.elevate.dtos.quizAttempt;

import java.util.List;

/** The learner's standing on one quiz after (or before) an attempt. */
public record QuizAttemptStateDto(
		int attemptsUsed,
		int attemptsAllowed,
		int attemptsRemaining,
		boolean passed,
		boolean locked,
		Integer lastScore,
		int passingScore,

		/**
		 * How each question went on the last attempt.
		 *
		 * <p>Empty before anything has been attempted. Nothing showed this: the
		 * breakdown appeared once in a dialog and was gone, so a learner who failed
		 * could not see what to revisit.
		 */
		List<QuizQuestionResultDto> lastAttemptResults
) {}
