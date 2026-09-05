package com.scorm.elevate.dtos.courseCompletion;

/**
 * One thing a learner must do before the course counts as complete.
 *
 * <p>detail explains what is still outstanding in the learner's own terms, so
 * "not finished" is never the whole answer.
 */
public record CompletionRequirementDto(
		String key,
		String label,
		boolean met,
		String detail
) {}
