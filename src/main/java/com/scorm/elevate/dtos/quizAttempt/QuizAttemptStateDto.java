package com.scorm.elevate.dtos.quizAttempt;

/** The learner's standing on one quiz after (or before) an attempt. */
public record QuizAttemptStateDto(
		int attemptsUsed,
		int attemptsAllowed,
		int attemptsRemaining,
		boolean passed,
		boolean locked,
		Integer lastScore,
		int passingScore
) {}
