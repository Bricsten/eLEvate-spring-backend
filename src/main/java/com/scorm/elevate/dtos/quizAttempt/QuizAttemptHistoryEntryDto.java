package com.scorm.elevate.dtos.quizAttempt;

import java.time.Instant;

/**
 * One past attempt, as a line in the learner's own record.
 *
 * <p>Every attempt was stored and only the most recent was ever returned, so a
 * learner could not see that they had gone 40, 60, 80 -- which is the part that
 * tells them revising worked.
 */
public record QuizAttemptHistoryEntryDto(
		int attemptNumber,
		Integer score,
		boolean passed,
		Instant attemptedAt
) {}
