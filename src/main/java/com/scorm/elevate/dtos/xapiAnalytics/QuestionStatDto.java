package com.scorm.elevate.dtos.xapiAnalytics;

/** How a single quiz question performs across all learners. */
public record QuestionStatDto(
		String questionId,
		String questionName,
		long totalAnswers,
		long correct,
		int correctPercent
) {}
